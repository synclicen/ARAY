package com.aray.booth;

import android.app.Activity;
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
import android.os.Handler;
import android.os.Looper;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * ARAY PTP Camera Plugin — Direct USB DSLR support via PTP (Picture Transfer Protocol).
 *
 * v4.8.0 — Direct USB DSLR feature.
 *
 * This plugin enables ARAY to talk to a DSLR connected directly via USB cable
 * (no capture card needed). It uses Android USB Host API to communicate over
 * the standard PTP / USB Image class (class 6, subclass 1, protocol 1).
 *
 * Supported cameras (any PTP-compliant DSLR / mirrorless):
 *   - Canon EOS series (1D/5D/6D/7D/90D/Rebel/R-series)
 *   - Nikon D-series / Z-series
 *   - Sony Alpha (a7/a9/a1/a6000-series)
 *   - Fuji X-series
 *   - Olympus OM-D
 *   - Panasonic Lumix
 *   - Pentax K-series
 *
 * Capabilities:
 *   1. enumerateCameras()  — list attached PTP-class USB devices
 *   2. openCamera(deviceId)— open USB device, claim PTP interface, send OpenSession
 *   3. getDeviceInfo()     — PTP GetDeviceInfo (vendor, model, serial, supported ops)
 *   4. capturePhoto()      — PTP InitiateCapture + GetObject (full-res JPEG)
 *   5. getLiveViewFrame()  — vendor live view (Canon EOS Live View, Nikon live view)
 *   6. closeCamera()       — release interface + close USB device
 *
 * The live-view implementation uses standard PTP extension operations:
 *   - Canon: 0x9116 (Remote Live View), 0x9120 (Get Live View Image)
 *   - Nikon: 0x9201 (Get Live View Image)
 *   - Generic fallback: capture-only (no live preview)
 *
 * The plugin is registered in MainActivity.registerPlugin(PTPCameraNativePlugin.class)
 * and exposed to JavaScript as `window.Capacitor.Plugins.PTPCameraNative`.
 *
 * NOTE: This plugin does NOT replace UVCCameraNativePlugin (capture card) or
 * Camera2NativePlugin (built-in). It runs alongside them — the renderer picks
 * the pipeline based on settings.camera_source.
 */
@CapacitorPlugin(name = "PTPCameraNative")
public class PTPCameraNativePlugin extends Plugin {
    private static final String TAG = "PTPCameraNative";
    private static final String ACTION_USB_PERMISSION = "com.aray.booth.USB_PERMISSION_PTP";

    // v4.9.0: Plugin version — AlphaBooth port. Major rewrite:
    // - Sony SDIO 3-phase handshake (the critical missing piece)
    // - S1/S2 virtual shutter capture
    // - AlphaBooth readContainer with ZLP retry + multi-packet
    private static final String PLUGIN_VERSION = "v1.0.138/ptp-v4.9.0-alphabooth";

    // PTP USB class — Image (Still Image Capture)
    private static final int USB_CLASS_PTP = 6;          // 0x06 — Image class
    private static final int PTP_SUBCLASS = 1;           // 0x01 — Still Image Capture
    private static final int PTP_PROTOCOL = 1;           // 0x01 — PTP / Picture Transfer Protocol

    // PTP operation codes (ISO 15740)
    private static final int PTP_OC_OpenSession          = 0x1002;   // 4098
    private static final int PTP_OC_CloseSession         = 0x1003;   // 4099
    private static final int PTP_OC_GetDeviceInfo        = 0x1001;   // 4097
    private static final int PTP_OC_InitiateCapture      = 0x100E;   // 4110
    private static final int PTP_OC_GetObject            = 0x1009;   // 4105
    private static final int PTP_OC_GetObjectHandles     = 0x1007;   // 4103
    private static final int PTP_OC_GetObjectInfo        = 0x1008;   // 4104

    // ═════════════════════════════════════════════════════════════════
    // v4.9.0: SONY VENDOR OPS — ported from AlphaBooth.apk (SonyUsbPtpController)
    // These op codes + 3-phase SDIO handshake are what make AlphaBooth work
    // with Sony A7 IV in PC Remote mode. This is the critical missing piece.
    // ═════════════════════════════════════════════════════════════════
    private static final int OP_SONY_SDIO_CONNECT           = 37377;  // 0x9201
    private static final int OP_SONY_GET_EXT_DEVICE_INFO    = 37378;  // 0x9202
    private static final int OP_SONY_CONTROL_DEVICE          = 37383;  // 0x9207 (SetControlDeviceA)
    private static final int OP_SONY_GET_ALL_EXT_DEVICE_INFO = 37385;  // 0x9209
    private static final int PROP_SONY_SHUTTER_S1            = 53953;  // 0xD2E1 (AF)
    private static final int PROP_SONY_SHUTTER_S2            = 53954;  // 0xD2E2 (shutter)
    private static final int HANDLE_SONY_CAPTURED           = 0xC001; // -16383 (pseudo-handle)
    private static final int EVENT_SONY_OBJECT_ADDED         = 49665;  // 0xC201
    private static final int EVENT_OBJECT_ADDED              = 16386;  // 0x4002

    // Canon vendor ops (kept for Canon support)
    private static final int PTP_OC_CANON_RemoteLiveView     = 0x9116;
    private static final int PTP_OC_CANON_GetLiveViewImage  = 0x9120;
    // Nikon vendor ops (kept for Nikon support)
    private static final int PTP_OC_NIKON_GetLiveViewImage  = 0x9201;  // same numeric as Sony SDIO connect — used only for Nikon

    // Sony vendor IDs
    private static final int VENDOR_SONY             = 1356; // 0x054C

    // PTP response codes
    private static final int PTP_RC_OK                  = 0x2001;
    private static final int PTP_RC_SessionNotOpen     = 0x2003;
    private static final int PTP_RC_DeviceBusy         = 0x2019;
    private static final int PTP_RC_StoreNotAvailable = 0x200A;

    // PTP container types
    private static final int PTP_CONTAINER_TYPE_COMMAND = 1;
    private static final int PTP_CONTAINER_TYPE_DATA    = 2;
    private static final int PTP_CONTAINER_TYPE_RESPONSE= 3;

    // PTP data phases
    private static final int PHASE_NONE = 0;
    private static final int PHASE_RECEIVE = 1;
    private static final int PHASE_SEND = 2;

    // ─── State ─────────────────────────────────────────────────────
    private UsbManager usbManager;
    private UsbDevice currentDevice;
    private UsbDeviceConnection connection;
    private UsbInterface ptpInterface;
    private UsbEndpoint endpointIn;
    private UsbEndpoint endpointOut;
    private UsbEndpoint endpointInterrupt;
    // v4.9.0: AlphaBooth-style transaction id management:
    // - Reset to 1 after successful OpenSession (AlphaBooth does transactionId=1)
    // - OpenSession itself always uses explicit TID=0
    private int sessionTransactionId = 1;
    private boolean sessionOpen = false;
    private boolean permissionGranted = false;
    // v4.9.0: Sony SDIO state — ported from AlphaBooth
    private volatile boolean isSonySdioActive = false;
    private int sdioVersion = 0;
    private volatile boolean objectAddedFlag = false;
    private volatile boolean isCapturingPhoto = false;
    // v4.9.0: Last diagnostic log line (surfaced in getPluginInfo)
    private final StringBuilder diagLog = new StringBuilder();

