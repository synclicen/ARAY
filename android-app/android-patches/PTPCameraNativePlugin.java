package com.aray.booth;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * ARAY PTP Camera Plugin — Direct USB DSLR via PTP (Picture Transfer Protocol).
 *
 * v5.0.0 — EXACT PORT of AlphaBooth.apk com.example.camera.SonyUsbPtpController.
 * This file is a faithful, line-by-line translation of the AlphaBooth implementation
 * (audited directly from the APK bytecode via androguard — constants, call sequence,
 * timeouts, delays, retry strategy and log messages are copied exactly).
 *
 * The audit of the previous port (v4.9.0) found these deviations from AlphaBooth,
 * all fixed here:
 *   1. Sony object handles must be 32-bit: 0xFFFFC001 (captured) / 0xFFFFC002
 *      (live view) — previous port used 16-bit 0xC001/0xC002 → Sony A7 rejected.
 *   2. SDIO version negotiation uses the fixed candidate list [200, 300]
 *      (NOT an improvised scan).
 *   3. SDIO is "active" only when GetExtDeviceInfo returns OK/SessionAlreadyOpen.
 *   4. Exact delays in the SDIO handshake: 60ms / 60ms / 150ms.
 *   5. GetAllExtDeviceInfo is called with EMPTY params and 3000ms timeout.
 *   6. OpenSession: pre-session GetDeviceInfo probe, 3-attempt recovery
 *      (attempt 2 = clear HALT + drain + 300ms; attempt 3 = PTP DeviceReset
 *      0x21/0x66), SessionAlreadyOpen recovery via CloseSession(TID=1, 1500ms).
 *   7. Live view: GetObjectInfo probe (0xFFFFC002, 1000ms) → GetObject
 *      (0xFFFFC002, 1800ms) — exactly like AlphaBooth's startLiveviewPolling.
 *   8. Capture poll: GetObjectInfo(1500ms) / GetObject(15000ms), size parsed at
 *      offset 8, poll interval 220ms, total 20s.
 *   9. Event drain loop: 250ms interrupt reads + 60ms sleep.
 *
 * All credit for the Sony PC Remote protocol logic: AlphaBooth.
 *
 * v5.2.0 — A7 IV (ILCE-7M4) LIVE VIEW FIX. Diagnosis: v5.1.0 followed AlphaBooth
 * exactly (GetObjectInfo/GetObject on handle 0xFFFFC002) but the camera answered
 * every live-view read with 0x200F AccessDenied → black screen. Root cause
 * (verified against two independent working implementations — libgphoto2
 * camlibs/ptp2/library.c camera_capture_preview() case PTP_VENDOR_SONY, and the
 * expo-sony-camera project's SonyPtpTransport.kt, which both drive A7-series
 * bodies successfully):
 *   1. A7-series bodies only serve the live-view pseudo-object once the device
 *      property 0xD221 (SONY_LiveViewStatus) is NON-ZERO. AlphaBooth never waits
 *      for it; on the A7 IV the property stays 0 and every GetObject(0xFFFFC002)
 *      is denied with 0x200F.
 *   2. ObjectInfo must be refreshed (GetObjectInfo 0x1008) before EVERY
 *      GetObject (0x1009) of the live-view handle, and GetObject must only be
 *      issued when ObjectInfo returned OK (0x2001). Repeating GetObject alone
 *      after AccessDenied stalls the A7 III/IV USB transport.
 *   3. libgphoto2's Sony init also sets Sony PriorityMode (0xD25A) = 1 after the
 *      SDIO handshake; expo-sony-camera sets 0xD25A = 1 and 0x5013 = 1
 *      ("host dial control / still capture select").
 * v5.2.0 adds exactly those steps:  a D221 readiness gate (poll
 * SDIO_GetAllExtDevicePropInfo 0x9209 up to 50 × 100 ms), a priming
 * GetObjectInfo(0xFFFFC002), the 0x9205 property writes above, and the
 * per-frame ObjectInfo→GetObject sequence. Everything else remains the
 * AlphaBooth port.
 */
@CapacitorPlugin(name = "PTPCameraNative")
public class PTPCameraNativePlugin extends Plugin {
    private static final String TAG = "PTPCameraNative";
    private static final String ACTION_USB_PERMISSION = "com.aray.booth.USB_PERMISSION_PTP";

    private static final String PLUGIN_VERSION = "v1.0.142/ptp-v5.2.0-a7m4-liveview";

    // ═════════════════════════════════════════════════════════════════
    // Constants — COPIED EXACTLY from AlphaBooth SonyUsbPtpController
    // ═════════════════════════════════════════════════════════════════
    private static final int EVENT_OBJECT_ADDED = 16386;              // 0x4002
    private static final int EVENT_SONY_OBJECT_ADDED = 49665;         // 0xC201
    private static final int HANDLE_SONY_CAPTURED = 0xFFFFC001;       // -16383 — 32-bit pseudo-handle!
    private static final int HANDLE_SONY_LIVEVIEW = 0xFFFFC002;       // -16382 — 32-bit pseudo-handle!
    private static final int OP_CLOSE_SESSION = 4099;                 // 0x1003
    private static final int OP_GET_DEVICE_INFO = 4097;               // 0x1001
    private static final int OP_GET_OBJECT = 4105;                    // 0x1009
    private static final int OP_GET_OBJECT_HANDLES = 4103;            // 0x1007
    private static final int OP_GET_OBJECT_INFO = 4104;               // 0x1008
    private static final int OP_INITIATE_CAPTURE = 4110;               // 0x100E
    private static final int OP_OPEN_SESSION = 4098;                   // 0x1002
    private static final int OP_SONY_CONTROL_DEVICE = 37383;           // 0x9207
    private static final int OP_SONY_GET_ALL_EXT_DEVICE_INFO = 37385; // 0x9209
    private static final int OP_SONY_GET_EXT_DEVICE_INFO = 37378;     // 0x9202
    private static final int OP_SONY_SDIO_CONNECT = 37377;             // 0x9201
    // v5.2.0 (A7 IV live view): SetExtDevicePropValue + readiness props
    private static final int OP_SONY_SET_EXT_DEVICE_PROP = 37381;      // 0x9205
    private static final int PROP_SONY_PRIORITY_MODE = 53850;           // 0xD25A (gphoto2: application)
    private static final int PROP_SONY_HOST_CONTROL = 20499;           // 0x5013 (expo-sony: still-capture select)
    private static final int PROP_SONY_LIVE_VIEW_STATUS = 53793;       // 0xD221 (LiveViewStatus)
    private static final int PROP_SONY_SHUTTER_S1 = 53953;             // 0xD2E1
    private static final int PROP_SONY_SHUTTER_S2 = 53954;             // 0xD2E2
    private static final int RESP_ACCESS_DENIED = 8207;                // 0x200F
    private static final int RESP_DEVICE_BUSY = 8217;                 // 0x2019
    private static final int RESP_INVALID_OBJECT_HANDLE = 8201;       // 0x2009
    private static final int RESP_OK = 8193;                           // 0x2001
    private static final int RESP_OPERATION_NOT_SUPPORTED = 8197;     // 0x2005
    private static final int RESP_SESSION_ALREADY_OPEN = 8222;        // 0x201E
    private static final int SONY_VENDOR_ID = 1356;                   // 0x054C
    private static final int TYPE_COMMAND = 1;
    private static final int TYPE_DATA = 2;
    private static final int TYPE_EVENT = 4;

    // Canon / Nikon live view ops (unchanged from previous versions)
    private static final int PTP_OC_CANON_RemoteLiveView = 0x9116;
    private static final int PTP_OC_CANON_GetLiveViewImage = 0x9120;
    private static final int PTP_OC_NIKON_GetLiveViewImage = 0x9201;

    // ─── State ─────────────────────────────────────────────────────
    private UsbManager usbManager;
    private UsbDevice currentDevice;          // AlphaBooth: activeDevice
    private UsbDeviceConnection connection;
    private UsbInterface ptpInterface;         // AlphaBooth: usbInterface
    private UsbEndpoint endpointIn;            // AlphaBooth: epIn
    private UsbEndpoint endpointOut;           // AlphaBooth: epOut
    private UsbEndpoint endpointInterrupt;     // AlphaBooth: epInt
    private int transactionId = 1;             // AlphaBooth: transactionId
    private boolean sessionOpen = false;
    // AlphaBooth: isSonySdioActive
    private volatile boolean isSonySdioActive = false;
    // AlphaBooth: sdioVersion (successful GetExtDeviceInfo candidate: 200 or 300)
    private int sdioVersion = 0;
    private volatile boolean objectAddedFlag = false;
    private volatile boolean isCapturingPhoto = false;
    private volatile boolean liveViewEnabled = false;
    // Event drain thread (AlphaBooth: eventDrainJob)
    private Thread eventDrainThread = null;
    // v5.1.0: AlphaBooth ioMutex — serializes ALL bulk PTP transactions
    // (live view loop + capture + diagnostics). AlphaBooth's live view loop runs
    // ioMutex.withLock { probe + GetObject } and capture locks the same mutex —
    // concurrent bulk transactions corrupt the PTP stream (frames never decode).
    private final Object ioLock = new Object();
    // v5.1.0: AlphaBooth startLiveviewPolling — native sequential live view loop.
    // v1.0.140 polled getLiveViewFrame() from JS every 100ms → Capacitor ran the
    // calls CONCURRENTLY on its thread pool → interleaved bulk-IN reads → stream
    // corrupted → live view black. AlphaBooth polls in ONE coroutine, sequentially,
    // with per-state delays (80/60/110/70/250/50/25ms). Ported 1:1 below.
    private Thread liveviewThread = null;
    private volatile boolean liveviewRunning = false;
    // Diagnostic log (surfaced through getPluginInfo)
    private final StringBuilder diagLog = new StringBuilder();
    private int lastPtpResponseCode = 0;
    private String lastPtpResponseName = "";

    private void diag(String msg) {
        Log.i(TAG, msg);
        synchronized (diagLog) {
            diagLog.append(msg).append('\n');
            int nl = 0, idx;
            for (idx = diagLog.length() - 1; idx >= 0 && nl <= 41; idx--) {
                if (diagLog.charAt(idx) == '\n') nl++;
            }
            if (idx > 0) diagLog.delete(0, idx + 1);
        }
    }

    private String getDiagLog() {
        synchronized (diagLog) {
            return diagLog.toString();
        }
    }