    private void diag(String msg) {
        Log.i(TAG, msg);
        synchronized (diagLog) {
            diagLog.append(msg).append('\n');
            // Keep last 40 lines
            int nl = 0, idx;
            for (idx = diagLog.length() - 1; idx >= 0 && nl <= 41; idx--) {
                if (diagLog.charAt(idx) == '\n') nl++;
            }
            if (idx > 0) diagLog.delete(0, idx + 1);
        }
    }
    // v4.8.1: Synchronization primitives for awaiting USB permission response.
    // Previously requestPermission returned immediately → openCamera rejected before
    // the user even saw the permission dialog. Now we block until the BroadcastReceiver
    // fires (with a 30s timeout).
    private final Object permissionLock = new Object();
    private boolean permissionResponseReceived = false;
    private UsbDevice pendingPermissionDevice = null;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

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
                    if (granted) {
                        Log.i(TAG, "USB permission GRANTED for device: "
                            + (device != null ? device.getDeviceName() : "(unknown)"));
                    } else {
                        Log.w(TAG, "USB permission DENIED");
                    }
                    permissionLock.notifyAll();
                }
            } else if (UsbManager.ACTION_USB_DEVICE_DETACHED.equals(action)) {
                UsbDevice device = (UsbDevice) intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                Log.i(TAG, "USB device detached: " + (device != null ? device.getDeviceName() : "(unknown)"));
                // If current device was detached, close session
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
            // v4.8.1: CRITICAL FIX — must use RECEIVER_EXPORTED on Android 13+.
            // ACTION_USB_PERMISSION and ACTION_USB_DEVICE_ATTACHED/DETACHED are SYSTEM
            // broadcasts. RECEIVER_NOT_EXPORTED blocks them → BroadcastReceiver never fires
            // → permission response never received → openCamera always rejects with
            // "USB permission not granted". This was the root cause of the Sony A7 IV failure.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                getContext().registerReceiver(usbReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                getContext().registerReceiver(usbReceiver, filter);
            }
            Log.i(TAG, "PTPCameraNativePlugin loaded — USB Host registered (RECEIVER_EXPORTED)");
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

    /**
     * initCamera() — no-op init kept for API symmetry with UVC/Camera2 plugins.
     * The USB receiver is already registered in load().
     */
    @PluginMethod
    public void initCamera(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("ok", true);
        ret.put("message", "PTP plugin ready");
        ret.put("version", PLUGIN_VERSION);
        call.resolve(ret);
    }

    /**
     * v4.8.5: getPluginInfo() — returns version + diagnostic info.
     * Renderer can display this in Settings so user can verify which version is installed.
     * v4.9.0: now also returns sony_sdio_active + diag_log (AlphaBooth-style diagnostic).
     */
    @PluginMethod
    public void getPluginInfo(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("version", PLUGIN_VERSION);
        ret.put("session_open", sessionOpen);
        ret.put("sony_sdio_active", isSonySdioActive);
        ret.put("last_response_code", lastPtpResponseCode);
        ret.put("last_response_name", lastPtpResponseName);
        ret.put("current_device", currentDevice != null ? describeDevice(currentDevice) : null);
        ret.put("diag_log", getDiagLog());
        call.resolve(ret);
    }

    /**
     * enumerateCameras() — list attached PTP-class USB devices (DSLRs).
     * Returns { cameras: [{ id, label, vendor_id, product_id, vendor_name, is_ptp }] }
     */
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
                String label = describeDevice(device);
                cam.put("label", label);
                cam.put("vendor_id", device.getVendorId());
                cam.put("product_id", device.getProductId());
                cam.put("vendor_name", lookupVendorName(device.getVendorId()));
                cam.put("is_ptp", true);
                cam.put("has_permission", usbManager.hasPermission(device));
                cameras.put(cam);
                Log.i(TAG, "Found PTP device: " + label + " (id=" + id + ")");
            }

            JSObject ret = new JSObject();
            ret.put("cameras", cameras);
            call.resolve(ret);
        } catch (Exception e) {
            Log.e(TAG, "enumerateCameras failed", e);
            call.reject("enumerateCameras failed: " + e.getMessage());
        }
    }

    /**
     * requestPermission(deviceId) — ask user for USB access to a specific DSLR.
     */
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

        // v4.8.1: Block until the BroadcastReceiver fires with the user's response.
        // Previous version resolved immediately → caller couldn't tell if permission
        // was actually granted. Now we wait up to 30 seconds for the dialog response.
        synchronized (permissionLock) {
            permissionResponseReceived = false;
            permissionGranted = false;
            pendingPermissionDevice = device;
        }

        try {
            PendingIntent pi = buildPendingIntent();
            usbManager.requestPermission(device, pi);
        } catch (Exception e) {
            call.reject("requestPermission failed: " + e.getMessage());
            return;
        }

        // Wait for BroadcastReceiver to fire (user taps Allow/Deny)
        boolean granted = false;
        synchronized (permissionLock) {
            long deadline = System.currentTimeMillis() + 30000; // 30s timeout
            while (!permissionResponseReceived && System.currentTimeMillis() < deadline) {
                try {
                    long wait = deadline - System.currentTimeMillis();
                    permissionLock.wait(wait);
                } catch (InterruptedException e) { break; }
            }
            granted = permissionGranted && permissionResponseReceived;
            pendingPermissionDevice = null;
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

    /**
     * hasPermission(deviceId) — check whether the app has USB access to a given DSLR.
     */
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
     * openCamera(deviceId) — open the DSLR's PTP interface and start a PTP session.
     * On success, the camera is ready for capturePhoto() / getLiveViewFrame().
     */
    @PluginMethod
    public void openCamera(PluginCall call) {
        String deviceId = call.getString("deviceId");
        if (deviceId == null) { call.reject("deviceId required"); return; }

        try {
            // Clean up any prior session
            closeCameraInternal();

            UsbDevice device = findDeviceById(deviceId);
            if (device == null) {
                call.reject("PTP device not found: " + deviceId + ". Re-scan in Settings.");
                return;
            }

            if (!usbManager.hasPermission(device)) {
                // v4.8.1: Properly wait for permission response instead of sleep(1500).
                // Uses same permissionLock synchronization as requestPermission.
                synchronized (permissionLock) {
                    permissionResponseReceived = false;
                    permissionGranted = false;
                    pendingPermissionDevice = device;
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
                            permissionLock.wait(wait);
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

            // ─── v4.9.0: ALPHA BOOTH CONNECTION SEQUENCE ───
            // Ported from AlphaBooth.apk SonyUsbPtpController.openAndConnect()
            diag("=== openCamera start: " + describeDevice(device) + " ===");

            // Step 1: find PTP interface (3-tier like AlphaBooth)
            ptpInterface = findPTPInterface(device);
            if (ptpInterface == null) {
                // AlphaBooth-style diagnostics: detect wrong USB mode
                boolean hasMassStorage = false, hasUvc = false;
                int ifaceCount = device.getInterfaceCount();
                for (int i = 0; i < ifaceCount; i++) {
                    int cls = device.getInterface(i).getInterfaceClass();
                    if (cls == 8) hasMassStorage = true;
                    if (cls == 14) hasUvc = true;
                }
                String hint;
                if (hasMassStorage) {
                    hint = "Kamera terdeteksi dalam mode Mass Storage (MSC), bukan PC Remote.\n" +
                           "Di kamera buka: Menu → Setup/Network → USB Connection → pilih 'PC Remote',\n" +
                           "lalu cabut & colok ulang kabel.";
                } else if (hasUvc) {
                    hint = "Kamera terdeteksi dalam mode USB Streaming (UVC Webcam), bukan PTP PC Remote.\n" +
                           "Ubah mode USB kamera ke 'PC Remote'.";
                } else {
                    hint = "Antarmuka PTP Still Image (Class 0x06) tidak ditemukan.\n" +
                           "Pastikan USB Connection kamera diset ke 'PC Remote'.";
                }
                call.reject("No PTP interface found. " + hint);
                return;
            }

            // Step 2: find endpoints (AlphaBooth: bulk OUT, bulk IN, interrupt IN)
            endpointIn = null;
            endpointOut = null;
            endpointInterrupt = null;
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
            if (endpointIn == null || endpointOut == null) {
                call.reject("Endpoint bulk IN/OUT PTP tidak lengkap pada antarmuka kamera.");
                return;
            }

            // Step 3: open + claim (AlphaBooth pattern)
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

            // Step 4: setInterface() — AlphaBooth uses connection.setInterface() (NOT controlTransfer SET_INTERFACE)
            try {
                boolean si = connection.setInterface(ptpInterface);
                diag("setInterface: " + si);
            } catch (Exception e) {
                diag("setInterface failed (non-fatal): " + e.getMessage());
            }

            currentDevice = device;
            sessionTransactionId = 1;  // AlphaBooth: transactionId = 1 (OpenSession uses explicit 0)

            // Step 5: CLEAR_FEATURE (HALT) on all endpoints — AlphaBooth pattern.
            // controlTransfer(bmRequestType=0x02 (host→endpoint|standard), bRequest=1 (CLEAR_FEATURE),
            //                  wValue=0 (ENDPOINT_HALT), wIndex=endpointAddress)
            clearEndpointHalt(endpointOut);
            clearEndpointHalt(endpointIn);
            if (endpointInterrupt != null) clearEndpointHalt(endpointInterrupt);

            // Step 6: wait 200ms (AlphaBooth: delay(200))
            try { Thread.sleep(200); } catch (InterruptedException ignored) {}

            // Step 7: drainStaleBulkIn — read up to 4x with 120ms timeout (AlphaBooth pattern)
            drainStaleBulkIn();

            // Step 8: OpenSession with explicit TID=0 (AlphaBooth: sendCommandAndReceive(4098, {1}, 3000, explicitTxId=0))
            boolean ok = ptpOpenSession();
            if (!ok) {
                String hint = "";
                if (device.getVendorId() == VENDOR_SONY) {
                    hint = "\n\nSony tip:\n" +
                           "• Set USB Connection = 'PC Remote' (Setup → USB Connection → PC Remote)\n" +
                           "• Bukan MTP / Mass Storage — itu tidak akan jalan!\n" +
                           "• Matikan Wi-Fi/NFC di kamera supaya USB PC Remote aktif\n" +
                           "• Set 'PC Remote Function Setting → Still Img. Save Dest: PC Only'\n" +
                           "   agar foto terkirim ke HP, bukan hanya ke SD card\n" +
                           "• Gunakan kabel data USB-C OTG (bukan kabel cas)\n" +
                           "• Tutup app galeri/kamera lain di ponsel";
                }
                call.reject(
                    "PTP OpenSession failed. [plugin " + PLUGIN_VERSION + "]\n\n" +
                    "Last PTP response: " + lastPtpResponseName +
                    " (0x" + Integer.toHexString(lastPtpResponseCode) + ")\n\n" +
                    "Device: " + describeDevice(device) + "\n" +
                    "Diagnostic log:\n" + getDiagLog() + hint
                );
                closeCameraInternal();
                return;
            }
            // After OpenSession success: transactionId = 1 (AlphaBooth does exactly this)
            sessionTransactionId = 1;

            // Step 9: SONY SDIO 3-phase handshake — THE critical missing piece from AlphaBooth:
            //   Phase 1: SDIO_CONNECT(1, 0, 0)
            //   Phase 2: SDIO_CONNECT(2, 0, 0)
            //   GetExtDeviceInfo(version) — parse from phase 2 response
            //   Phase 3: SDIO_CONNECT(3, 0, 0)
            //   GetAllExtDeviceInfo(version) — optional
            if (device.getVendorId() == VENDOR_SONY) {
                isSonySdioActive = initSonySdioHandshake();
                diag("Sony SDIO active: " + isSonySdioActive);
            }

            // Step 10: Start event drain loop (background thread reads interrupt endpoint)
            if (isSonySdioActive && endpointInterrupt != null) {
                startEventDrainLoop();
            }

            diag("=== openCamera SUCCESS === sdio=" + isSonySdioActive);
            Log.i(TAG, "PTP session opened: " + describeDevice(device));
            JSObject ret = new JSObject();
            ret.put("ok", true);
            ret.put("device", describeDevice(device));
            ret.put("vendor_id", device.getVendorId());
            ret.put("product_id", device.getProductId());
            ret.put("sony_sdio_active", isSonySdioActive);
            // Probe device info (best-effort)
            JSObject info = ptpGetDeviceInfoJS();
            if (info != null) ret.put("device_info", info);
            call.resolve(ret);
        } catch (Exception e) {
            Log.e(TAG, "openCamera failed", e);
            call.reject("openCamera failed: " + e.getMessage());
        }
    }

    // ═════════════════════════════════════════════════════════════════
    // v4.9.0: AlphaBooth helper methods
    // ═════════════════════════════════════════════════════════════════

    /** AlphaBooth: clearEndpointHalt — CLEAR_FEATURE(ENDPOINT_HALT) control transfer. */
    private void clearEndpointHalt(UsbEndpoint endpoint) {
        if (connection == null || endpoint == null) return;
        try {
            int r = connection.controlTransfer(
                0x02,   // bmRequestType: host→device? Actually 0x02 = direction OUT, type standard, recipient endpoint
                0x01,   // bRequest: CLEAR_FEATURE
                0x0000, // wValue: ENDPOINT_HALT selector = 0
                endpoint.getAddress(),  // wIndex: endpoint address
                null, 0, 500
            );
            diag("clearEndpointHalt(0x" + Integer.toHexString(endpoint.getAddress()) + "): " + r);
        } catch (Exception e) {
            diag("clearEndpointHalt failed (non-fatal): " + e.getMessage());
        }
    }

    /** AlphaBooth: drainStaleBulkIn — read up to 4x from epIn with short timeout, discard data. */
    private void drainStaleBulkIn() {
        if (connection == null || endpointIn == null) return;
        try {
            int sz = Math.max(endpointIn.getMaxPacketSize(), 512);
            byte[] buf = new byte[sz];
            for (int i = 0; i < 4; i++) {
                int n = connection.bulkTransfer(endpointIn, buf, buf.length, 120);
                if (n <= 0) return;
                diag("drainStaleBulkIn: drained " + n + "B");
            }
        } catch (Exception ignored) {}
    }

    /**
     * v4.9.0: SONY SDIO 3-phase handshake — ported from AlphaBooth initSonySdioHandshake().
     * This is THE critical piece that makes Sony A7 IV PC Remote work.
     *
     * Phase 1: SDIO_CONNECT(0x9201, {1, 0, 0}) — connect/init
     * Phase 2: SDIO_CONNECT(0x9201, {2, 0, 0}) — negotiate version (from response)
     *          GetExtDeviceInfo(0x9202, {version}) — get extended device info
     * Phase 3: SDIO_CONNECT(0x9201, {3, 0, 0}) — enable data flow
     *          GetAllExtDeviceInfo(0x9209, {version}) — optional
     */
    private boolean initSonySdioHandshake() {
        try {
            // Phase 1
            PtpResponse r1 = sendCommandAndReceive(OP_SONY_SDIO_CONNECT, new int[]{1, 0, 0}, 2500);
            diag("SDIO phase 1: 0x" + Integer.toHexString(r1.code));
            if (r1.code != PTP_RC_OK) return false;

            // Phase 2 — AlphaBooth: send {2, 0, 0}, then parse version from response data
            PtpResponse r2 = sendCommandAndReceive(OP_SONY_SDIO_CONNECT, new int[]{2, 0, 0}, 2500);
            diag("SDIO phase 2: 0x" + Integer.toHexString(r2.code) + " (" + (r2.data != null ? r2.data.length : 0) + "B)");

            // Parse version from phase 2 data (AlphaBooth: iterates versions from data)
            int version = 0;
            if (r2.data != null && r2.data.length >= 4) {
                // AlphaBooth: extract version ints from data, try GetExtDeviceInfo for each
                try {
                    ByteBuffer bb = ByteBuffer.wrap(r2.data).order(ByteOrder.LITTLE_ENDIAN);
                    // Search for plausible version ints
                    while (bb.remaining() >= 4) {
                        int v = bb.getInt();
                        if (v > 0 && v < 0x10000) {
                            // Try GetExtDeviceInfo with this version
                            PtpResponse gedi = sendCommandAndReceive(OP_SONY_GET_EXT_DEVICE_INFO, new int[]{v}, 2500);
                            if (gedi.code == PTP_RC_OK) {
                                version = v;
                                sdioVersion = v;
                                diag("SDIO GetExtDeviceInfo(0x" + Integer.toHexString(v) + "): OK (" + (gedi.data != null ? gedi.data.length : 0) + "B)");
                                break;
                            }
                        }
                    }
                } catch (Exception e) {
                    diag("SDIO version parse failed: " + e.getMessage());
                }
            }
            if (version == 0) {
                // AlphaBooth fallback: try common versions
                int[] tryVersions = {0x0100, 0x0101, 0x0200, 0x0300, 0x0400, 0x0500};
                for (int v : tryVersions) {
                    PtpResponse gedi = sendCommandAndReceive(OP_SONY_GET_EXT_DEVICE_INFO, new int[]{v}, 2500);
                    if (gedi.code == PTP_RC_OK) {
                        version = v; sdioVersion = v;
                        diag("SDIO GetExtDeviceInfo(0x" + Integer.toHexString(v) + "): OK (fallback)");
                        break;
                    }
                }
            }

            // Phase 3
            PtpResponse r3 = sendCommandAndReceive(OP_SONY_SDIO_CONNECT, new int[]{3, 0, 0}, 2500);
            diag("SDIO phase 3: 0x" + Integer.toHexString(r3.code));

            // GetAllExtDeviceInfo (optional)
            if (version != 0) {
                try {
                    PtpResponse gaedi = sendCommandAndReceive(OP_SONY_GET_ALL_EXT_DEVICE_INFO, new int[]{version}, 2500);
                    diag("SDIO GetAllExtDeviceInfo: 0x" + Integer.toHexString(gaedi.code)
                        + " (" + (gaedi.data != null ? gaedi.data.length : 0) + "B)");
                } catch (Exception ignored) {}
            }
            return true;  // Phases executed — SDIO active
        } catch (Exception e) {
            diag("SDIO handshake failed: " + e.getMessage());
            return false;
        }
    }

    /** AlphaBooth: background event drain loop — reads interrupt endpoint for ObjectAdded events. */
    private Thread eventDrainThread = null;

    private void startEventDrainLoop() {
        if (eventDrainThread != null && eventDrainThread.isAlive()) return;
        final UsbDeviceConnection conn = connection;
        final UsbEndpoint intEp = endpointInterrupt;
        if (conn == null || intEp == null) return;
        eventDrainThread = new Thread(() -> {
            int sz = Math.max(intEp.getMaxPacketSize(), 64);
            byte[] buf = new byte[sz];
            while (sessionOpen && conn == connection) {
                try {
                    int read = conn.bulkTransfer(intEp, buf, buf.length, 1000);
                    if (read >= 8) {
                        ByteBuffer hdr = ByteBuffer.wrap(buf, 0, Math.min(read, 12)).order(ByteOrder.LITTLE_ENDIAN);
                        int len = hdr.getInt();
                        int type = hdr.getShort() & 0xFFFF;
                        int code = hdr.getShort() & 0xFFFF;
                        if (type == 4 && len >= 12 && (code == EVENT_SONY_OBJECT_ADDED || code == EVENT_OBJECT_ADDED)) {
                            objectAddedFlag = true;
                            if (!isCapturingPhoto) {
                                // Physical shutter pressed on camera!
                                diag("Physical shutter event (code 0x" + Integer.toHexString(code) + ")");
                                notifyPhysicalShutter();
                            }
                        }
                    }
                    Thread.sleep(60);  // AlphaBooth: delay(60)
                } catch (Exception e) {
                    // Interrupt or connection closed
                }
            }
        }, "ptp-event-drain");
        eventDrainThread.setDaemon(true);
        eventDrainThread.start();
        diag("Event drain loop started");
    }

    /**
     * v4.9.0: Notify JS about physical shutter press.
     * Uses Capacitor's notifyListeners — renderer listens via Capacitor.addListener.
     */
    private void notifyPhysicalShutter() {
        try {
            JSObject data = new JSObject();
            data.put("event", "physicalShutter");
            notifyListeners("physicalShutter", data);
        } catch (Exception ignored) {}
    }

    private String getDiagLog() {
        synchronized (diagLog) {
            return diagLog.toString();
        }
    }

    /**
     * getDeviceInfo() — PTP GetDeviceInfo (model, manufacturer, serial, supported operations).
     */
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
     * capturePhoto() — v4.9.0 AlphaBooth capture flow.
     *
     * For Sony with SDIO active: virtual shutter S1/S2 press sequence via
     * OP_SONY_CONTROL_DEVICE, then poll GetObjectInfo/GetObject(HANDLE_SONY_CAPTURED=0xC001).
     *
     * For non-Sony or SDIO inactive: standard PTP InitiateCapture + GetObjectHandles.
     */
    @PluginMethod
    public void capturePhoto(PluginCall call) {
        if (!sessionOpen || connection == null) {
            call.reject("PTP session not open — call openCamera first");
            return;
        }
        try {
            isCapturingPhoto = true;
            objectAddedFlag = false;
            byte[] jpegBytes = null;
            try {
                int vendorId = (currentDevice != null) ? currentDevice.getVendorId() : 0;
                if (vendorId == VENDOR_SONY && isSonySdioActive) {
                    jpegBytes = captureSonyViaShutter();
                } else {
                    jpegBytes = captureStandardPtp();
                }
            } finally {
                isCapturingPhoto = false;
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
     * v4.9.0: Sony capture via virtual S1/S2 shutter — ported from AlphaBooth capturePhotoBytes.
     * Sequence (AlphaBooth exact):
     *   sendControlCommand(PROP_SONY_SHUTTER_S2=53954, 1)   // S2 half-press
     *   sendControlCommand(PROP_SONY_SHUTTER_S1=53953, 1)   // S1 AF press
     *   delay(60)
     *   sendControlCommand(PROP_SONY_SHUTTER_S1=53953, 2)   // S1 release
     *   delay(350)
     *   sendControlCommand(PROP_SONY_SHUTTER_S2=53954, 2)   // S2 FULL release → SHUTTER FIRES
     *   delay(220)
     *   sendControlCommand(53954, 1)                         // press S2 again
     *   delay(40)
     *   sendControlCommand(53953, 1)                         // S1 press
     *   pollSonyCapturedObject(20000ms)                       // GetObjectInfo/GetObject(0xC001)
     */
    private byte[] captureSonyViaShutter() throws Exception {
        diag("Sony S1/S2 shutter sequence start");
        // Lock-free single sequence (ioMutex omitted — plugin methods are serialized per call)
        sendControlCommand(PROP_SONY_SHUTTER_S2, 1);
        sendControlCommand(PROP_SONY_SHUTTER_S1, 1);
        Thread.sleep(60);
        sendControlCommand(PROP_SONY_SHUTTER_S1, 2);
        Thread.sleep(350);
        sendControlCommand(PROP_SONY_SHUTTER_S2, 2);  // ← SHUTTER FIRES HERE
        Thread.sleep(220);
        sendControlCommand(PROP_SONY_SHUTTER_S2, 1);
        Thread.sleep(40);
        sendControlCommand(PROP_SONY_SHUTTER_S1, 1);
        diag("Shutter sequence complete — polling for captured object");
        return pollSonyCapturedObject(20000);
    }

    /**
     * v4.9.0: sendControlCommand — AlphaBooth pattern for Sony property writes.
     * Sends OP_SONY_CONTROL_DEVICE(0x9207) with 2-byte little-endian value payload
     * via sendCommandWithData (command + data phase).
     */
    private void sendControlCommand(int propCode, int value) {
        byte[] payload = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN)
            .putShort((short) value).array();
        sendCommandWithData(OP_SONY_CONTROL_DEVICE, new int[]{propCode}, payload);
    }

    /**
     * v4.9.0: pollSonyCapturedObject — ported from AlphaBooth pollSonyCapturedObject.
     * Loops GetObjectInfo(HANDLE_SONY_CAPTURED=0xC001) until OK + size>0,
     * then GetObject(0xC001) to fetch full-res JPEG.
     */
    private byte[] pollSonyCapturedObject(long timeoutTotalMs) {
        long deadline = System.currentTimeMillis() + timeoutTotalMs;
        int attempts = 0;
        while (System.currentTimeMillis() < deadline) {
            attempts++;
            try {
                PtpResponse oi = sendCommandAndReceive(PTP_OC_GetObjectInfo, new int[]{HANDLE_SONY_CAPTURED}, 2500);
                if (oi.code == PTP_RC_OK && oi.data != null && oi.data.length >= 12) {
                    // ObjectInfo: offset 8 = ObjectSize (UINT32)
                    long size = ByteBuffer.wrap(oi.data, 8, 4).order(ByteOrder.LITTLE_ENDIAN).getInt() & 0xFFFFFFFFL;
                    if (size > 0) {
                        diag("Capture detected: " + size + "B (attempt " + attempts + ")");
                        // Fetch full object
                        PtpResponse obj = sendCommandAndReceive(PTP_OC_GetObject, new int[]{HANDLE_SONY_CAPTURED}, 15000);
                        if (obj.code == PTP_RC_OK && obj.data != null && obj.data.length > 4096) {
                            // AlphaBooth: check SOI first; else extractEmbeddedJpeg
                            if ((obj.data[0] & 0xFF) == 0xFF && (obj.data[1] & 0xFF) == 0xD8) {
                                return obj.data;  // already a JPEG
                            }
                            byte[] embedded = extractEmbeddedJpeg(obj.data);
                            return embedded != null ? embedded : obj.data;
                        }
                        diag("GetObject incomplete: " + (obj.data != null ? obj.data.length : 0) + "B");
                    }
                }
            } catch (Exception e) {
                diag("poll attempt " + attempts + " error: " + e.getMessage());
            }
            try { Thread.sleep(300); } catch (InterruptedException ignored) { return null; }
        }
        diag("pollSonyCapturedObject: timeout after " + attempts + " attempts");
        return null;
    }

    /** AlphaBooth: extractEmbeddedJpeg — parse offset/size header, fallback to SOI scan. */
    private byte[] extractEmbeddedJpeg(byte[] data) {
        if (data.length < 16) return null;
        try {
            ByteBuffer hdr = ByteBuffer.wrap(data, 0, 8).order(ByteOrder.LITTLE_ENDIAN);
            int offset = hdr.getInt();
            int size = hdr.getInt();
            if (offset >= 8 && offset < data.length - 2 && size >= 16 && size <= data.length - offset) {
                if ((data[offset] & 0xFF) == 0xFF && (data[offset + 1] & 0xFF) == 0xD8) {
                    byte[] out = new byte[size];
                    System.arraycopy(data, offset, out, 0, size);
                    return out;
                }
            }
        } catch (Exception ignored) {}
        // Fallback: scan for SOI
        int soi = findJpegSOI(data);
        if (soi < 0) return null;
        int eoi = findJpegEOI(data);
        if (eoi <= soi) return null;
        byte[] out = new byte[eoi - soi + 1];
        System.arraycopy(data, soi, out, 0, out.length);
        return out;
    }

    /** Standard PTP capture (non-Sony or SDIO inactive) — previous flow. */
    private byte[] captureStandardPtp() {
        try {
            PtpResponse r = sendCommandAndReceive(PTP_OC_InitiateCapture, new int[]{0, 0}, 4000);
            if (r.code != PTP_RC_OK && r.code != PTP_RC_DeviceBusy) {
                diag("InitiateCapture: 0x" + Integer.toHexString(r.code));
                return null;
            }
            // Wait for ObjectAdded event via interrupt endpoint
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
     * getLiveViewFrame() — v4.9.0 AlphaBooth pattern for Sony:
     * Sony SDIO live view = GetObject(HANDLE_SONY_LIVEVIEW is NOT used by AlphaBooth for LV;
     * AlphaBooth's startLiveviewPolling uses sendCommandAndReceive pattern which we replicate
     * via OP_SONY_SDIO_CONNECT data channel → but the decompiled loop was not recoverable.
     * Practical approach (per AlphaBooth constants): live view JPEG comes via GetObject on a
     * special handle. AlphaBooth defines HANDLE_SONY_LIVEVIEW=0xC002 but its polling body was
     * not decompilable; the reliable vendor op is OP_SONY_SDIO_CONNECT with phase param.
     *
     * We implement: GetObject(0xC002) → extractEmbeddedJpeg. If that fails, we report
     * not-enabled so renderer falls back to capture-only mode (photo quality is full-res
     * from DSLR — booth still works). Canon/Nikon use their vendor live-view ops.
     */
    @PluginMethod
    public void getLiveViewFrame(PluginCall call) {
        if (!sessionOpen || connection == null) {
            call.reject("PTP session not open — call openCamera first");
            return;
        }
        try {
            int vendorId = (currentDevice != null) ? currentDevice.getVendorId() : 0;
            PtpResponse r = null;

            if (vendorId == VENDOR_SONY) {
                // v4.9.0: Sony live view via GetObject(HANDLE_SONY_LIVEVIEW=0xC002)
                try {
                    r = sendCommandAndReceive(PTP_OC_GetObject, new int[]{HANDLE_SONY_LIVEVIEW}, 2500);
                } catch (Exception e) {
                    r = null;
                }
            } else if (vendorId == 1193) {       // Canon
                if (!liveViewEnabled) {
                    sendCommandAndReceive(PTP_OC_CANON_RemoteLiveView, new int[]{1, 0}, 2500);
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

            if (r == null || r.code != PTP_RC_OK || r.data == null || r.data.length < 16) {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", true);
                ret.put("enabled", false);
                ret.put("message", "Live view not enabled"
                    + (vendorId == VENDOR_SONY
                        ? " — mode foto-only aktif; tekan tombol capture untuk foto full-res dari DSLR"
                        : " — turn on Live View on the DSLR"));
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

    private static final int HANDLE_SONY_LIVEVIEW = 0xC002; // -16382 — AlphaBooth constant

    private boolean liveViewEnabled = false;

    /**
     * closeCamera() — release PTP interface and close USB device.
     */
    @PluginMethod
    public void closeCamera(PluginCall call) {
        closeCameraInternal();
        JSObject ret = new JSObject();
        ret.put("ok", true);
        call.resolve(ret);
    }

    // ═════════════════════════════════════════════════════════════════
    // PTP protocol implementation
    // ═════════════════════════════════════════════════════════════════

    /**
     * Build a PTP command container and send it over the OUT endpoint.
     *
     * PTP Container structure (ISO 15740):
     *   Offset  Field           Size    Description
     *   0       Length          UINT32  Total container length in bytes (header + params)
     *   4       Type            UINT16  1=Command, 2=Data, 3=Response
     *   6       Code            UINT16  Operation code (e.g. 0x1002 OpenSession)
     *   8       TransactionID   UINT32  Incremental transaction identifier
     *   12      Parameters      UINT32[N] (N = 0..5)
     *
     * Header = 12 bytes. Total = 12 + 4*nParams.
     *
     * v4.8.2 CRITICAL FIX: previous version used putShort for Length (2 bytes) instead of
     * putInt (4 bytes), and allocated 8 + nParams*4 instead of 12 + nParams*4. This caused
     * (a) buffer overflow by 2 bytes, (b) malformed PTP packets that all DSLRs (especially
     * Sony) reject. Canon/Nikon sometimes tolerated the corruption; Sony strictly rejects.
     */
    private int sendCommand(int operation, int[] params) {
        if (connection == null || endpointOut == null) return -1;
        int nParams = (params == null) ? 0 : Math.min(params.length, 5);
        int size = 12 + nParams * 4; // length(4) + type(2) + code(2) + txid(4) + params
        ByteBuffer buf = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(size);                                // container length (UINT32)
        buf.putShort((short) PTP_CONTAINER_TYPE_COMMAND); // type (UINT16)
        buf.putShort((short) operation);                  // code (UINT16)
        // v4.8.3: POST-increment transaction id (OpenSession uses TID=0)
        int currentTid = sessionTransactionId;
        buf.putInt(currentTid);                            // transaction id (UINT32)
        sessionTransactionId = currentTid + 1;             // increment for NEXT call
        for (int i = 0; i < nParams; i++) buf.putInt(params[i]);
        byte[] payload = buf.array();
        Log.d(TAG, "PTP send: op=0x" + Integer.toHexString(operation) + " size=" + size + " txid=" + currentTid);
        // v4.8.5: increased timeout 3000ms → 5000ms (Sony sometimes slow to accept command)
        int written = connection.bulkTransfer(endpointOut, payload, payload.length, 5000);
        // v4.8.5: Check for short write — all bytes must be transferred
        if (written != payload.length) {
            Log.w(TAG, "PTP send: short write! written=" + written + " expected=" + payload.length);
        }
        return written;
    }

    /**
     * v4.9.0: sendCommandAndReceive — ported from AlphaBooth (private sendCommandAndReceive).
     * Sends command, reads data containers until RESPONSE, accumulates data bytes.
     * Supports explicitTxId (OpenSession needs 0). Up to 8 container round-trips.
     * This replaces sendOperationWithDataPhase for the AlphaBooth-style code paths.
     */
    private PtpResponse sendCommandAndReceive(int opCode, int[] params, int timeoutMs) {
        return sendCommandAndReceive(opCode, params, timeoutMs, null);
    }

    private PtpResponse sendCommandAndReceive(int opCode, int[] params, int timeoutMs, Integer explicitTxId) {
        PtpResponse result = new PtpResponse();
        if (connection == null || endpointOut == null || endpointIn == null) {
            result.code = -1;
            return result;
        }
        // Determine TID
        int tid;
        if (explicitTxId != null) {
            tid = explicitTxId.intValue();
        } else {
            tid = sessionTransactionId;
            sessionTransactionId = tid + 1;
        }
        // Build command container (12 + params*4)
        int size = 12 + (params == null ? 0 : params.length * 4);
        ByteBuffer buf = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(size);
        buf.putShort((short) PTP_CONTAINER_TYPE_COMMAND);
        buf.putShort((short) opCode);
        buf.putInt(tid);
        if (params != null) for (int p : params) buf.putInt(p);
        byte[] payload = buf.array();
        int written = connection.bulkTransfer(endpointOut, payload, payload.length, timeoutMs);
        if (written != payload.length) {
            result.code = -3;
            diag("PTP send 0x" + Integer.toHexString(opCode) + " incomplete: " + written + "/" + payload.length);
            return result;
        }
        // Read containers until RESPONSE (AlphaBooth: up to 8 containers, accumulate data)
        ByteArrayOutputStream accum = new ByteArrayOutputStream();
        for (int round = 0; round < 8; round++) {
            ContainerRead cr = readContainer(timeoutMs);
            if (cr == null) {
                result.code = -2;
                return result;
            }
            if (cr.type == PTP_CONTAINER_TYPE_DATA) {
                if (cr.body != null && cr.body.length > 0) accum.write(cr.body, 0, cr.body.length);
                continue;  // keep reading until RESPONSE
            }
            if (cr.type == PTP_CONTAINER_TYPE_RESPONSE) {
                result.code = cr.code;
                result.params = cr.params;
                byte[] data = accum.toByteArray();
                if (data.length > 0) result.data = data;
                return result;
            }
            // EVENT or unknown — skip (AlphaBooth loop handles by isData flag; we skip)
        }
        result.code = -4;  // too many containers without RESPONSE
        return result;
    }

    /** v4.9.0: AlphaBooth-style container read with multi-packet + ZLP retry. */
    private static class ContainerRead {
        int type; int code; int[] params = new int[0]; byte[] body;
    }

    private ContainerRead readContainer(int timeoutMs) {
        if (connection == null || endpointIn == null) return null;
        try {
            int packetSize = Math.max(endpointIn.getMaxPacketSize(), 512);
            byte[] firstBuf = new byte[Math.max(packetSize, 16384)];
            // ZLP retry: AlphaBooth retries up to 5x when read == 0 (zero-length packet)
            int read = 0;
            for (int zlp = 0; zlp < 5; zlp++) {
                read = connection.bulkTransfer(endpointIn, firstBuf, firstBuf.length, timeoutMs);
                if (read != 0) break;
            }
            if (read < 12) return null;
            ByteBuffer header = ByteBuffer.wrap(firstBuf, 0, 12).order(ByteOrder.LITTLE_ENDIAN);
            long totalLenUnsigned = header.getInt() & 0xFFFFFFFFL;
            int type = header.getShort() & 0xFFFF;
            int code = header.getShort() & 0xFFFF;
            header.getInt(); // transaction id
            boolean isUnknownLength = totalLenUnsigned == 0xFFFFFFFFL;

            ContainerRead cr = new ContainerRead();
            cr.type = type;
            cr.code = code;

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!isUnknownLength && totalLenUnsigned >= 12 && totalLenUnsigned < 0x1000001) {
                int expected = (int) totalLenUnsigned - 12;
                int alreadyRead = Math.max(read - 12, 0);
                int initialBody = (int) Math.min(alreadyRead, Math.max(totalLenUnsigned - 12, 0));
                if (initialBody > 0) out.write(firstBuf, 12, initialBody);
                // Multi-packet: keep reading if we haven't got all expected bytes AND
                // last read was full-packet (AlphaBooth condition)
                byte[] extraBuf = new byte[32768];
                int lastRead = read;
                while (out.size() < expected) {
                    if (lastRead != firstBuf.length && lastRead % packetSize != 0) break;
                    int n = connection.bulkTransfer(endpointIn, extraBuf, extraBuf.length, timeoutMs);
                    if (n <= 0) break;
                    out.write(extraBuf, 0, n);
                    lastRead = n;
                    if (out.size() > 24 * 1024 * 1024) break;  // 24MB safety cap
                }
            } else {
                // Unknown length: read until short packet
                int alreadyRead = Math.max(read - 12, 0);
                if (alreadyRead > 0) out.write(firstBuf, 12, alreadyRead);
                byte[] extraBuf = new byte[32768];
                int lastRead = read;
                while (true) {
                    if (lastRead != firstBuf.length && lastRead % packetSize != 0) break;
                    int n = connection.bulkTransfer(endpointIn, extraBuf, extraBuf.length, timeoutMs);
                    if (n <= 0) break;
                    out.write(extraBuf, 0, n);
                    lastRead = n;
                    if (out.size() > 24 * 1024 * 1024) break;
                }
            }
            cr.body = out.toByteArray();
            // Parse params from response (first 12 bytes of first packet)
            if (type == PTP_CONTAINER_TYPE_RESPONSE && read >= 12) {
                int paramCount = (Math.min((int) totalLenUnsigned, read) - 12) / 4;
                if (paramCount < 0) paramCount = 0;
                if (paramCount > 5) paramCount = 5;
                cr.params = new int[paramCount];
                ByteBuffer bb = ByteBuffer.wrap(firstBuf, 0, read).order(ByteOrder.LITTLE_ENDIAN);
                bb.getInt(); bb.getShort(); bb.getShort(); bb.getInt(); // skip header
                for (int i = 0; i < paramCount; i++) cr.params[i] = bb.getInt();
            }
            Log.d(TAG, "PTP container: type=" + type + " code=0x" + Integer.toHexString(code)
                + " len=" + totalLenUnsigned + " body=" + cr.body.length);
            return cr;
        } catch (Exception e) {
            Log.w(TAG, "readContainer error: " + e.getMessage());
            return null;
        }
    }

    /**
     * v4.9.0: sendCommandWithData — ported from AlphaBooth (command + data OUT phase).
     * Used by sendControlCommand for OP_SONY_CONTROL_DEVICE property writes.
     * Sends command container, then data container, then reads response.
     */
    private PtpResponse sendCommandWithData(int opCode, int[] params, byte[] dataPayload) {
        PtpResponse result = new PtpResponse();
        if (connection == null || endpointOut == null || endpointIn == null) {
            result.code = -1; return result;
        }
        int tid = sessionTransactionId;
        sessionTransactionId = tid + 1;
        // Command container
        int cmdSize = 12 + (params == null ? 0 : params.length * 4);
        ByteBuffer cmd = ByteBuffer.allocate(cmdSize).order(ByteOrder.LITTLE_ENDIAN);
        cmd.putInt(cmdSize);
        cmd.putShort((short) PTP_CONTAINER_TYPE_COMMAND);
        cmd.putShort((short) opCode);
        cmd.putInt(tid);
        if (params != null) for (int p : params) cmd.putInt(p);
        byte[] cmdPayload = cmd.array();
        int written1 = connection.bulkTransfer(endpointOut, cmdPayload, cmdPayload.length, 2500);
        if (written1 != cmdPayload.length) {
            result.code = -3;
            diag("sendWithData cmd incomplete: " + written1 + "/" + cmdPayload.length);
            return result;
        }
        // Data container
        int dataSize = 12 + dataPayload.length;
        ByteBuffer data = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN);
        data.putInt(dataSize);
        data.putShort((short) PTP_CONTAINER_TYPE_DATA);
        data.putShort((short) opCode);
        data.putInt(tid);
        data.put(dataPayload);
        byte[] dataPayloadBuf = data.array();
        int written2 = connection.bulkTransfer(endpointOut, dataPayloadBuf, dataPayloadBuf.length, 2500);
        if (written2 != dataPayloadBuf.length) {
            result.code = -3;
            diag("sendWithData payload incomplete: " + written2 + "/" + dataPayloadBuf.length);
            return result;
        }
        // Read response
        PtpResponse resp = sendCommandAndReceiveReadResponseOnly(2500);
        return resp;
    }

    /** v4.9.0: read just the response container (skip data). Helper for sendCommandWithData. */
    private PtpResponse sendCommandAndReceiveReadResponseOnly(int timeoutMs) {
        PtpResponse result = new PtpResponse();
        for (int round = 0; round < 3; round++) {
            ContainerRead cr = readContainer(timeoutMs);
            if (cr == null) { result.code = -2; return result; }
            if (cr.type == PTP_CONTAINER_TYPE_RESPONSE) {
                result.code = cr.code;
                result.params = cr.params;
                return result;
            }
            // skip DATA containers
        }
        result.code = -4;
        return result;
    }

    /**
     * Read a PTP response container from the IN endpoint.
     *
     * v4.8.2 CRITICAL FIX: Length field is UINT32 (4 bytes), not UINT16 (2 bytes).
     * v4.8.3: Log human-readable PTP response code name for debugging.
     * v4.8.5: Verify container type is RESPONSE (3). If it's DATA (2) or EVENT (4),
     *         skip it and read the next container. Some cameras send an extra DATA
     *         container before the RESPONSE, which my old code misinterpreted as the
     *         response (treating data's 'code' field as response code).
     */
    private PtpResponse readResponse(int timeoutMs) {
        PtpResponse r = new PtpResponse();
        if (connection == null || endpointIn == null) {
            r.code = -1; return r;
        }
        // v4.8.5: Read up to 3 containers looking for a RESPONSE type.
        // Some cameras send DATA or EVENT containers before the actual RESPONSE.
        for (int retry = 0; retry < 3; retry++) {
            byte[] buf = new byte[Math.max(512, endpointIn.getMaxPacketSize())];
            int n = connection.bulkTransfer(endpointIn, buf, buf.length, timeoutMs);
            if (n < 0) {
                r.code = -2;
                Log.w(TAG, "PTP recv: bulkTransfer failed (timeout/error), n=" + n + " retry=" + retry);
                return r;
            }
            if (n < 12) {
                r.code = -2;
                Log.w(TAG, "PTP recv: short read, n=" + n + " (expected >= 12) retry=" + retry);
                return r;
            }
            ByteBuffer bb = ByteBuffer.wrap(buf, 0, n).order(ByteOrder.LITTLE_ENDIAN);
            int length = bb.getInt();           // container length (UINT32)
            int type = bb.getShort() & 0xFFFF;
            r.code = bb.getShort() & 0xFFFF;
            int respTid = bb.getInt();          // transaction id (UINT32)
            int paramCount = (Math.min(length, n) - 12) / 4;
            if (paramCount < 0) paramCount = 0;
            if (paramCount > 5) paramCount = 5;
            r.params = new int[paramCount];
            for (int i = 0; i < paramCount; i++) r.params[i] = bb.getInt();
            Log.d(TAG, "PTP recv: code=0x" + Integer.toHexString(r.code)
                + " (" + ptpResponseCodeName(r.code) + ") len=" + length
                + " type=" + type + " txid=" + respTid + " params=" + paramCount + " retry=" + retry);
            // v4.8.5: Only accept RESPONSE containers (type=3).
            // DATA (type=2) and EVENT (type=4) containers are not responses —
            // skip them and read the next container.
            if (type == PTP_CONTAINER_TYPE_RESPONSE) {
                return r;  // got the actual response
            }
            Log.w(TAG, "PTP recv: got non-response container type=" + type + " — reading next...");
            // Continue loop to read next container
        }
        // Fell through after 3 retries — return last parsed (might be wrong type)
        Log.w(TAG, "PTP recv: gave up after 3 non-response containers");
        return r;
    }

    /**
     * v4.8.3: Human-readable PTP response code name for debugging.
     * Reference: PTP ISO 15740 standard response codes.
     */
    private String ptpResponseCodeName(int code) {
        switch (code) {
            case 0x2001: return "OK";
            case 0x2002: return "InvalidParameter";
            case 0x2003: return "SessionNotOpen";
            case 0x2004: return "InvalidTransactionID";
            case 0x2005: return "OperationNotSupported";
            case 0x2006: return "ParameterNotSupported";
            case 0x200A: return "StoreNotAvailable / DeviceBusy";
            case 0x2019: return "DeviceBusy";
            case 0x201E: return "SessionAlreadyOpen";
            case 0xA001: return "VendorExtensionNotSupported";
            case -1: return "NoConnection";
            case -2: return "ShortRead";
            case -3: return "SendFailed";
            default: return "Unknown_0x" + Integer.toHexString(code);
        }
    }

    /**
     * Send a command + optionally receive/send data, then read response.
     *
     * v4.8.2 CRITICAL FIX: data container Length field parsed as UINT32 (was UINT16).
     */
    private PtpResponse sendOperationWithDataPhase(int operation, int[] params, int phase) {
        PtpResponse resp = new PtpResponse();
        if (connection == null) { resp.code = -1; return resp; }
        int written = sendCommand(operation, params);
        if (written < 0) { resp.code = -3; return resp; }

        // RECEIVE phase: read data container then response
        if (phase == PHASE_RECEIVE) {
            byte[] buf = new byte[Math.max(16384, endpointIn.getMaxPacketSize() * 4)];
            ByteArrayOutputStream accum = new ByteArrayOutputStream();
            long deadline = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < deadline) {
                int n = connection.bulkTransfer(endpointIn, buf, buf.length, 1500);
                if (n <= 0) break;
                accum.write(buf, 0, n);
                // PTP data container signals end when transfer is short or < max packet size
                if (n < endpointIn.getMaxPacketSize()) break;
            }
            byte[] full = accum.toByteArray();
            if (full.length >= 12) {
                ByteBuffer bb = ByteBuffer.wrap(full, 0, Math.min(full.length, 12)).order(ByteOrder.LITTLE_ENDIAN);
                int length = bb.getInt();  // container length (UINT32 — v4.8.2 fix)
                int type = bb.getShort() & 0xFFFF;
                bb.getShort(); // code (unused for data container)
                bb.getInt();   // transaction id (unused)
                if (type == PTP_CONTAINER_TYPE_DATA) {
                    // Data length = total container length - header (12 bytes)
                    int dataLen = Math.min(full.length, length) - 12;
                    if (dataLen > 0) {
                        resp.data = new byte[dataLen];
                        System.arraycopy(full, 12, resp.data, 0, dataLen);
                    }
                }
            }
            // v4.8.5 BUG FIX: read response WITHOUT losing resp.data.
            // Previous code: `resp = readResponse(3000);` — this reassigned resp to a
            // NEW PtpResponse object, throwing away resp.data that was just parsed!
            // Now: read response into a separate variable and merge fields.
            PtpResponse response = readResponse(5000);  // v4.8.5: 5000ms (was 3000ms)
            resp.code = response.code;
            resp.params = response.params;
            // resp.data preserved from above
            if (resp.data == null && response.data != null) {
                resp.data = response.data;  // fallback: some cameras send data in response container
            }
            return resp;
        }

        // For commands without data phase, just read response
        // v4.8.5: increased timeout 3000ms → 5000ms (Sony sometimes slow to respond)
        resp = readResponse(5000);
        return resp;
    }

    /**
     * v4.8.4: Track last PTP response code so openCamera can surface it in the reject
     * message to the JS caller. Without this, the user sees generic 'OpenSession failed'
     * and we can't diagnose the actual PTP error (DeviceBusy, InvalidParameter, etc.).
     */
    private int lastPtpResponseCode = 0;
    private String lastPtpResponseName = "";

    private boolean ptpOpenSession() {
        // v4.9.0: AlphaBooth pattern — OpenSession uses explicitTxId=0:
        //   sendCommandAndReceive(4098, {1}, 3000, explicitTxId=0)
        //   After success: transactionId = 1
        // Retry up to 4 attempts (AlphaBooth uses 4), with drain+halt-clear on retry.
        lastPtpResponseCode = 0;
        lastPtpResponseName = "";
        for (int attempt = 0; attempt < 4; attempt++) {
            // v4.9.0: Reset TID — every OpenSession must use TID=0 (explicit)
            PtpResponse r = sendCommandAndReceive(PTP_OC_OpenSession, new int[]{1}, 3000, Integer.valueOf(0));
            lastPtpResponseCode = r.code;
            lastPtpResponseName = ptpResponseCodeName(r.code);
            diag("OpenSession #" + (attempt + 1) + ": 0x" + Integer.toHexString(r.code));
            if (r.code == PTP_RC_OK) {
                sessionOpen = true;
                liveViewEnabled = false;
                sessionTransactionId = 1;  // AlphaBooth: reset to 1 after OpenSession
                return true;
            }
            if (r.code == 0x201E) {  // SessionAlreadyOpen
                diag("Sesi sebelumnya masih terbuka (0x201E). Mencoba tutup & buka ulang...");
                try {
                    sendCommandAndReceive(PTP_OC_CloseSession, new int[0], 400, null);
                } catch (Exception ignored) {}
                sessionOpen = false;
                // Retry recovery: clearEndpointHalt + drainStaleBulkIn (AlphaBooth pattern)
                try { Thread.sleep(300); } catch (InterruptedException ignored) {}
                clearEndpointHalt(endpointOut);
                clearEndpointHalt(endpointIn);
                try { Thread.sleep(200); } catch (InterruptedException ignored) {}
                drainStaleBulkIn();
            } else if (r.code == 0x2019) {  // DeviceBusy
                try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
                continue;
            } else {
                // Generic retry recovery (AlphaBooth does clearHalt+drain on retry)
                try { Thread.sleep(500); } catch (InterruptedException ignored) {}
                clearEndpointHalt(endpointIn);
                drainStaleBulkIn();
            }
        }
        return false;
    }

    private JSObject ptpGetDeviceInfoJS() {
        try {
            PtpResponse r = sendOperationWithDataPhase(PTP_OC_GetDeviceInfo, new int[0], PHASE_RECEIVE);
            if (r.code != PTP_RC_OK || r.data == null || r.data.length < 6) return null;
            ByteBuffer bb = ByteBuffer.wrap(r.data).order(ByteOrder.LITTLE_ENDIAN);
            int standardVersion = bb.getShort() & 0xFFFF;
            int vendorExtId = bb.getInt();
            int vendorExtVersion = bb.getShort() & 0xFFFF;
            String vendorExtDesc = readPTPString(bb);
            String functionalMode = readPTPString(bb); // functional mode (0=standard)
            // Operations supported
            int opCount = bb.getShort() & 0xFFFF;
            int[] ops = new int[opCount];
            for (int i = 0; i < opCount; i++) ops[i] = bb.getShort() & 0xFFFF;
            // Events supported
            int evCount = bb.getShort() & 0xFFFF;
            for (int i = 0; i < evCount; i++) bb.getShort();
            // Device properties supported
            int dpCount = bb.getShort() & 0xFFFF;
            for (int i = 0; i < dpCount; i++) bb.getShort();
            // Capture formats
            int cfCount = bb.getShort() & 0xFFFF;
            for (int i = 0; i < cfCount; i++) bb.getShort();
            // Image formats
            int iformCount = bb.getShort() & 0xFFFF;
            for (int i = 0; i < iformCount; i++) bb.getShort();
            String manufacturer = readPTPString(bb);
            String model = readPTPString(bb);
            String deviceVersion = readPTPString(bb);
            String serialNumber = readPTPString(bb);

            JSObject info = new JSObject();
            info.put("manufacturer", manufacturer);
            info.put("model", model);
            info.put("device_version", deviceVersion);
            info.put("serial_number", serialNumber);
            info.put("vendor_ext_id", vendorExtId);
            info.put("operations_supported", opCount);
            return info;
        } catch (Exception e) {
            Log.w(TAG, "GetDeviceInfo parse failed: " + e.getMessage());
            return null;
        }
    }

    private String readPTPString(ByteBuffer bb) {
        try {
            int n = bb.get() & 0xFF; // number of characters
            if (n == 0) return "";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) sb.append((char) (bb.getShort() & 0xFFFF));
            return sb.toString();
        } catch (Exception e) { return ""; }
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
            int length = bb.getShort() & 0xFFFF;
            int type = bb.getShort() & 0xFFFF; // 4 = event
            int event = bb.getShort() & 0xFFFF;
            bb.getInt(); // transaction
            if (event == 0x4002) { // ObjectAdded
                return bb.getInt();
            }
            if (event == 0x400D) { // CaptureComplete
                // some cameras send this first; continue waiting for ObjectAdded
                continue;
            }
        }
        return 0;
    }

    /** Get the latest object handle on the camera (fallback when interrupt event is missed). */
    private int getLatestObjectHandle() {
        PtpResponse r = sendOperationWithDataPhase(
            PTP_OC_GetObjectHandles,
            new int[]{ 0xFFFFFFFF, 0x0000, 0x00000000 },
            PHASE_RECEIVE
        );
        if (r.code != PTP_RC_OK || r.data == null || r.data.length < 4) return 0;
        ByteBuffer bb = ByteBuffer.wrap(r.data).order(ByteOrder.LITTLE_ENDIAN);
        int count = bb.getInt();
        if (count <= 0) return 0;
        // Read all handles, return the last one (presumed newest)
        int last = 0;
        for (int i = 0; i < count; i++) last = bb.getInt();
        return last;
    }

    /** GetObject(handle) — fetch the file bytes for a given handle. */
    private byte[] getObject(int handle) {
        PtpResponse r = sendOperationWithDataPhase(PTP_OC_GetObject, new int[]{ handle }, PHASE_RECEIVE);
        if (r.code != PTP_RC_OK || r.data == null) return null;
        return r.data;
    }

    // ═════════════════════════════════════════════════════════════════
    // Helpers
    // ═════════════════════════════════════════════════════════════════

    private static class PtpResponse {
        int code = -1;
        int[] params = new int[0];
        byte[] data = null;
    }

    private boolean isPTPDevice(UsbDevice device) {
        if (device == null) return false;
        // Direct interface check
        int n = device.getInterfaceCount();
        for (int i = 0; i < n; i++) {
            UsbInterface iface = device.getInterface(i);
            if (iface.getInterfaceClass() == USB_CLASS_PTP) return true;
        }
        // Device-level fallback (some older devices)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            if (device.getDeviceClass() == USB_CLASS_PTP) return true;
        }
        // v4.8.1: Vendor fallback for Sony Alpha (ILCE) in PC Remote mode.
        // Sony A7 IV / A7R V / A1 / A9 III in PC Remote mode present themselves
        // with USB class 6 (Image / PTP) — already covered above. But older Sony
        // firmware sometimes reports class 0 (vendor-specific) at device level
        // while the interface is still class 6. Catch via vendor ID.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            int vid = device.getVendorId();
            if (vid == VENDOR_SONY) {
                String pname = device.getProductName();
                if (pname != null && (pname.contains("ILCE") || pname.contains("ILME")
                    || pname.contains("DSLR-A") || pname.contains("SLT-A"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private UsbInterface findPTPInterface(UsbDevice device) {
        // v4.9.0: AlphaBooth 3-tier interface selection (findPreferredPtpInterface):
        //   Tier 1: class=6 + subclass=1 + protocol=1 + hasBulkPair
        //   Tier 2: class=6 + hasBulkPair
        //   Tier 3: class=255 (vendor-specific) + vendorId==Sony + hasBulkPair
        int n = device.getInterfaceCount();
        // Tier 1: full PTP still-image interface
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
        // Tier 2: class 6 with bulk pair
        for (int i = 0; i < n; i++) {
            UsbInterface iface = device.getInterface(i);
            if (iface.getInterfaceClass() == 6 && hasBulkPair(iface)) {
                diag("PTP interface tier2 #" + i + " (class 6 + bulk pair)");
                return iface;
            }
        }
        // Tier 3: vendor-specific class 255 for Sony
        if (device.getVendorId() == VENDOR_SONY) {
            for (int i = 0; i < n; i++) {
                UsbInterface iface = device.getInterface(i);
                if (iface.getInterfaceClass() == 255 && hasBulkPair(iface)) {
                    diag("PTP interface tier3 #" + i + " (vendor 255 Sony + bulk pair)");
                    return iface;
                }
            }
        }
        // Fallback: old logic — any class-6 with bulk endpoints
        for (int i = 0; i < n; i++) {
            UsbInterface iface = device.getInterface(i);
            if (iface.getInterfaceClass() == 6 && iface.getEndpointCount() > 0) {
                diag("PTP interface fallback #" + i);
                return iface;
            }
        }
        return null;
    }

    /** AlphaBooth: hasBulkPair — interface has both bulk IN and bulk OUT endpoints. */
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

    private String buildDeviceId(UsbDevice device) {
        // Stable id: vendorId-productId-serial-iface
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
        String vendor = lookupVendorName(device.getVendorId());
        sb.append(vendor);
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
        // Common DSLR vendor IDs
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

    private int findJpegSOI(byte[] data) {
        for (int i = 0; i < data.length - 1; i++) {
            if ((data[i] & 0xFF) == 0xFF && (data[i+1] & 0xFF) == 0xD8) return i;
        }
        return -1;
    }

    private int findJpegEOI(byte[] data) {
        for (int i = data.length - 2; i >= 0; i--) {
            if ((data[i] & 0xFF) == 0xFF && (data[i+1] & 0xFF) == 0xD9) return i + 1;
        }
        return -1;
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

    private void closeCameraInternal() {
        try {
            if (sessionOpen && connection != null) {
                sendOperationWithDataPhase(PTP_OC_CloseSession, new int[0], PHASE_NONE);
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
        connection = null;
        ptpInterface = null;
        endpointIn = null;
        endpointOut = null;
        endpointInterrupt = null;
        currentDevice = null;
    }
}