    // Permission synchronization (unchanged from v4.8.1)
    private final Object permissionLock = new Object();
    private boolean permissionResponseReceived = false;
    private boolean permissionGranted = false;

    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (ACTION_USB_PERMISSION.equals(action)) {
                UsbDevice device = (UsbDevice) intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                boolean granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false);
                synchronized (permissionLock) {
                    permissionResponseReceived = true;
                    permissionGranted = granted;
                    permissionLock.notifyAll();
                }
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                UsbDevice device = (UsbDevice) intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                if (currentDevice != null && device != null
                        && currentDevice.getDeviceName().equals(device.getDeviceName())) {
                    closeCameraInternal();
                }
            }
        }
    };

    // ═════════════════════════════════════════════════════════════════
    // Plugin lifecycle
    // ═════════════════════════════════════════════════════════════════
    @Override
    public void load() {
        super.load();
        try {
            usbManager = (UsbManager) getContext().getSystemService(Context.USB_SERVICE);
            IntentFilter filter = new IntentFilter(ACTION_USB_PERMISSION);
            filter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);
            filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                getContext().registerReceiver(usbReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                getContext().registerReceiver(usbReceiver, filter);
            }
            Log.i(TAG, "PTPCameraNativePlugin loaded — " + PLUGIN_VERSION);
        } catch (Exception e) {
            Log.e(TAG, "Failed to register USB receiver", e);
        }
    }

    @Override
    protected void handleOnDestroy() {
        try {
            closeCameraInternal();
            getContext().unregisterReceiver(usbReceiver);
        } catch (Exception e) { /* ignore */ }
        super.handleOnDestroy();
    }

    // ═════════════════════════════════════════════════════════════════
    // Capacitor-exposed methods
    // ═════════════════════════════════════════════════════════════════

    @PluginMethod
    public void initCamera(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("ok", true);
        ret.put("message", "PTP plugin ready");
        ret.put("version", PLUGIN_VERSION);
        call.resolve(ret);
    }

    @PluginMethod
    public void getPluginInfo(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("version", PLUGIN_VERSION);
        ret.put("session_open", sessionOpen);
        ret.put("sony_sdio_active", isSonySdioActive);
        ret.put("sony_sdio_version", sdioVersion);
        ret.put("last_response_code", lastPtpResponseCode);
        ret.put("last_response_name", lastPtpResponseName);
        ret.put("current_device", currentDevice != null ? describeDevice(currentDevice) : null);
        ret.put("diag_log", getDiagLog());
        call.resolve(ret);
    }

    @PluginMethod
    public void enumerateCameras(PluginCall call) {
        try {
            if (usbManager == null) {
                usbManager = (UsbManager) getContext().getSystemService(Context.USB_SERVICE);
            }
            HashMap<String, UsbDevice> deviceList = usbManager.getDeviceList();
            JSONArray cameras = new JSONArray();

            for (UsbDevice device : deviceList.values()) {
                if (!isPTPDevice(device)) continue;

                JSONObject cam = new JSONObject();
                String id = buildDeviceId(device);
                cam.put("id", id);
                cam.put("deviceName", device.getDeviceName());
                cam.put("label", describeDevice(device));
                cam.put("vendor_id", device.getVendorId());
                cam.put("product_id", device.getProductId());
                cam.put("vendor_name", lookupVendorName(device.getVendorId()));
                cam.put("is_ptp", true);
                cam.put("has_permission", usbManager.hasPermission(device));
                cameras.put(cam);
            }

            JSObject ret = new JSObject();
            ret.put("cameras", cameras);
            call.resolve(ret);
        } catch (Exception e) {
            Log.e(TAG, "enumerateCameras failed", e);
            call.reject("enumerateCameras failed: " + e.getMessage());
        }
    }

    @PluginMethod
    public void requestPermission(PluginCall call) {
        String deviceId = call.getString("deviceId");
        if (deviceId == null) { call.reject("deviceId required"); return; }

        UsbDevice device = findDeviceById(deviceId);
        if (device == null) { call.reject("Device not found: " + deviceId); return; }

        if (usbManager.hasPermission(device)) {
            permissionGranted = true;
            JSObject ret = new JSObject();
            ret.put("granted", true);
            call.resolve(ret);
            return;
        }

        synchronized (permissionLock) {
            permissionResponseReceived = false;
            permissionGranted = false;
        }

        try {
            PendingIntent pi = buildPendingIntent();
            usbManager.requestPermission(device, pi);
        } catch (Exception e) {
            call.reject("requestPermission failed: " + e.getMessage());
            return;
        }

        boolean granted = false;
        synchronized (permissionLock) {
            long deadline = System.currentTimeMillis() + 30000;
            while (!permissionResponseReceived && System.currentTimeMillis() < deadline) {
                try {
                    long wait = deadline - System.currentTimeMillis();
                    permissionLock.wait(Math.max(wait, 1L));
                } catch (InterruptedException e) { break; }
            }
            granted = permissionGranted && permissionResponseReceived;
        }

        JSObject ret = new JSObject();
        ret.put("granted", granted);
        if (!granted) {
            ret.put("message", permissionResponseReceived
                    ? "USB permission denied by user"
                    : "USB permission dialog timed out (30s)");
        }
        call.resolve(ret);
    }

    @PluginMethod
    public void hasPermission(PluginCall call) {
        String deviceId = call.getString("deviceId");
        JSObject ret = new JSObject();
        if (deviceId == null) { ret.put("granted", false); call.resolve(ret); return; }
        UsbDevice device = findDeviceById(deviceId);
        ret.put("granted", device != null && usbManager.hasPermission(device));
        call.resolve(ret);
    }

    /**
     * openCamera(deviceId) — AlphaBooth openAndConnect() sequence, copied exactly:
     *
     *   1. disconnectInternal()
     *   2. log "USB {name} VID:0x{vid} PID:0x{pid} [{ifaces}]"
     *   3. findPreferredPtpInterface (3-tier)
     *      - null → Mass Storage / UVC / no-PTP diagnostics
     *   4. endpoints: bulk OUT, bulk IN, interrupt IN
     *   5. usbManager.openDevice → claimInterface(iface, FORCE=true) → setInterface
     *   6. transactionId = 1
     *   7. clearEndpointHalt(epOut), clearEndpointHalt(epIn), [epInt]
     *   8. delay(200)
     *   9. drainStaleBulkIn
     *  10. openSessionWithRecovery  (pre-probe + 3 attempts + recovery)
     *  11. Sony only: initSonySdioHandshake → isSonySdioActive
     *  12. if SDIO active → startEventDrainLoop
     */
    @PluginMethod
    public void openCamera(PluginCall call) {
        String deviceId = call.getString("deviceId");
        if (deviceId == null) { call.reject("deviceId required"); return; }

        try {
            closeCameraInternal();

            UsbDevice device = findDeviceById(deviceId);
            if (device == null) {
                call.reject("PTP device not found: " + deviceId + ". Re-scan in Settings.");
                return;
            }

            if (!usbManager.hasPermission(device)) {
                synchronized (permissionLock) {
                    permissionResponseReceived = false;
                    permissionGranted = false;
                }
                try {
                    PendingIntent pi = buildPendingIntent();
                    usbManager.requestPermission(device, pi);
                } catch (Exception ignored) {}
                synchronized (permissionLock) {
                    long deadline = System.currentTimeMillis() + 30000;
                    while (!permissionResponseReceived && System.currentTimeMillis() < deadline) {
                        try {
                            long wait = deadline - System.currentTimeMillis();
                            permissionLock.wait(Math.max(wait, 1L));
                        } catch (InterruptedException e) { break; }
                    }
                }
                if (!usbManager.hasPermission(device)) {
                    call.reject(
                        "USB permission not granted for " + deviceId + ". " +
                        (permissionResponseReceived
                            ? "User denied or dismissed the dialog."
                            : "Permission dialog timed out (30s). Try again.")
                    );
                    return;
                }
            }

            diag("=== openCamera: " + describeDevice(device) + " [" + buildInterfaceSummary(device) + "] ===");

            // Step 1: find PTP interface (AlphaBooth findPreferredPtpInterface — 3-tier)
            ptpInterface = findPreferredPtpInterface(device);
            if (ptpInterface == null) {
                boolean hasMassStorage = false, hasUvc = false;
                int ifaceCount = device.getInterfaceCount();
                for (int i = 0; i < ifaceCount; i++) {
                    int cls = device.getInterface(i).getInterfaceClass();
                    if (cls == 8) hasMassStorage = true;
                    if (cls == 14) hasUvc = true;
                }
                String hint;
                if (hasMassStorage) {
                    hint = "Kamera Sony terdeteksi dalam mode Mass Storage (MSC), bukan PC Remote. Di kamera buka: Menu → Setup/Network → USB Connection → pilih 'PC Remote', lalu cabut & colok ulang kabel.";
                } else if (hasUvc) {
                    hint = "Kamera Sony terdeteksi dalam mode USB Streaming (UVC Webcam), bukan PTP PC Remote. Ubah mode USB kamera ke 'PC Remote'.";
                } else {
                    hint = "Antarmuka PTP Still Image (Class 0x06) tidak ditemukan pada perangkat (" + buildInterfaceSummary(device) + "). Pastikan USB Connection kamera diset ke 'PC Remote'.";
                }
                call.reject(hint);
                return;
            }

            // Step 2: endpoints — bulk OUT / bulk IN / interrupt IN
            endpointIn = null; endpointOut = null; endpointInterrupt = null;
            int n = ptpInterface.getEndpointCount();
            for (int i = 0; i < n; i++) {
                UsbEndpoint ep = ptpInterface.getEndpoint(i);
                int type = ep.getType();
                int dir = ep.getDirection();
                if (type == UsbConstants.USB_ENDPOINT_XFER_BULK && dir == UsbConstants.USB_DIR_OUT) {
                    endpointOut = ep;
                } else if (type == UsbConstants.USB_ENDPOINT_XFER_BULK && dir == UsbConstants.USB_DIR_IN) {
                    endpointIn = ep;
                } else if (type == UsbConstants.USB_ENDPOINT_XFER_INT && dir == UsbConstants.USB_DIR_IN) {
                    endpointInterrupt = ep;
                }
            }
            if (endpointOut == null || endpointIn == null) {
                call.reject("Endpoint bulk IN/OUT PTP tidak lengkap pada antarmuka kamera.");
                return;
            }

            // Step 3: open + claim (FORCE)
            connection = usbManager.openDevice(device);
            if (connection == null) {
                call.reject("Gagal membuka koneksi USB. Pastikan izin akses diberikan & kabel OTG mendukung data.");
                return;
            }
            if (!connection.claimInterface(ptpInterface, true)) {
                connection.close(); connection = null;
                call.reject("Tidak dapat mengklaim antarmuka PTP. Tutup aplikasi kamera/MTP lain lalu coba lagi.");
                return;
            }
            try {
                boolean si = connection.setInterface(ptpInterface);
                diag("setInterface: " + si);
            } catch (Exception e) {
                diag("setInterface failed (non-fatal): " + e.getMessage());
            }

            currentDevice = device;
            transactionId = 1;
            diag("Klaim IF" + ptpInterface.getId()
                + " (OUT:0x" + Integer.toHexString(endpointOut.getAddress()) + "/" + endpointOut.getMaxPacketSize() + "B"
                + ", IN:0x" + Integer.toHexString(endpointIn.getAddress()) + "/" + endpointIn.getMaxPacketSize() + "B)");

            // Step 4: clear HALT on all endpoints (CLEAR_FEATURE / ENDPOINT_HALT)
            clearEndpointHalt(connection, endpointOut);
            clearEndpointHalt(connection, endpointIn);
            if (endpointInterrupt != null) {
                clearEndpointHalt(connection, endpointInterrupt);
            }

            // Step 5: delay(200) — AlphaBooth exact
            Thread.sleep(200);

            // Step 6: drainStaleBulkIn
            drainStaleBulkIn(connection, endpointIn);

            // Step 7: OpenSession with recovery — AlphaBooth openSessionWithRecovery
            String model;
            try {
                model = openSessionWithRecovery(connection, ptpInterface, endpointOut, endpointIn, device);
            } catch (Exception e) {
                diag("Gagal USB PTP: " + e.getMessage());
                lastPtpResponseName = e.getMessage();
                closeCameraInternal();
                call.reject(
                    e.getMessage() + "\n\nDevice: " + describeDevice(device) +
                    "\nPlugin: " + PLUGIN_VERSION +
                    "\nDiagnostic log:\n" + getDiagLog());
                return;
            }

            sessionOpen = true;

            // Step 8: Sony SDIO handshake — AlphaBooth initSonySdioHandshake
            isSonySdioActive = false;
            lastLiveViewStatus = null;
            String exposureMessage;
            if (device.getVendorId() == SONY_VENDOR_ID) {
                isSonySdioActive = initSonySdioHandshake();
                exposureMessage = isSonySdioActive
                        ? "Menyiapkan aliran Live View..."
                        : "Mode PTP standar aktif. Pastikan USB Connection = 'PC Remote' & USB LUN = 'Single' di Sony A7.";
            } else {
                exposureMessage = "Kamera PTP non-Sony terhubung (Live View SDIO hanya untuk Sony Alpha).";
            }

            // Step 9: event drain loop (Sony SDIO active)
            if (isSonySdioActive) {
                startEventDrainLoop();
            }
            diag("=== openCamera SUCCESS === model=" + model + " sdio=" + isSonySdioActive);

            JSObject ret = new JSObject();
            ret.put("ok", true);
            ret.put("device", describeDevice(device));
            ret.put("model", model);
            ret.put("vendor_id", device.getVendorId());
            ret.put("product_id", device.getProductId());
            ret.put("sony_sdio_active", isSonySdioActive);
            ret.put("exposure_message", exposureMessage);
            JSObject info = ptpGetDeviceInfoJS();
            if (info != null) ret.put("device_info", info);
            call.resolve(ret);
        } catch (Exception e) {
            Log.e(TAG, "openCamera failed", e);
            closeCameraInternal();
            call.reject("openCamera failed: " + e.getMessage());
        }
    }

    // ═════════════════════════════════════════════════════════════════
    // AlphaBooth helper methods — exact ports
    // ═════════════════════════════════════════════════════════════════

    /** AlphaBooth: clearEndpointHalt — controlTransfer(0x02, CLEAR_FEATURE, 0, epAddr, null, 0, 500). */
    private void clearEndpointHalt(UsbDeviceConnection conn, UsbEndpoint endpoint) {
        if (conn == null || endpoint == null) return;
        try {
            conn.controlTransfer(0x02, 0x01, 0x0000, endpoint.getAddress(), null, 0, 500);
        } catch (Exception ignored) {}
    }

    /** AlphaBooth: sendPtpDeviceReset — controlTransfer(0x21, 0x66, 0, ifaceId, null, 0, 1000). */
    private void sendPtpDeviceReset(UsbDeviceConnection conn, UsbInterface iface) {
        try {
            conn.controlTransfer(0x21, 0x66, 0x0000, iface.getId(), null, 0, 1000);
        } catch (Exception ignored) {}
    }

    /** AlphaBooth: drainStaleBulkIn — up to 4 reads of max(maxPacketSize,512) with 120ms timeout. */
    private void drainStaleBulkIn(UsbDeviceConnection conn, UsbEndpoint epIn) {
        if (conn == null || epIn == null) return;
        try {
            byte[] buf = new byte[Math.max(epIn.getMaxPacketSize(), 512)];
            for (int i = 0; i < 4; i++) {
                int n = conn.bulkTransfer(epIn, buf, buf.length, 120);
                if (n <= 0) return;
                diag("drainStaleBulkIn: drained " + n + "B");
            }
        } catch (Exception ignored) {}
    }

    /** AlphaBooth: extractEmbeddedJpeg — exact logic. */
    private byte[] extractEmbeddedJpeg(byte[] p12) {
        if (p12.length >= 16) {
            int soi = -1;
            if (p12.length >= 8) {
                ByteBuffer hdr = ByteBuffer.wrap(p12, 0, 8).order(ByteOrder.LITTLE_ENDIAN);
                int jpegOffset = hdr.getInt();
                int jpegLength = hdr.getInt();
                if (jpegOffset >= 8 && jpegOffset < p12.length - 2
                        && jpegLength >= 16 && jpegLength <= p12.length - jpegOffset) {
                    if ((p12[jpegOffset] & 255) == 255 && (p12[jpegOffset + 1] & 255) == 216) {
                        return Arrays.copyOfRange(p12, jpegOffset, jpegOffset + jpegLength);
                    }
                }
            }
            // Fallback: scan for SOI from the start
            for (int i = 0; i < p12.length - 1; i++) {
                if ((p12[i] & 255) == 255 && (p12[i + 1] & 255) == 216) { soi = i; break; }
            }
            if (soi >= 0) {
                int eoi = p12.length - 2;
                if (soi + 2 <= eoi) {
                    int guard = 0;
                    while ((eoi != soi + 2) && ((p12[eoi] & 255) != 255 || (p12[eoi + 1] & 255) != 217)) {
                        eoi--;
                        if (++guard > p12.length) break;
                    }
                    return Arrays.copyOfRange(p12, soi, eoi + 2);
                }
            }
            return null;
        }
        return null;
    }

    private void skipPtpString(ByteBuffer bb) {
        bb.position(bb.position() + (bb.get() & 255) * 2);
    }

    private void skipPtpUInt16Array(ByteBuffer bb) {
        // PTP dataset: array count is UINT32, elements are UINT16 (AlphaBooth: bb.getInt() * 2)
        bb.position(bb.position() + bb.getInt() * 2);
    }

    /** AlphaBooth: readPtpString — exact. */
    private String readPtpString(ByteBuffer bb) {
        int count = bb.get() & 255;
        if (count > 1) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < count; i++) {
                char c = (char) bb.getShort();
                if (c != 0) sb.append(c);
            }
            return sb.toString().trim();
        }
        return "";
    }

    /** AlphaBooth: parseModelFromDeviceInfo — exact. */
    private String parseModelFromDeviceInfo(byte[] data) {
        if (data.length < 20) return null;
        try {
            ByteBuffer bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            bb.position(8);                        // skip StandardVersion+VendorExtID+VendorExtVersion
            skipPtpString(bb);                     // VendorExtensionDesc
            bb.getShort();                         // FunctionalMode
            skipPtpUInt16Array(bb);                 // OperationsSupported
            skipPtpUInt16Array(bb);                 // EventsSupported
            skipPtpUInt16Array(bb);                 // DevicePropSupported
            skipPtpUInt16Array(bb);                 // CaptureFormats
            skipPtpUInt16Array(bb);                 // OutputFormats
            skipPtpString(bb);                      // Manufacturer
            String model = readPtpString(bb);      // Model
            return (model == null || model.isBlank()) ? null : model;
        } catch (Exception e) {
            return null;
        }
    }

    // ═════════════════════════════════════════════════════════════════
    // PTP I/O layer — AlphaBooth exact
    // ═════════════════════════════════════════════════════════════════

    /** Result holder — AlphaBooth PtpResult. */
    private static class PtpResult {
        int responseCode;
        byte[] data;
        PtpResult(int code, byte[] data) { this.responseCode = code; this.data = data; }
    }

    /**
     * AlphaBooth sendCommandAndReceive — exact.
     * Sends COMMAND container, then reads containers until RESPONSE,
     * accumulating DATA-phase bodies. Up to 8 container round-trips.
     * explicitTxId: null = auto (transactionId++, post-increment); else fixed.
     */
    private PtpResult sendCommandAndReceive(int opCode, int[] params, int timeoutMs, Integer explicitTxId)
            throws IllegalStateException {
        if (connection == null) throw new IllegalStateException("USB tidak terhubung");
        if (endpointOut == null) throw new IllegalStateException("Endpoint OUT null");
        if (endpointIn == null) throw new IllegalStateException("Endpoint IN null");

        int tid;
        if (explicitTxId != null) {
            tid = explicitTxId.intValue();
        } else {
            tid = transactionId;
            transactionId = tid + 1;
        }

        int cmdLen = (params == null ? 0 : params.length * 4) + 12;
        ByteBuffer cmd = ByteBuffer.allocate(cmdLen).order(ByteOrder.LITTLE_ENDIAN);
        cmd.putInt(cmdLen);
        cmd.putShort((short) TYPE_COMMAND);
        cmd.putShort((short) opCode);
        cmd.putInt(tid);
        if (params != null) for (int p : params) cmd.putInt(p);
        byte[] cmdPayload = cmd.array();

        int written = connection.bulkTransfer(endpointOut, cmdPayload, cmdPayload.length, timeoutMs);
        if (written != cmdPayload.length) {
            throw new IllegalStateException("Gagal mengirim perintah PTP 0x"
                + Integer.toHexString(opCode).toUpperCase(Locale.ROOT)
                + " (bulkTransfer=" + written + "/" + cmdPayload.length + ")");
        }

        ByteArrayOutputStream accum = new ByteArrayOutputStream();
        PtpResult last = null;
        for (int round = 0; round < 8; round++) {
            Object[] container = readResponseContainer(connection, endpointIn, timeoutMs);
            PtpResult result = (PtpResult) container[0];
            boolean isData = (Boolean) container[1];
            if (!isData) {
                byte[] acc = accum.toByteArray();
                lastPtpResponseCode = result.responseCode;
                lastPtpResponseName = ptpResponseCodeName(result.responseCode);
                return new PtpResult(result.responseCode, acc);
            }
            if (result.data != null && result.data.length > 0) {
                accum.write(result.data, 0, result.data.length);
            }
            last = result;
        }
        throw new IllegalStateException("Melebihi batas kontainer PTP untuk 0x"
            + Integer.toHexString(opCode).toUpperCase(Locale.ROOT));
    }

    /** 3-arg convenience (auto TID). */
    private PtpResult sendCommandAndReceive(int opCode, int[] params, int timeoutMs)
            throws IllegalStateException {
        return sendCommandAndReceive(opCode, params, timeoutMs, null);
    }

    /**
     * AlphaBooth readResponseContainer — exact.
     * Returns [PtpResult(code, dataBody), isData] as Object[].
     */
    private Object[] readResponseContainer(UsbDeviceConnection conn, UsbEndpoint epIn, int timeoutMs) {
        int packetSize = Math.max(epIn.getMaxPacketSize(), 512);
        byte[] firstBuf = new byte[Math.max(packetSize, 16384)];

        // ZLP retry — up to 5 reads when read == 0
        int n = 0;
        for (int zlp = 0; zlp < 5; zlp++) {
            n = conn.bulkTransfer(epIn, firstBuf, firstBuf.length, timeoutMs);
            if (n != 0) break;
        }
        if (n < 12) {
            throw new IllegalStateException("Respons PTP tidak lengkap (" + n + " byte).");
        }

        ByteBuffer header = ByteBuffer.wrap(firstBuf, 0, 12).order(ByteOrder.LITTLE_ENDIAN);
        long totalLen = header.getInt() & 0xFFFFFFFFL;
        int type = header.getShort() & 0xFFFF;
        int code = header.getShort() & 0xFFFF;
        header.getInt(); // transaction id

        boolean unknownLength = (totalLen == 0xFFFFFFFFL);
        int expectedDataLen = 16384;
        if (!unknownLength) {
            if (totalLen > 12 && totalLen < 0x1000001L) {
                expectedDataLen = (int) (totalLen - 12);
            }
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream(expectedDataLen);
        int firstDataLen = Math.max(n - 12, 0);
        if (firstDataLen > 0) {
            int copyLen = unknownLength
                    ? firstDataLen
                    : (int) Math.min(firstDataLen, Math.max(totalLen - 12, 0));
            if (copyLen > 0) baos.write(firstBuf, 12, copyLen);
        }

        byte[] chunk = new byte[32768];
        if (!unknownLength) {
            // Known length: read remaining bytes until done
            // (AlphaBooth exact: r < 0 → exit; r == 0 → exit immediately — no ZLP retry)
            long remaining = totalLen - n;
            while (remaining > 0) {
                int r = conn.bulkTransfer(epIn, chunk, (int) Math.min(chunk.length, remaining), timeoutMs);
                if (r <= 0) break;
                baos.write(chunk, 0, r);
                remaining -= r;
                if (baos.size() > 25165824) break; // 24MB cap
            }
        } else {
            // Unknown length: continue while previous read was a full packet
            int last = n;
            while (last == firstBuf.length || last % packetSize == 0) {
                int r = conn.bulkTransfer(epIn, chunk, chunk.length, timeoutMs);
                if (r <= 0) break;
                baos.write(chunk, 0, r);
                last = r;
                if (baos.size() > 25165824) break; // 24MB cap
            }
        }

        boolean isData = (type == TYPE_DATA);
        return new Object[]{ new PtpResult(code, baos.toByteArray()), isData };
    }

    /**
     * AlphaBooth sendCommandWithData — exact (command + data OUT phase + response).
     * Used by sendControlCommand (Sony property writes).
     */
    private PtpResult sendCommandWithData(int opCode, int[] params, byte[] dataPayload)
            throws IllegalStateException {
        if (connection == null) throw new IllegalStateException("USB tidak terhubung");
        if (endpointOut == null) throw new IllegalStateException("Endpoint OUT null");
        if (endpointIn == null) throw new IllegalStateException("Endpoint IN null");

        int tid = transactionId;
        transactionId = tid + 1;

        // COMMAND container
        int cmdLen = (params == null ? 0 : params.length * 4) + 12;
        ByteBuffer cmd = ByteBuffer.allocate(cmdLen).order(ByteOrder.LITTLE_ENDIAN);
        cmd.putInt(cmdLen);
        cmd.putShort((short) TYPE_COMMAND);
        cmd.putShort((short) opCode);
        cmd.putInt(tid);
        if (params != null) for (int p : params) cmd.putInt(p);
        byte[] cmdPayload = cmd.array();
        int written1 = connection.bulkTransfer(endpointOut, cmdPayload, cmdPayload.length, 2500);
        if (written1 != cmdPayload.length) {
            throw new IllegalStateException("Gagal mengirim perintah 0x"
                + Integer.toHexString(opCode).toUpperCase(Locale.ROOT)
                + " (sent=" + written1 + "/" + cmdLen + ")");
        }

        // DATA container
        int dataLen = dataPayload.length + 12;
        ByteBuffer data = ByteBuffer.allocate(dataLen).order(ByteOrder.LITTLE_ENDIAN);
        data.putInt(dataLen);
        data.putShort((short) TYPE_DATA);
        data.putShort((short) opCode);
        data.putInt(tid);
        data.put(dataPayload);
        byte[] dataContainer = data.array();
        int written2 = connection.bulkTransfer(endpointOut, dataContainer, dataContainer.length, 2500);
        if (written2 != dataContainer.length) {
            throw new IllegalStateException("Gagal mengirim payload 0x"
                + Integer.toHexString(opCode).toUpperCase(Locale.ROOT)
                + " (sent=" + written2 + "/" + dataLen + ")");
        }

        // Response (single readResponseContainer — AlphaBooth exact)
        Object[] container = readResponseContainer(connection, endpointIn, 2500);
        PtpResult result = (PtpResult) container[0];
        lastPtpResponseCode = result.responseCode;
        lastPtpResponseName = ptpResponseCodeName(result.responseCode);
        return result;
    }

    /** AlphaBooth sendControlCommand — OP_SONY_CONTROL_DEVICE with 2-byte LE value. */
    private void sendControlCommand(int propCode, int value) throws IllegalStateException {
        byte[] payload = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN)
                .putShort((short) value).array();
        sendCommandWithData(OP_SONY_CONTROL_DEVICE, new int[]{ propCode }, payload);
    }

    // ═════════════════════════════════════════════════════════════════
    // Session — AlphaBooth openSessionWithRecovery, exact
    // ═════════════════════════════════════════════════════════════════

    /**
     * AlphaBooth openSessionWithRecovery — exact flow:
     *
     * 1. Pre-session GetDeviceInfo probe (2500ms, auto TID) → parseModelFromDeviceInfo
     *    On failure: "Info pra-sesi dilewati (...), lanjut OpenSession..." +
     *    clearHalt(epOut) + clearHalt(epIn) + drainStaleBulkIn(epIn)
     * 2. Up to 3 OpenSession attempts:
     *    - attempt 2 preamble: "Percobaan #2: Clear HALT endpoint & tunggu 300ms..."
     *      clearHalt × 2 + drain + delay(300)
     *    - attempt 3 preamble: "Percobaan #3: PTP DeviceReset (0x21/0x66) & ulangi..."
     *      sendPtpDeviceReset
     *    - OpenSession(0x1002, {1}, 3000/2500, TID=0)
     *    - 0x2001 OK → transactionId=1, return model ?: productName ?: "Sony Alpha (USB)"
     *    - 0x201E → "Sesi sebelumnya masih terbuka (0x201E)..." → CloseSession
     *      ({}, 1500, TID=1) → retry within same attempt with 2500ms
     *    - other → "Kamera menolak OpenSession (kode 0x...)" → attempt++
     *    - exception → "OpenSession #N gagal: ..." → attempt++
     * 3. After 3 attempts: "Gagal mengirim perintah PTP 0x1002 setelah 3 percobaan (...)"
     */
    private String openSessionWithRecovery(UsbDeviceConnection conn, UsbInterface iface,
                                           UsbEndpoint epOut, UsbEndpoint epIn, UsbDevice device)
            throws Exception {

        // 1. Pre-session probe
        String model = null;
        try {
            PtpResult info = sendCommandAndReceive(OP_GET_DEVICE_INFO, new int[0], 2500);
            if (info.responseCode == RESP_OK && info.data != null) {
                model = parseModelFromDeviceInfo(info.data);
            }
        } catch (Exception t) {
            diag("Info pra-sesi dilewati (" + t.getMessage() + "), lanjut OpenSession...");
            clearEndpointHalt(conn, epOut);
            clearEndpointHalt(conn, epIn);
            drainStaleBulkIn(conn, epIn);
        }

        int attempt = 1;
        Exception lastError = null;

        while (true) {
            if (attempt >= 4) {
                throw new IllegalStateException("Gagal mengirim perintah PTP 0x1002 setelah 3 percobaan ("
                        + (lastError != null ? lastError.getMessage() : "unknown")
                        + "). Pastikan mode USB Sony A7 = 'PC Remote', gunakan kabel data USB-C OTG "
                        + "(bukan kabel cas), dan tutup aplikasi galeri/kamera lain di ponsel.");
            }

            if (attempt == 2) {
                diag("Percobaan #2: Clear HALT endpoint & tunggu 300ms...");
                clearEndpointHalt(conn, epOut);
                clearEndpointHalt(conn, epIn);
                drainStaleBulkIn(conn, epIn);
                Thread.sleep(300);
            } else if (attempt == 3) {
                diag("Percobaan #3: PTP DeviceReset (0x21/0x66) & ulangi...");
                sendPtpDeviceReset(conn, iface);
            }

            try {
                // OpenSession — TID always 0, param {1}, 3000ms on first attempt
                PtpResult r = sendCommandAndReceive(OP_OPEN_SESSION, new int[]{ 1 }, 3000, Integer.valueOf(0));
                diag("PTP OpenSession (#" + attempt + "): 0x"
                        + Integer.toHexString(r.responseCode).toUpperCase(Locale.ROOT));

                if (r.responseCode == RESP_OK) {
                    transactionId = 1;
                    if (model == null || model.isBlank()) {
                        String pname = device.getProductName();
                        model = (pname != null) ? pname : "Sony Alpha (USB)";
                    }
                    return model;
                }

                if (r.responseCode == RESP_SESSION_ALREADY_OPEN) {
                    diag("Sesi sebelumnya masih terbuka (0x201E). Mencoba tutup & buka ulang...");
                    try {
                        sendCommandAndReceive(OP_CLOSE_SESSION, new int[0], 1500, Integer.valueOf(1));
                    } catch (Exception ignored) {}
                    transactionId = 1;
                    // Immediate re-open with 2500ms (AlphaBooth exact)
                    try {
                        PtpResult r2 = sendCommandAndReceive(OP_OPEN_SESSION, new int[]{ 1 }, 2500, Integer.valueOf(0));
                        diag("PTP OpenSession (retry): 0x"
                                + Integer.toHexString(r2.responseCode).toUpperCase(Locale.ROOT));
                        if (r2.responseCode == RESP_OK) {
                            transactionId = 1;
                            if (model == null || model.isBlank()) {
                                String pname = device.getProductName();
                                model = (pname != null) ? pname : "Sony Alpha (USB)";
                            }
                            return model;
                        }
                        lastError = new IllegalStateException(
                                "Kamera menolak OpenSession (kode 0x"
                                + Integer.toHexString(r2.responseCode).toUpperCase(Locale.ROOT) + ").");
                    } catch (Exception e2) {
                        lastError = e2;
                    }
                    attempt++;
                    continue;
                }

                lastError = new IllegalStateException(
                        "Kamera menolak OpenSession (kode 0x"
                        + Integer.toHexString(r.responseCode).toUpperCase(Locale.ROOT) + ").");
                diag(lastError.getMessage());
                attempt++;
                continue;

            } catch (Exception e) {
                diag("OpenSession #" + attempt + " gagal: " + e.getMessage());
                lastError = e;
                attempt++;
            }
        }
    }

    // ═════════════════════════════════════════════════════════════════
    // Sony SDIO handshake — AlphaBooth exact
    // ═════════════════════════════════════════════════════════════════

    /**
     * AlphaBooth initSonySdioHandshake — exact:
     *
     *   SDIO_CONNECT(0x9201, {1,0,0}, 2500)          → log "SDIO phase 1: 0x{code}"
     *   delay(60)
     *   SDIO_CONNECT(0x9201, {2,0,0}, 2500)          → log "SDIO phase 2: 0x{code}"
     *   delay(60)
     *   for v in [200, 300]:
     *       GetExtDeviceInfo(0x9202, {v}, 2500)
     *       OK → sdioVersion = v; log "SDIO GetExtDeviceInfo(0x{hex}): OK ({len}B)"; break
     *   none OK → log "SDIO GetExtDeviceInfo tidak OK, lanjut phase 3..."
     *   SDIO_CONNECT(0x9201, {3,0,0}, 2500)          → log "SDIO phase 3: 0x{code}"
     *   delay(150)
     *   GetAllExtDeviceInfo(0x9209, {}, 3000)        → log "SDIO GetAllExtDeviceInfo: 0x{code} ({len}B)"
     *       on exception → "GetAllExtDeviceInfo opsional dilewati: {msg}"
     *   final: extResult.code ∈ {0x2001, 0x201E}?
     *       yes → "Sony PC Remote (SDIO v{v/100}) siap untuk Live View." → TRUE
     *       no  → "SDIO ditolak (pastikan dial/menu Sony A7 di mode pemotretan & USB = PC Remote)." → FALSE
     */
    private boolean initSonySdioHandshake() {
        int extResultCode = -1;
        try {
            // Phase 1
            PtpResult r1 = sendCommandAndReceive(OP_SONY_SDIO_CONNECT, new int[]{ 1, 0, 0 }, 2500);
            diag("SDIO phase 1: 0x" + Integer.toHexString(r1.responseCode).toUpperCase(Locale.ROOT));
            Thread.sleep(60);

            // Phase 2
            PtpResult r2 = sendCommandAndReceive(OP_SONY_SDIO_CONNECT, new int[]{ 2, 0, 0 }, 2500);
            diag("SDIO phase 2: 0x" + Integer.toHexString(r2.responseCode).toUpperCase(Locale.ROOT));
            Thread.sleep(60);

            // GetExtDeviceInfo — AlphaBooth candidate list [200, 300].
            // v5.2.0: retry each candidate until the DATA is non-empty (up to 6 × 150ms)
            // — expo-sony-camera does exactly this ("Sony PTP authentication did not
            // return protocol information"); an OK-but-empty dataset means the SDIO
            // layer is not actually exposed yet → live view would get 0x200F.
            boolean extOk = false;
            int[] candidates = { 200, 300 };
            for (int v : candidates) {
                for (int attempt = 0; attempt < 6 && !extOk; attempt++) {
                    try {
                        PtpResult gedi = sendCommandAndReceive(
                                OP_SONY_GET_EXT_DEVICE_INFO, new int[]{ v }, 2500);
                        if (gedi.responseCode == RESP_OK
                                && gedi.data != null && gedi.data.length > 0) {
                            sdioVersion = v;
                            extOk = true;
                            extResultCode = gedi.responseCode;
                            diag("SDIO GetExtDeviceInfo(0x" + Integer.toHexString(v).toUpperCase(Locale.ROOT)
                                    + "): OK (" + gedi.data.length + "B)");
                            break;
                        }
                        diag("SDIO GetExtDeviceInfo(0x" + Integer.toHexString(v).toUpperCase(Locale.ROOT)
                                + ") attempt " + (attempt + 1) + "/6: 0x"
                                + Integer.toHexString(gedi.responseCode).toUpperCase(Locale.ROOT)
                                + " (" + (gedi.data != null ? gedi.data.length : 0) + "B)");
                        Thread.sleep(150);
                    } catch (Exception e) {
                        diag("SDIO GetExtDeviceInfo(0x" + Integer.toHexString(v).toUpperCase(Locale.ROOT)
                                + ") attempt " + (attempt + 1) + "/6 gagal: " + e.getMessage());
                        try { Thread.sleep(150); } catch (InterruptedException ie) { break; }
                    }
                }
                if (extOk) break;
            }
            if (!extOk) {
                diag("SDIO GetExtDeviceInfo tidak OK, lanjut phase 3...");
            }

            // Phase 3
            PtpResult r3 = sendCommandAndReceive(OP_SONY_SDIO_CONNECT, new int[]{ 3, 0, 0 }, 2500);
            diag("SDIO phase 3: 0x" + Integer.toHexString(r3.responseCode).toUpperCase(Locale.ROOT));
            Thread.sleep(150);

            // GetAllExtDeviceInfo — optional, EMPTY params, 3000ms
            try {
                PtpResult gaedi = sendCommandAndReceive(OP_SONY_GET_ALL_EXT_DEVICE_INFO, new int[0], 3000);
                diag("SDIO GetAllExtDeviceInfo: 0x"
                        + Integer.toHexString(gaedi.responseCode).toUpperCase(Locale.ROOT)
                        + " (" + (gaedi.data != null ? gaedi.data.length : 0) + "B)");
                // v5.2.0: read the LiveViewStatus property (0xD221) — A7-series only
                // serves the live-view handle 0xFFFFC002 while this is non-zero.
                if (gaedi.responseCode == RESP_OK && gaedi.data != null && gaedi.data.length > 0) {
                    Long d221 = findSonyPropCurrentValue(gaedi.data, PROP_SONY_LIVE_VIEW_STATUS);
                    lastLiveViewStatus = d221;
                    diag("SDIO live view status D221="
                            + (d221 == null ? "tidak ditemukan" : "0x" + Long.toHexString(d221)));
                }
            } catch (Exception t) {
                diag("GetAllExtDeviceInfo opsional dilewati: " + t.getMessage());
            }

            // v5.2.0: remote-control preparation (expo-sony-camera prepareStillCapture +
            // libgphoto2 PriorityMode write — both verified on A7-series bodies):
            //   SetExtDevicePropValue(0x9205, 0xD25A, INT8 1)   → "application in control"
            //   SetExtDevicePropValue(0x9205, 0x5013, UINT32 1) → still-capture select
            // Non-fatal — bodies that reject these still stream live view.
            prepareSonyRemoteControl();

            // Final determination — GetExtDeviceInfo code ∈ {OK, SessionAlreadyOpen}
            if (extOk || extResultCode == RESP_OK || extResultCode == RESP_SESSION_ALREADY_OPEN) {
                diag("Sony PC Remote (SDIO v" + (sdioVersion / 100) + ") siap untuk Live View.");
                return true;
            }
            diag("SDIO ditolak (pastikan dial/menu Sony A7 di mode pemotretan & USB = PC Remote).");
            return false;
        } catch (Exception e) {
            diag("Handshake SDIO gagal: " + e.getMessage());
            return false;
        }
    }

    // ═════════════════════════════════════════════════════════════════
    // v5.2.0: Sony SDIO_GetAllExtDevicePropInfo (0x9209) dataset parser
    // + live view readiness gate (A7-series fix)
    // ═════════════════════════════════════════════════════════════════

    // Last observed 0xD221 LiveViewStatus (null = not yet read / not present)
    private volatile Long lastLiveViewStatus = null;

    /**
     * Sony SDIExtDevicePropInfo dataset layout (from Sony's PTP extension, ported
     * 1:1 from expo-sony-camera SonyPtpProperties.kt):
     *   UINT64 numElements, then per element:
     *     UINT16 propCode, UINT16 dataType, UINT8 getSet, UINT8 isEnabled,
     *     value(default; dataType-sized), value(current; dataType-sized),
     *     UINT8 formFlag [0=none, 1=range(min/max/step), 2=enum(2 × (u16 count + values))]
     * Returns the CURRENT value of propCode as Long, or null when absent /
     * non-scalar / dataset truncated before that record.
     */
    private Long findSonyPropCurrentValue(byte[] data, int propCode) {
        try {
            ByteBuffer bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            if (data.length < 8) return null;
            long count = bb.getLong();
            if (count < 0 || count > 4096) count = Math.min(count < 0 ? 0 : count, 4096);
            for (long i = 0; i < count && bb.remaining() > 4; i++) {
                int code = bb.getShort() & 0xFFFF;
                int dataType = bb.getShort() & 0xFFFF;
                bb.get();  // getSet
                bb.get();  // isEnabled
                Long defaultValue = readSonyPropValue(bb, dataType);
                Long currentValue = readSonyPropValue(bb, dataType);
                skipSonyPropForm(bb, dataType);
                if (code == propCode) return currentValue;
                if (defaultValue == null || currentValue == null) {
                    // record parse desynced — stop rather than misreport
                    return null;
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** Reads one dataType-sized value; returns scalar as Long (null for strings/arrays). */
    private Long readSonyPropValue(ByteBuffer bb, int dataType) {
        try {
            if ((dataType & 0x4000) != 0) {           // ARRAY of (dataType & ~0x4000)
                if (bb.remaining() < 4) return null;
                long n = bb.getInt() & 0xFFFFFFFFL;
                if (n < 0 || n > 65536) return null;
                for (long i = 0; i < n; i++) readSonyPropValue(bb, dataType & ~0x4000);
                return null;
            }
            switch (dataType) {
                case 0x0001: case 0x0002: return (long) (bb.get() & 0xFF);        // INT8/UINT8
                case 0x0003: case 0x0004: return (long) (bb.getShort() & 0xFFFF);  // INT16/UINT16
                case 0x0005: case 0x0006: return (long) (bb.getInt() & 0xFFFFFFFFL); // INT32/UINT32
                case 0x0007: case 0x0008: return bb.getLong();                     // INT64/UINT64
                case 0x0009: case 0x000A: {                                         // INT128/UINT128
                    if (bb.remaining() < 16) return null;
                    bb.position(bb.position() + 16);
                    return null;
                }
                case 0xFFFF: {                                                        // STR
                    int n = bb.get() & 0xFF;
                    if (bb.remaining() < n * 2) return null;
                    bb.position(bb.position() + n * 2);
                    return null;
                }
                default: return null;                                                 // unknown → desync
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** Skips the form section that follows the two values in each record. */
    private void skipSonyPropForm(ByteBuffer bb, int dataType) {
        try {
            int formFlag = bb.get() & 0xFF;
            if (formFlag == 0x01) {                  // range: min, max, step
                readSonyPropValue(bb, dataType);
                readSonyPropValue(bb, dataType);
                readSonyPropValue(bb, dataType);
            } else if (formFlag == 0x02) {           // enumeration: 2 lists
                for (int list = 0; list < 2; list++) {
                    if (bb.remaining() < 2) return;
                    int n = bb.getShort() & 0xFFFF;
                    if (n > 65536) return;
                    for (int i = 0; i < n; i++) readSonyPropValue(bb, dataType);
                }
            }
        } catch (Exception ignored) {}
    }

    /**
     * v5.2.0 — remote-control preparation, called right after the SDIO handshake.
     * expo-sony-camera prepareStillCapture(): SetExtDevicePropValue(0xD25A, INT8 1)
     * + SetExtDevicePropValue(0x5013, UINT32 1); libgphoto2 writes 0xD25A = 1 too.
     * Non-fatal by design (both references wrap these in runCatching/LOG_ON_PTP_E).
     */
    private void prepareSonyRemoteControl() {
        synchronized (ioLock) {
            try {
                sendCommandWithData(OP_SONY_SET_EXT_DEVICE_PROP,
                        new int[]{ PROP_SONY_PRIORITY_MODE }, new byte[]{ 1 });
                diag("Sony PriorityMode(0xD25A)=1: 0x" + Integer.toHexString(lastPtpResponseCode).toUpperCase(Locale.ROOT));
            } catch (Exception e) {
                diag("Sony PriorityMode(0xD25A) opsional ditolak: " + e.getMessage());
            }
            try {
                byte[] le32 = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(1).array();
                sendCommandWithData(OP_SONY_SET_EXT_DEVICE_PROP,
                        new int[]{ PROP_SONY_HOST_CONTROL }, le32);
                diag("Sony host-control(0x5013)=1: 0x" + Integer.toHexString(lastPtpResponseCode).toUpperCase(Locale.ROOT));
            } catch (Exception e) {
                diag("Sony host-control(0x5013) opsional ditolak: " + e.getMessage());
            }
        }
    }

    /**
     * v5.2.0 — live view readiness gate (THE A7 IV fix).
     * expo-sony-camera SonyPtpTransport.prepareLiveView(), 1:1:
     *   repeat(maxAttempts) {
     *     props = SDIO_GetAllExtDevicePropInfo(0x9209)          [100ms apart]
     *     d221 = LiveViewStatus property (0xD221)
     *     if (d221 != 0) { GetObjectInfo(0xFFFFC002) once ("prime") → return true }
     *   }
     * On A7-series bodies GetObject(0xFFFFC002) is AccessDenied (0x200F) for as
     * long as D221 is 0 — that is exactly the black-screen bug of v5.1.x.
     */
    private boolean prepareSonyLiveView(int maxAttempts) {
        Long lastLogged = null;
        boolean firstLogged = false;
        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            if (!sessionOpen || connection == null) return false;
            if (isCapturingPhoto) {
                try { Thread.sleep(80); } catch (InterruptedException e) { return false; }
                continue;
            }
            Long d221 = null;
            try {
                synchronized (ioLock) {
                    if (!isCapturingPhoto && sessionOpen && connection != null) {
                        PtpResult all = sendCommandAndReceive(
                                OP_SONY_GET_ALL_EXT_DEVICE_INFO, new int[0], 3000);
                        if (all.responseCode == RESP_OK && all.data != null && all.data.length > 0) {
                            d221 = findSonyPropCurrentValue(all.data, PROP_SONY_LIVE_VIEW_STATUS);
                        } else {
                            diag("menunggu live view (D221) percobaan " + (attempt + 1)
                                    + ": 0x" + Integer.toHexString(all.responseCode).toUpperCase(Locale.ROOT));
                        }
                    }
                }
            } catch (Exception e) {
                diag("menunggu live view (D221) percobaan " + (attempt + 1) + " gagal: " + e.getMessage());
            }
            lastLiveViewStatus = d221;
            if (d221 != null && d221 != 0) {
                // D221 non-zero → prime the live-view handle once (expo-sony exact)
                try {
                    synchronized (ioLock) {
                        sendCommandAndReceive(OP_GET_OBJECT_INFO,
                                new int[]{ HANDLE_SONY_LIVEVIEW }, 1000);
                    }
                } catch (Exception e) {
                    diag("live view prime gagal: " + e.getMessage());
                }
                diag("Sony live view siap — D221=0x" + Long.toHexString(d221));
                return true;
            }
            if (!firstLogged || (d221 == null ? -1L : d221) != (lastLogged == null ? -1L : lastLogged)
                    || attempt % 10 == 9) {
                firstLogged = true;
                diag("Sony live view status D221="
                        + (d221 == null ? "belum tersedia" : "0x" + Long.toHexString(d221))
                        + " (percobaan " + (attempt + 1) + "/" + maxAttempts + ")");
                lastLogged = d221;
            }
            try { Thread.sleep(100); } catch (InterruptedException e) { return false; }
        }
        return false;
    }

    // ═════════════════════════════════════════════════════════════════
    // Event drain loop — AlphaBooth exact (250ms interrupt reads + 60ms sleep)
    // ═════════════════════════════════════════════════════════════════

    private void startEventDrainLoop() {
        if (eventDrainThread != null && eventDrainThread.isAlive()) return;
        final UsbDeviceConnection conn = connection;
        final UsbEndpoint intEp = endpointInterrupt;
        if (conn == null || intEp == null) return;
        final boolean[] alive = { true };

        eventDrainThread = new Thread(() -> {
            byte[] buf = new byte[Math.max(intEp.getMaxPacketSize(), 64)];
            while (alive[0] && connection == conn && sessionOpen) {
                try {
                    int read = conn.bulkTransfer(intEp, buf, buf.length, 250);
                    if (read >= 8) {
                        ByteBuffer hdr = ByteBuffer.wrap(buf, 0, Math.min(read, 12))
                                .order(ByteOrder.LITTLE_ENDIAN);
                        int len = hdr.getInt();
                        int type = hdr.getShort() & 0xFFFF;
                        int code = hdr.getShort() & 0xFFFF;
                        if (type == TYPE_EVENT && len >= 12
                                && (code == EVENT_SONY_OBJECT_ADDED || code == EVENT_OBJECT_ADDED)) {
                            objectAddedFlag = true;
                            if (!isCapturingPhoto) {
                                diag("Physical shutter event (code 0x" + Integer.toHexString(code) + ")");
                                notifyPhysicalShutter();
                            }
                        }
                    }
                    Thread.sleep(60);
                } catch (Exception e) {
                    // connection closed or interrupted
                }
            }
        }, "ptp-event-drain");
        eventDrainThread.setDaemon(true);
        eventDrainThread.start();
        diag("Event drain loop started");
    }

    /** Notify JS about a physical shutter press (AlphaBooth: physicalShutterEvents). */
    private void notifyPhysicalShutter() {
        try {
            JSObject data = new JSObject();
            data.put("event", "physicalShutter");
            notifyListeners("physicalShutter", data);
        } catch (Exception ignored) {}
    }

    // ═════════════════════════════════════════════════════════════════
    // Plugin methods: capture / live view / close
    // ═════════════════════════════════════════════════════════════════

    @PluginMethod
    public void getDeviceInfo(PluginCall call) {
        if (!sessionOpen || connection == null) {
            call.reject("PTP session not open — call openCamera first");
            return;
        }
        JSObject info = ptpGetDeviceInfoJS();
        if (info == null) {
            call.reject("GetDeviceInfo failed");
            return;
        }
        call.resolve(info);
    }

    /**
     * capturePhoto() — AlphaBooth capturePhotoBytes, exact.
     *
     * Sony + SDIO active → virtual S1/S2 shutter sequence + pollSonyCapturedObject.
     * Otherwise → standard PTP InitiateCapture.
     */
    @PluginMethod
    public void capturePhoto(PluginCall call) {
        if (!sessionOpen || connection == null) {
            call.reject("PTP session not open — call openCamera first");
            return;
        }
        try {
            byte[] jpegBytes = null;
            // v5.1.0: AlphaBooth ioMutex — capture is mutually exclusive with the
            // live view loop and any diagnostic call. isCapturingPhoto also makes
            // the live view loop skip (delay 80ms) for the whole sequence.
            synchronized (ioLock) {
                isCapturingPhoto = true;
                objectAddedFlag = false;
                try {
                    int vendorId = (currentDevice != null) ? currentDevice.getVendorId() : 0;
                    if (vendorId == SONY_VENDOR_ID && isSonySdioActive) {
                        jpegBytes = captureSonyViaShutter();
                        if (jpegBytes == null) {
                            // AlphaBooth fallback: standard InitiateCapture
                            diag("SDIO capture tidak menghasilkan foto — fallback InitiateCapture");
                            jpegBytes = captureStandardPtp();
                        }
                    } else {
                        jpegBytes = captureStandardPtp();
                    }
                } finally {
                    isCapturingPhoto = false;
                }
            }
            if (jpegBytes == null || jpegBytes.length < 4) {
                call.reject("Capture did not return photo data. " + getDiagLog());
                return;
            }
            String base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP);
            JSObject ret = new JSObject();
            ret.put("ok", true);
            ret.put("base64", base64);
            ret.put("mime_type", "image/jpeg");
            ret.put("size", jpegBytes.length);
            call.resolve(ret);
        } catch (Exception e) {
            Log.e(TAG, "capturePhoto failed", e);
            call.reject("capturePhoto failed: " + e.getMessage());
        }
    }

    /**
     * AlphaBooth capturePhotoBytes S1/S2 virtual shutter — exact sequence:
     *   S2(1) → S1(1) → 60ms → S1(2) → 350ms → S2(2) [FIRE] → 220ms
     *   → S2(1) → 40ms → S1(1) → pollSonyCapturedObject(20000)
     * S1 failures are non-fatal: "S1 dilewati (mode fokus manual?), lanjut S2..."
     */
    private byte[] captureSonyViaShutter() {
        try {
            diag("Sony S1/S2 shutter sequence start");
            try { sendControlCommand(PROP_SONY_SHUTTER_S2, 1); } catch (Exception e) { diag("S2#1 gagal: " + e.getMessage()); }
            try { sendControlCommand(PROP_SONY_SHUTTER_S1, 1); }
            catch (Exception e) { diag("S1 dilewati (mode fokus manual?), lanjut S2..."); }
            Thread.sleep(60);
            try { sendControlCommand(PROP_SONY_SHUTTER_S1, 2); }
            catch (Exception e) { diag("S1 dilewati (mode fokus manual?), lanjut S2..."); }
            Thread.sleep(350);
            try { sendControlCommand(PROP_SONY_SHUTTER_S2, 2); } catch (Exception e) { diag("S2#2 gagal: " + e.getMessage()); }  // ← SHUTTER FIRES
            Thread.sleep(220);
            try { sendControlCommand(PROP_SONY_SHUTTER_S2, 1); } catch (Exception e) { diag("S2#3 gagal: " + e.getMessage()); }
            Thread.sleep(40);
            try { sendControlCommand(PROP_SONY_SHUTTER_S1, 1); }
            catch (Exception e) { diag("S1 dilewati (mode fokus manual?), lanjut S2..."); }
            diag("Shutter sequence complete — polling for captured object");
            return pollSonyCapturedObject(20000);
        } catch (Exception e) {
            diag("Sony shutter sequence error: " + e.getMessage());
            return null;
        }
    }

    /**
     * AlphaBooth pollSonyCapturedObject — exact:
     *   loop (20s deadline):
     *     info = GetObjectInfo(0xFFFFC001, 1500)
     *     if OK && data >= 12: size = u32 @ offset 8
     *     if (size != 0 || objectAddedFlag):
     *         obj = GetObject(0xFFFFC001, 15000)
     *         if OK && len > 4096: return data (SOI? as-is : extractEmbeddedJpeg ?: data)
     *     sleep(220)
     *   timeout → error "Waktu tunggu habis saat mengambil foto dari Sony A7 (info={B}B, kode=0x{code})..."
     */
    private byte[] pollSonyCapturedObject(long timeoutTotalMs) {
        long start = SystemClock.elapsedRealtime();
        long infoBytes = 0;
        int lastCode = -1;
        int attempts = 0;

        while (true) {
            if (SystemClock.elapsedRealtime() - start >= timeoutTotalMs) {
                diag("Waktu tunggu habis saat mengambil foto dari Sony A7 (info=" + infoBytes
                        + "B, kode=0x" + Integer.toHexString(lastCode).toUpperCase(Locale.ROOT)
                        + "). Pastikan di kamera: Menu → PC Remote Settings → Still Img. Save Dest. "
                        + "= 'PC+Camera' atau 'PC Only', dan format = JPEG.");
                return null;
            }
            attempts++;
            try {
                long size = 0;
                PtpResult info = null;
                try {
                    info = sendCommandAndReceive(OP_GET_OBJECT_INFO,
                            new int[]{ HANDLE_SONY_CAPTURED }, 1500);
                } catch (Exception e) {
                    info = null;
                }
                if (info != null) {
                    lastCode = info.responseCode;
                    if (info.responseCode == RESP_OK && info.data != null && info.data.length >= 12) {
                        size = ByteBuffer.wrap(info.data, 8, 4)
                                .order(ByteOrder.LITTLE_ENDIAN).getInt() & 0xFFFFFFFFL;
                        infoBytes = size;
                    }
                }
                if (size != 0 || objectAddedFlag) {
                    PtpResult obj = null;
                    try {
                        obj = sendCommandAndReceive(OP_GET_OBJECT,
                                new int[]{ HANDLE_SONY_CAPTURED }, 15000);
                    } catch (Exception e) {
                        obj = null;
                    }
                    if (obj != null) {
                        lastCode = obj.responseCode;
                        if (obj.responseCode == RESP_OK && obj.data != null && obj.data.length > 4096) {
                            byte[] d = obj.data;
                            boolean soi = (d[0] & 255) == 255 && (d[1] & 255) == 216;
                            byte[] result = soi ? d : null;
                            if (result == null) {
                                byte[] embedded = extractEmbeddedJpeg(d);
                                result = embedded != null ? embedded : d;
                            }
                            diag("Foto asli penuh diterima dari Sony A7 ("
                                    + String.format(Locale.US, "%.2f", d.length / 1048576.0f) + " MB).");
                            return result;
                        }
                    }
                }
            } catch (Exception e) {
                diag("poll attempt " + attempts + " error: " + e.getMessage());
            }
            try { Thread.sleep(220); } catch (InterruptedException e) { return null; }
        }
    }

    /** Standard PTP capture (non-Sony or SDIO inactive). */
    private byte[] captureStandardPtp() {
        try {
            PtpResult r = sendCommandAndReceive(OP_INITIATE_CAPTURE, new int[]{ 0, 0 }, 4000);
            if (r.responseCode != RESP_OK && r.responseCode != RESP_DEVICE_BUSY) {
                diag("InitiateCapture: 0x" + Integer.toHexString(r.responseCode));
                return null;
            }
            int objectHandle = waitForObjectAdded(8000);
            if (objectHandle == 0) objectHandle = getLatestObjectHandle();
            if (objectHandle == 0) return null;
            byte[] jpegBytes = getObject(objectHandle);
            return (jpegBytes != null && jpegBytes.length > 4) ? jpegBytes : null;
        } catch (Exception e) {
            diag("captureStandardPtp error: " + e.getMessage());
            return null;
        }
    }

    /**
     * getLiveViewFrame() — single-frame diagnostic fetch (Settings → Test PTP).
     * v5.1.0: now serialized via ioLock + skipped while capturing (AlphaBooth exact —
     * all bulk PTP traffic is mutually exclusive). The Booth live view itself is
     * driven by the native loop (startLiveView), NOT by polling this method.
     */
    @PluginMethod
    public void getLiveViewFrame(PluginCall call) {
        if (!sessionOpen || connection == null) {
            call.reject("PTP session not open — call openCamera first");
            return;
        }
        if (liveviewRunning && liveviewThread != null && liveviewThread.isAlive()) {
            JSObject ret = new JSObject();
            ret.put("ok", false);
            ret.put("supported", true);
            ret.put("enabled", true);
            ret.put("message", "Live view native loop aktif — frame dikirim via event 'liveViewFrame'.");
            call.resolve(ret);
            return;
        }
        try {
            int vendorId = (currentDevice != null) ? currentDevice.getVendorId() : 0;
            PtpResult r = null;

            if (vendorId == SONY_VENDOR_ID) {
                if (!isSonySdioActive) {
                    JSObject ret = new JSObject();
                    ret.put("ok", false);
                    ret.put("supported", true);
                    ret.put("enabled", false);
                    ret.put("message", "Live view memerlukan Sony PC Remote (SDIO). Mode foto-only aktif — tekan tombol capture untuk foto full-res dari DSLR.");
                    call.resolve(ret);
                    return;
                }
                // ioLock: never race the live view loop / capture (AlphaBooth ioMutex)
                synchronized (ioLock) {
                    if (isCapturingPhoto) {
                        JSObject ret = new JSObject();
                        ret.put("ok", false);
                        ret.put("supported", true);
                        ret.put("enabled", false);
                        ret.put("message", "Sedang capture — live view dijeda sementara.");
                        call.resolve(ret);
                        return;
                    }
                    // v5.2.0 (A7-series fix): short D221 readiness gate (1.5s), then the
                    // per-frame sequence — GetObjectInfo(0xFFFFC002) must return OK
                    // before GetObject is issued (expo-sony-camera getLiveViewJpeg).
                    // (ioLock is reentrant — prepareSonyLiveView re-enters it safely.)
                    boolean ready = prepareSonyLiveView(15);
                    if (ready) {
                        try {
                            PtpResult info = sendCommandAndReceive(OP_GET_OBJECT_INFO,
                                    new int[]{ HANDLE_SONY_LIVEVIEW }, 1000);
                            if (info.responseCode == RESP_OK) {
                                r = sendCommandAndReceive(OP_GET_OBJECT,
                                        new int[]{ HANDLE_SONY_LIVEVIEW }, 1800);
                            }
                        } catch (Exception e) {
                            r = null;
                        }
                    }
                }
            } else if (vendorId == 1193) {       // Canon
                if (!liveViewEnabled) {
                    sendCommandAndReceive(PTP_OC_CANON_RemoteLiveView, new int[]{ 1, 0 }, 2500);
                    liveViewEnabled = true;
                }
                r = sendCommandAndReceive(PTP_OC_CANON_GetLiveViewImage, new int[0], 2500);
            } else if (vendorId == 1200) {       // Nikon
                r = sendCommandAndReceive(PTP_OC_NIKON_GetLiveViewImage, new int[0], 2500);
            } else {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", false);
                ret.put("message", "Live view not implemented for vendor 0x" + Integer.toHexString(vendorId));
                call.resolve(ret);
                return;
            }

            if (r == null || r.responseCode != RESP_OK || r.data == null || r.data.length < 16) {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", true);
                ret.put("enabled", false);
                String d221msg = (lastLiveViewStatus == null)
                        ? "D221 belum terbaca"
                        : (lastLiveViewStatus == 0 ? "D221=0" : "D221=0x" + Long.toHexString(lastLiveViewStatus));
                ret.put("message", "Live view belum aktif (" + d221msg
                        + ", respons 0x" + Integer.toHexString(lastPtpResponseCode).toUpperCase(Locale.ROOT)
                        + ") — kamera belum siap. Pastikan USB = PC Remote, layar kamera aktif, "
                        + "mode Foto (bukan Playback). Tombol capture tetap berfungsi untuk foto full-res.");
                call.resolve(ret);
                return;
            }

            byte[] jpg = extractEmbeddedJpeg(r.data);
            if (jpg == null || jpg.length < 4) {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", true);
                ret.put("message", "Live view data did not contain JPEG (" + r.data.length + "B)");
                call.resolve(ret);
                return;
            }
            String base64 = Base64.encodeToString(jpg, Base64.NO_WRAP);
            JSObject ret = new JSObject();
            ret.put("ok", true);
            ret.put("supported", true);
            ret.put("enabled", true);
            ret.put("base64", base64);
            ret.put("mime_type", "image/jpeg");
            ret.put("size", jpg.length);
            call.resolve(ret);
        } catch (Exception e) {
            Log.e(TAG, "getLiveViewFrame failed", e);
            call.reject("getLiveViewFrame failed: " + e.getMessage());
        }
    }

    // ═════════════════════════════════════════════════════════════════
    // Native live view loop — v5.2.0
    // AlphaBooth startLiveviewPolling structure (bytecode-audited delays
    // 80/60/110/70/250/50/25ms, error counters 5/20/15, clear-halt recovery)
    // PLUS the A7-series readiness steps from the two verified working
    // implementations (libgphoto2 camera_capture_preview / expo-sony-camera):
    //
    //   1. prepareSonyLiveView(): poll 0x9209 until D221 LiveViewStatus != 0
    //      (50 × 100 ms), then ONE priming GetObjectInfo(0xFFFFC002).
    //      Retried forever — live view starts as soon as the camera allows.
    //   2. Per frame: GetObjectInfo(0xFFFFC002, 1000ms) MUST return OK before
    //      GetObject(0xFFFFC002, 1800ms) is issued (per expo-sony comment:
    //      "Sony requires ObjectInfo to be refreshed before each read of its
    //      virtual live-view handle. Repeating GetObject alone after
    //      AccessDenied can stall the A7 III USB transport").
    //   3. while (streaming):
    //     if !active → exit
    //     if isCapturingPhoto → delay(80) → continue
    //     if result==null → delay(60) → continue
    //     if code==0x2019 (Device_Busy) → delay(110) → continue
    //     if code!=OK → errCounter++ (log at 5 / %20; ≥15 → clearEndpointHalt
    //        + delay(250); else delay(70))
    //     data empty → same error path
    //     jpeg=extractEmbeddedJpeg(data) → null/empty → missCounter++
    //        (==5 || %25==0 → log "Frame diterima (…B) namun marker JPEG…") → delay(50)
    //     bitmap=decode(jpeg) → null → delay(25) → continue
    //     deliver frame; frames++ (per-1000ms fps) → delay(25)
    //
    // The loop NEVER stops on errors (only on stopLiveView / session close) —
    // it recovers via clearEndpointHalt every 15 consecutive errors.
    // ═════════════════════════════════════════════════════════════════

    @PluginMethod
    public void startLiveView(PluginCall call) {
        if (!sessionOpen || connection == null) {
            call.reject("PTP session not open — call openCamera first");
            return;
        }
        if (liveviewThread != null && liveviewThread.isAlive()) {
            JSObject ret = new JSObject();
            ret.put("ok", true);
            ret.put("alreadyRunning", true);
            call.resolve(ret);
            return;
        }
        int vendorId = (currentDevice != null) ? currentDevice.getVendorId() : 0;
        if (vendorId != SONY_VENDOR_ID || !isSonySdioActive) {
            JSObject ret = new JSObject();
            ret.put("ok", false);
            ret.put("supported", false);
            ret.put("message", "Live view native loop hanya untuk Sony Alpha dengan SDIO aktif (PC Remote).");
            call.resolve(ret);
            return;
        }
        liveviewRunning = true;
        liveviewThread = new Thread(this::runLiveviewLoop, "ptp-liveview");
        liveviewThread.setDaemon(true);
        liveviewThread.start();
        diag("Live view native loop started (" + PLUGIN_VERSION + ")");
        JSObject ret = new JSObject();
        ret.put("ok", true);
        ret.put("version", PLUGIN_VERSION);
        call.resolve(ret);
    }

    @PluginMethod
    public void stopLiveView(PluginCall call) {
        liveviewRunning = false;
        Thread t = liveviewThread;
        if (t != null) {
            try { t.interrupt(); } catch (Exception ignored) {}
        }
        liveviewThread = null;
        JSObject ret = new JSObject();
        ret.put("ok", true);
        call.resolve(ret);
    }

    private void runLiveviewLoop() {
        long t0 = SystemClock.elapsedRealtime();
        int frames = 0;
        int errCounter = 0;
        int jpegMissCounter = 0;
        // v5.2.0: live view readiness (D221 != 0) achieved?
        boolean prepared = false;
        notifyLiveViewStatus("Menunggu kamera siap untuk Live View (D221)...");

        while (liveviewRunning && sessionOpen && connection != null
                && !Thread.currentThread().isInterrupted()) {
            try {
                // AlphaBooth: isCapturingPhoto → delay(80) → skip iteration
                if (isCapturingPhoto) {
                    Thread.sleep(80);
                    continue;
                }

                // v5.2.0 (A7-series fix): wait for D221 LiveViewStatus != 0 before any
                // live-view read. expo-sony-camera prepareLiveView(): up to 50 polls
                // × 100 ms; retried forever, so live view starts as soon as the
                // camera is ready (user switches USB mode / wakes the screen).
                if (!prepared) {
                    prepared = prepareSonyLiveView(50);
                    if (!prepared) {
                        notifyLiveViewStatus(
                                "Live view menunggu kamera (D221=0) — pastikan USB = PC Remote "
                                        + "& layar kamera aktif, mode Foto (bukan Playback).");
                        Thread.sleep(500);
                        continue;
                    }
                    notifyLiveViewStatus("Meminta frame Live View dari Sony A7...");
                }

                PtpResult r = null;
                synchronized (ioLock) {
                    if (!isCapturingPhoto && sessionOpen && connection != null) {
                        // v5.2.0 (A7-series, expo-sony-camera + gphoto2): ObjectInfo must
                        // be refreshed (GetObjectInfo 0x1008) before EVERY GetObject
                        // (0x1009) of the live-view handle, and GetObject is only issued
                        // when ObjectInfo returned OK. Repeating GetObject alone after
                        // AccessDenied stalls the A7 III/IV USB transport.
                        PtpResult info = null;
                        try {
                            info = sendCommandAndReceive(OP_GET_OBJECT_INFO,
                                    new int[]{ HANDLE_SONY_LIVEVIEW }, 1000);
                        } catch (Exception e) {
                            info = null;
                        }
                        if (info != null && info.responseCode == RESP_OK) {
                            // Frame fetch — GetObject(0xFFFFC002, 1800ms)
                            try {
                                r = sendCommandAndReceive(OP_GET_OBJECT,
                                        new int[]{ HANDLE_SONY_LIVEVIEW }, 1800);
                            } catch (Exception e) {
                                r = null;
                            }
                        }
                        // info != OK (0x2009 / 0x2019 / 0x200F / timeout) → r stays null
                        // → AlphaBooth path below: delay(60) and retry next cycle.
                    }
                }

                // result == null → delay(60)
                if (r == null) {
                    Thread.sleep(60);
                    continue;
                }
                // 0x2019 Device_Busy → delay(110)
                if (r.responseCode == RESP_DEVICE_BUSY) {
                    Thread.sleep(110);
                    continue;
                }
                // != OK → error path (data-empty joins the same path)
                if (r.responseCode != RESP_OK
                        || r.data == null || r.data.length == 0) {
                    errCounter++;
                    if (errCounter == 5 || (errCounter % 20) == 0) {
                        String msg;
                        if (r.responseCode != RESP_OK) {
                            msg = "Live View respons 0x" + Integer.toHexString(r.responseCode)
                                    .toUpperCase(Locale.ROOT)
                                    + ". Pastikan layar kamera aktif & mode Foto (bukan Playback).";
                        } else {
                            msg = "Live View menunggu respons (data kosong, "
                                    + (r.data == null ? 0 : r.data.length) + "B).";
                        }
                        diag(msg);
                        notifyLiveViewStatus(msg);
                    }
                    if (errCounter >= 15) {
                        // AlphaBooth: clearEndpointHalt(epIn) + delay(250)
                        if (connection != null && endpointIn != null) {
                            clearEndpointHalt(connection, endpointIn);
                            diag("Live view errCounter=" + errCounter + " → clearEndpointHalt(epIn)");
                        }
                        Thread.sleep(250);
                    } else {
                        Thread.sleep(70);
                    }
                    continue;
                }

                byte[] jpeg = extractEmbeddedJpeg(r.data);
                if (jpeg == null || jpeg.length == 0) {
                    jpegMissCounter++;
                    if (jpegMissCounter == 5 || (jpegMissCounter % 25) == 0) {
                        String msg = "Frame diterima (" + r.data.length
                                + "B) namun marker JPEG tidak ditemukan.";
                        diag(msg);
                        notifyLiveViewStatus(msg);
                    }
                    Thread.sleep(50);
                    continue;
                }

                // AlphaBooth decodes to Bitmap (validates frame + size) before publishing.
                android.graphics.Bitmap bmp = null;
                try {
                    bmp = android.graphics.BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
                } catch (Throwable t) {
                    bmp = null;
                }
                if (bmp == null || bmp.getWidth() <= 0) {
                    if (bmp != null) bmp.recycle();
                    Thread.sleep(25);
                    continue;
                }

                frames++;
                long now = SystemClock.elapsedRealtime();
                int fps = 0;
                if (now - t0 >= 1000) {
                    fps = (int) (frames * 1000L / (now - t0));
                    frames = 0;
                    t0 = now;
                }
                notifyLiveViewFrame(jpeg, bmp.getWidth(), bmp.getHeight(), fps);
                bmp.recycle();
                Thread.sleep(25);
            } catch (InterruptedException ie) {
                break;
            } catch (Exception e) {
                diag("liveview loop error: " + e.getMessage());
                try { Thread.sleep(60); } catch (InterruptedException ie2) { break; }
            }
        }
        notifyLiveViewStatus("stopped");
        diag("Live view native loop stopped");
    }

    /** Push a decoded live view JPEG frame to JS (AlphaBooth: liveFrame StateFlow). */
    private void notifyLiveViewFrame(byte[] jpeg, int w, int h, int fps) {
        try {
            JSObject data = new JSObject();
            data.put("event", "liveViewFrame");
            data.put("base64", Base64.encodeToString(jpeg, Base64.NO_WRAP));
            data.put("mime_type", "image/jpeg");
            data.put("size", jpeg.length);
            data.put("width", w);
            data.put("height", h);
            data.put("fps", fps);
            notifyListeners("liveViewFrame", data);
        } catch (Exception ignored) {}
    }

    /** Push live view status/hint text to JS (AlphaBooth: exposure.liveViewHint). */
    private void notifyLiveViewStatus(String status) {
        try {
            JSObject data = new JSObject();
            data.put("event", "liveViewStatus");
            data.put("status", status);
            notifyListeners("liveViewStatus", data);
        } catch (Exception ignored) {}
    }

    @PluginMethod
    public void closeCamera(PluginCall call) {
        closeCameraInternal();
        JSObject ret = new JSObject();
        ret.put("ok", true);
        call.resolve(ret);
    }

    // ═════════════════════════════════════════════════════════════════
    // GetDeviceInfo for JS display
    // ═════════════════════════════════════════════════════════════════

    private JSObject ptpGetDeviceInfoJS() {
        try {
            PtpResult r = sendCommandAndReceive(OP_GET_DEVICE_INFO, new int[0], 2500);
            if (r.responseCode != RESP_OK || r.data == null || r.data.length < 20) return null;
            ByteBuffer bb = ByteBuffer.wrap(r.data).order(ByteOrder.LITTLE_ENDIAN);
            bb.position(8);                          // skip StandardVersion + VendorExtID + VendorExtVersion
            skipPtpString(bb);                       // VendorExtensionDesc
            bb.getShort();                           // FunctionalMode
            int opsCount = bb.getInt();              // OperationsSupported count (UINT32)
            bb.position(bb.position() + opsCount * 2); // skip OperationsSupported elements
            skipPtpUInt16Array(bb);                   // EventsSupported
            skipPtpUInt16Array(bb);                   // DevicePropSupported
            skipPtpUInt16Array(bb);                   // CaptureFormats
            skipPtpUInt16Array(bb);                   // OutputFormats
            String manufacturer = readPtpString(bb);
            String model = readPtpString(bb);
            String deviceVersion = readPtpString(bb);
            String serialNumber = readPtpString(bb);

            JSObject info = new JSObject();
            info.put("manufacturer", manufacturer);
            info.put("model", model);
            info.put("device_version", deviceVersion);
            info.put("serial_number", serialNumber);
            info.put("operations_supported", opsCount);
            return info;
        } catch (Exception e) {
            Log.w(TAG, "GetDeviceInfo parse failed: " + e.getMessage());
            return null;
        }
    }

    /** Wait on the interrupt endpoint for an ObjectAdded (0x4002) event, return the new handle. */
    private int waitForObjectAdded(int timeoutMs) {
        if (endpointInterrupt == null) return 0;
        long deadline = System.currentTimeMillis() + timeoutMs;
        byte[] buf = new byte[Math.max(64, endpointInterrupt.getMaxPacketSize())];
        while (System.currentTimeMillis() < deadline) {
            int n = connection.bulkTransfer(endpointInterrupt, buf, buf.length, 1500);
            if (n < 12) continue;
            ByteBuffer bb = ByteBuffer.wrap(buf, 0, n).order(ByteOrder.LITTLE_ENDIAN);
            bb.getInt();               // length u32
            int type = bb.getShort() & 0xFFFF;
            int event = bb.getShort() & 0xFFFF;
            bb.getInt();                // transaction
            if (type == TYPE_EVENT && event == EVENT_OBJECT_ADDED) {
                return bb.getInt();
            }
            if (type == TYPE_EVENT && event == 0x400D) { // CaptureComplete
                continue;
            }
        }
        return 0;
    }

    /** Get the latest object handle on the camera (fallback when the interrupt event is missed). */
    private int getLatestObjectHandle() {
        try {
            PtpResult r = sendCommandAndReceive(OP_GET_OBJECT_HANDLES,
                    new int[]{ 0xFFFFFFFF, 0x0000, 0x00000000 }, 5000);
            if (r.responseCode != RESP_OK || r.data == null || r.data.length < 4) return 0;
            ByteBuffer bb = ByteBuffer.wrap(r.data).order(ByteOrder.LITTLE_ENDIAN);
            int count = bb.getInt();
            if (count <= 0) return 0;
            int last = 0;
            for (int i = 0; i < count; i++) last = bb.getInt();
            return last;
        } catch (Exception e) {
            return 0;
        }
    }

    /** GetObject(handle) — fetch the file bytes for a given handle. */
    private byte[] getObject(int handle) {
        try {
            PtpResult r = sendCommandAndReceive(OP_GET_OBJECT, new int[]{ handle }, 15000);
            if (r.responseCode != RESP_OK || r.data == null) return null;
            return r.data;
        } catch (Exception e) {
            return null;
        }
    }

    // ═════════════════════════════════════════════════════════════════
    // Helpers
    // ═════════════════════════════════════════════════════════════════

    private String ptpResponseCodeName(int code) {
        switch (code) {
            case 0x2001: return "OK";
            case 0x2002: return "InvalidParameter";
            case 0x2003: return "SessionNotOpen";
            case 0x2004: return "InvalidTransactionID";
            case 0x2005: return "OperationNotSupported";
            case 0x2006: return "ParameterNotSupported";
            case 0x2009: return "InvalidObjectHandle";
            case 0x200A: return "StoreNotAvailable";
            case 0x200F: return "AccessDenied";
            case 0x2019: return "DeviceBusy";
            case 0x201E: return "SessionAlreadyOpen";
            case 0xA001: return "VendorExtensionNotSupported";
            case -1: return "NoConnection";
            case -2: return "ShortRead";
            case -3: return "SendFailed";
            default: return "Unknown_0x" + Integer.toHexString(code);
        }
    }

    /** AlphaBooth: findPreferredPtpInterface — 3-tier, exact. */
    private UsbInterface findPreferredPtpInterface(UsbDevice device) {
        int n = device.getInterfaceCount();
        // Tier 1: class=6 / subclass=1 / protocol=1 + bulk pair
        for (int i = 0; i < n; i++) {
            UsbInterface iface = device.getInterface(i);
            if (iface.getInterfaceClass() == 6
                    && iface.getInterfaceSubclass() == 1
                    && iface.getInterfaceProtocol() == 1
                    && hasBulkPair(iface)) {
                diag("PTP interface tier1 #" + i + " (6/1/1 + bulk pair)");
                return iface;
            }
        }
        // Tier 2: class=6 + bulk pair
        for (int i = 0; i < n; i++) {
            UsbInterface iface = device.getInterface(i);
            if (iface.getInterfaceClass() == 6 && hasBulkPair(iface)) {
                diag("PTP interface tier2 #" + i + " (class 6 + bulk pair)");
                return iface;
            }
        }
        // Tier 3: class=255 (vendor-specific) + Sony + bulk pair
        if (device.getVendorId() == SONY_VENDOR_ID) {
            for (int i = 0; i < n; i++) {
                UsbInterface iface = device.getInterface(i);
                if (iface.getInterfaceClass() == 255 && hasBulkPair(iface)) {
                    diag("PTP interface tier3 #" + i + " (vendor 255 Sony + bulk pair)");
                    return iface;
                }
            }
        }
        return null;
    }

    /** AlphaBooth: hasBulkPair — exact. */
    private boolean hasBulkPair(UsbInterface intf) {
        boolean hasIn = false, hasOut = false;
        int endpointCount = intf.getEndpointCount();
        for (int i = 0; i < endpointCount; i++) {
            UsbEndpoint ep = intf.getEndpoint(i);
            if (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                if (ep.getDirection() == UsbConstants.USB_DIR_IN) hasIn = true;
                if (ep.getDirection() == UsbConstants.USB_DIR_OUT) hasOut = true;
            }
        }
        return hasIn && hasOut;
    }

    /** AlphaBooth: buildEndpointSummary — "IF0:0x6/1/1(3ep) | IF1:0xE/2/0(1ep)". */
    private String buildInterfaceSummary(UsbDevice device) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < device.getInterfaceCount(); i++) {
            UsbInterface iface = device.getInterface(i);
            if (i > 0) sb.append(" | ");
            sb.append("IF").append(i)
              .append(":0x").append(Integer.toHexString(iface.getInterfaceClass()))
              .append("/").append(iface.getInterfaceSubclass())
              .append("/").append(iface.getInterfaceProtocol())
              .append("(").append(iface.getEndpointCount()).append("ep)");
        }
        return sb.toString();
    }

    private boolean isPTPDevice(UsbDevice device) {
        if (device == null) return false;
        int n = device.getInterfaceCount();
        for (int i = 0; i < n; i++) {
            UsbInterface iface = device.getInterface(i);
            if (iface.getInterfaceClass() == 6) return true;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (device.getDeviceClass() == 6) return true;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int vid = device.getVendorId();
            if (vid == SONY_VENDOR_ID) {
                String pname = device.getProductName();
                if (pname != null && (pname.contains("ILCE") || pname.contains("ILME")
                        || pname.contains("DSLR-A") || pname.contains("SLT-A"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private String buildDeviceId(UsbDevice device) {
        StringBuilder sb = new StringBuilder();
        sb.append("ptp:");
        sb.append(device.getVendorId()).append('-');
        sb.append(device.getProductId());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            try {
                String sn = device.getSerialNumber();
                if (sn != null && !sn.isEmpty()) {
                    sb.append('-').append(sn.replace(':', '_').replace('/', '_'));
                }
            } catch (SecurityException ignored) {
                // getSerialNumber needs USB permission; skip if not granted yet
            }
        }
        return sb.toString();
    }

    private UsbDevice findDeviceById(String id) {
        if (usbManager == null || id == null) return null;
        for (UsbDevice device : usbManager.getDeviceList().values()) {
            if (buildDeviceId(device).equals(id)) return device;
        }
        return null;
    }

    private String describeDevice(UsbDevice device) {
        StringBuilder sb = new StringBuilder();
        sb.append(lookupVendorName(device.getVendorId()));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            String pname = device.getProductName();
            if (pname != null && !pname.isEmpty()) sb.append(' ').append(pname);
            else sb.append(" DSLR");
        } else {
            sb.append(" DSLR");
        }
        sb.append(" (").append(String.format("0x%04X:0x%04X", device.getVendorId(), device.getProductId())).append(')');
        return sb.toString();
    }

    private String lookupVendorName(int vendorId) {
        switch (vendorId) {
            case 1193: return "Canon";
            case 1200: return "Nikon";
            case 1356: return "Sony";
            case 1227: return "Fuji";
            case 1972: return "Olympus";
            case 2583: return "Pentax";
            case 1482: return "Ricoh";
            case 1242: return "Panasonic";
            case 6790: return "Leica";
            default:   return "DSLR";
        }
    }

    @SuppressWarnings("deprecation")
    private PendingIntent buildPendingIntent() {
        Intent intent = new Intent(ACTION_USB_PERMISSION);
        intent.setPackage(getContext().getPackageName());
        int flags = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                ? PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                : PendingIntent.FLAG_UPDATE_CURRENT;
        return PendingIntent.getBroadcast(getContext(), 0, intent, flags);
    }

    /** AlphaBooth: disconnectInternal — exact structure. */
    private void closeCameraInternal() {
        try {
            if (eventDrainThread != null) {
                eventDrainThread.interrupt();
                eventDrainThread = null;
            }
        } catch (Exception ignored) {}
        // v5.1.0: stop the native live view loop before closing the session
        liveviewRunning = false;
        try {
            if (liveviewThread != null) {
                liveviewThread.interrupt();
                liveviewThread = null;
            }
        } catch (Exception ignored) {}
        // v5.1.0: ioLock — serialize the close sequence so the live view loop can
        // never be mid-GetObject while we tear the interface/connection down.
        synchronized (ioLock) {
            isSonySdioActive = false;
            try {
                if (sessionOpen && connection != null) {
                    try {
                        sendCommandAndReceive(OP_CLOSE_SESSION, new int[0], 400);
                    } catch (Exception ignored) {}
                }
            } catch (Exception ignored) {}
            try {
                if (ptpInterface != null && connection != null) {
                    connection.releaseInterface(ptpInterface);
                }
            } catch (Exception ignored) {}
            try { if (connection != null) connection.close(); } catch (Exception ignored) {}
            sessionOpen = false;
            liveViewEnabled = false;
            lastLiveViewStatus = null;
            connection = null;
            ptpInterface = null;
            endpointIn = null;
            endpointOut = null;
            endpointInterrupt = null;
            currentDevice = null;
        }
    }
}
