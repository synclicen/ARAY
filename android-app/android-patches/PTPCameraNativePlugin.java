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

    // PTP USB class — Image (Still Image Capture)
    private static final int USB_CLASS_PTP = 6;          // 0x06 — Image class
    private static final int PTP_SUBCLASS = 1;           // 0x01 — Still Image Capture
    private static final int PTP_PROTOCOL = 1;           // 0x01 — PTP / Picture Transfer Protocol

    // PTP operation codes (ISO 15740)
    private static final int PTP_OC_OpenSession          = 0x1002;
    private static final int PTP_OC_CloseSession         = 0x1003;
    private static final int PTP_OC_GetDeviceInfo        = 0x1001;
    private static final int PTP_OC_InitiateCapture      = 0x100E;
    private static final int PTP_OC_GetObject            = 0x1009;
    private static final int PTP_OC_DeleteObject         = 0x100B;
    private static final int PTP_OC_GetNumObjects        = 0x1006;
    private static final int PTP_OC_GetStorageIDs        = 0x1004;
    private static final int PTP_OC_GetStorageInfo       = 0x1005;
    private static final int PTP_OC_GetObjectHandles     = 0x1007;

    // Vendor-specific live view opcodes
    private static final int PTP_OC_CANON_RemoteLiveView     = 0x9116;
    private static final int PTP_OC_CANON_GetLiveViewImage  = 0x9120;
    private static final int PTP_OC_NIKON_GetLiveViewImage  = 0x9201;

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
    private int sessionTransactionId = 0;
    private boolean sessionOpen = false;
    private boolean permissionGranted = false;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final BroadcastReceiver usbReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (ACTION_USB_PERMISSION.equals(action)) {
                synchronized (this) {
                    UsbDevice device = (UsbDevice) intent.getParcelableExtra(UsbManager.EXTRA_DEVICE);
                    if (intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)) {
                        if (device != null) {
                            permissionGranted = true;
                            Log.i(TAG, "USB permission GRANTED for device: " + device.getDeviceName());
                        }
                    } else {
                        Log.w(TAG, "USB permission DENIED");
                        permissionGranted = false;
                    }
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
                getContext().registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                getContext().registerReceiver(usbReceiver, filter);
            }
            Log.i(TAG, "PTPCameraNativePlugin loaded — USB Host registered");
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

        try {
            PendingIntent pi = buildPendingIntent();
            usbManager.requestPermission(device, pi);
            // Resolve optimistically — permission result arrives async via BroadcastReceiver.
            // Caller should poll hasPermission or just proceed to openCamera (which will reject
            // gracefully if permission is missing).
            JSObject ret = new JSObject();
            ret.put("granted", false);
            ret.put("message", "Permission dialog shown — please approve, then call openCamera");
            call.resolve(ret);
        } catch (Exception e) {
            call.reject("requestPermission failed: " + e.getMessage());
        }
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
                // Try to request permission synchronously-ish
                try {
                    PendingIntent pi = buildPendingIntent();
                    usbManager.requestPermission(device, pi);
                } catch (Exception ignored) {}
                // Give the user a moment to approve
                try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
                if (!usbManager.hasPermission(device)) {
                    call.reject("USB permission not granted for " + deviceId);
                    return;
                }
            }

            // Find the PTP interface (class=6)
            ptpInterface = findPTPInterface(device);
            if (ptpInterface == null) {
                call.reject("No PTP interface found on device. The DSLR may not support PTP.");
                return;
            }

            // Endpoints
            endpointIn = null;
            endpointOut = null;
            endpointInterrupt = null;
            int n = ptpInterface.getEndpointCount();
            for (int i = 0; i < n; i++) {
                UsbEndpoint ep = ptpInterface.getEndpoint(i);
                if ((ep.getDirection() == UsbConstants.USB_DIR_IN) &&
                    (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK)) {
                    endpointIn = ep;
                } else if ((ep.getDirection() == UsbConstants.USB_DIR_OUT) &&
                           (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_BULK)) {
                    endpointOut = ep;
                } else if ((ep.getDirection() == UsbConstants.USB_DIR_IN) &&
                           (ep.getType() == UsbConstants.USB_ENDPOINT_XFER_INT)) {
                    endpointInterrupt = ep;
                }
            }
            if (endpointIn == null || endpointOut == null) {
                call.reject("PTP interface missing required bulk endpoints");
                return;
            }

            connection = usbManager.openDevice(device);
            if (connection == null) {
                call.reject("Failed to open USB device connection");
                return;
            }

            boolean claimed = connection.claimInterface(ptpInterface, true);
            if (!claimed) {
                call.reject("Failed to claim PTP interface (in use by another app?)");
                connection.close();
                connection = null;
                return;
            }

            currentDevice = device;
            sessionTransactionId = 0;

            // Send PTP OpenSession
            boolean ok = ptpOpenSession();
            if (!ok) {
                call.reject("PTP OpenSession failed — DSLR may be in wrong USB mode");
                closeCameraInternal();
                return;
            }

            Log.i(TAG, "PTP session opened: " + describeDevice(device));
            JSObject ret = new JSObject();
            ret.put("ok", true);
            ret.put("device", describeDevice(device));
            ret.put("vendor_id", device.getVendorId());
            ret.put("product_id", device.getProductId());
            // Probe device info (best-effort)
            JSObject info = ptpGetDeviceInfoJS();
            if (info != null) ret.put("device_info", info);
            call.resolve(ret);
        } catch (Exception e) {
            Log.e(TAG, "openCamera failed", e);
            call.reject("openCamera failed: " + e.getMessage());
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
     * capturePhoto() — PTP InitiateCapture + GetObject → returns base64 JPEG.
     *
     * Flow:
     *   1. Send InitiateCapture (storage=0xFFFFFFFF, format=0x3801=JPEG)
     *   2. Read interrupt endpoint → ObjectAdded event with new ObjectHandle
     *   3. Send GetObject(handle) → receive JPEG bytes
     *   4. Return as base64
     */
    @PluginMethod
    public void capturePhoto(PluginCall call) {
        if (!sessionOpen || connection == null) {
            call.reject("PTP session not open — call openCamera first");
            return;
        }
        try {
            // InitiateCapture: storage=ANY(0xFFFFFFFF), format=JPEG(0x3801)
            PtpResponse r = sendOperationWithDataPhase(
                PTP_OC_InitiateCapture,
                new int[]{ 0xFFFFFFFF, 0x3801 },
                PHASE_NONE
            );
            if (r.code != PTP_RC_OK && r.code != PTP_RC_DeviceBusy) {
                call.reject("InitiateCapture failed: PTP code 0x" + Integer.toHexString(r.code));
                return;
            }

            // Wait for capture complete: read interrupt endpoint for ObjectAdded (0x4002) event
            int objectHandle = waitForObjectAdded(8000); // 8s timeout
            if (objectHandle == 0) {
                // Camera may have stored to card with no event — try to enumerate latest object
                objectHandle = getLatestObjectHandle();
            }
            if (objectHandle == 0) {
                call.reject("Capture succeeded but no object handle received. DSLR may be saving to card only.");
                return;
            }

            // GetObject — fetch JPEG bytes
            byte[] jpegBytes = getObject(objectHandle);
            if (jpegBytes == null || jpegBytes.length < 4) {
                call.reject("GetObject returned no data");
                return;
            }

            String base64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP);
            JSObject ret = new JSObject();
            ret.put("ok", true);
            ret.put("base64", base64);
            ret.put("mime_type", "image/jpeg");
            ret.put("size", jpegBytes.length);
            ret.put("object_handle", objectHandle);
            call.resolve(ret);
        } catch (Exception e) {
            Log.e(TAG, "capturePhoto failed", e);
            call.reject("capturePhoto failed: " + e.getMessage());
        }
    }

    /**
     * getLiveViewFrame() — fetch a single live-view JPEG frame from the DSLR.
     * Returns { base64, is_live_view_enabled }.
     *
     * Vendor-specific:
     *   - Canon EOS: 0x9120 GetLiveViewImage (after 0x9116 RemoteLiveView ON)
     *   - Nikon:     0x9201 GetLiveViewImage
     *
     * If live view not supported, returns ok:false — caller falls back to capture-only mode.
     */
    @PluginMethod
    public void getLiveViewFrame(PluginCall call) {
        if (!sessionOpen || connection == null) {
            call.reject("PTP session not open — call openCamera first");
            return;
        }
        try {
            int vendorId = (currentDevice != null) ? currentDevice.getVendorId() : 0;
            int liveViewOp = 0;
            if (vendorId == 1193) {       // Canon
                liveViewOp = PTP_OC_CANON_GetLiveViewImage;
                // First-time: enable live view (best effort, ignore errors if already on)
                if (!liveViewEnabled) {
                    PtpResponse r = sendOperationWithDataPhase(
                        PTP_OC_CANON_RemoteLiveView,
                        new int[]{ 1, 0 }, // ON, not-full-screen
                        PHASE_NONE
                    );
                    if (r.code == PTP_RC_OK) liveViewEnabled = true;
                }
            } else if (vendorId == 1200) { // Nikon
                liveViewOp = PTP_OC_NIKON_GetLiveViewImage;
            } else {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", false);
                ret.put("message", "Live view not implemented for vendor 0x" + Integer.toHexString(vendorId));
                call.resolve(ret);
                return;
            }

            PtpResponse r = sendOperationWithDataPhase(liveViewOp, new int[0], PHASE_RECEIVE);
            if (r.code != PTP_RC_OK || r.data == null || r.data.length < 8) {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", true);
                ret.put("enabled", false);
                ret.put("message", "Live view not enabled — turn on Live View on the DSLR");
                call.resolve(ret);
                return;
            }

            // Canon/Nikon live view payload: first few bytes are header (skip 8 bytes for Canon,
            // 128 bytes for Nikon). Find JPEG SOI marker (FFD8) and slice from there.
            int soiIdx = findJpegSOI(r.data);
            int endIdx = findJpegEOI(r.data);
            if (soiIdx < 0 || endIdx < 0 || endIdx <= soiIdx) {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", true);
                ret.put("message", "Live view data did not contain JPEG");
                call.resolve(ret);
                return;
            }
            byte[] jpg = new byte[endIdx - soiIdx + 1];
            System.arraycopy(r.data, soiIdx, jpg, 0, jpg.length);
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

    /** Build a PTP command container and send it over the OUT endpoint. */
    private int sendCommand(int operation, int[] params) {
        if (connection == null || endpointOut == null) return -1;
        int nParams = (params == null) ? 0 : Math.min(params.length, 5);
        int size = 4 + 2 + 2 + nParams * 4; // length + type + op + params
        ByteBuffer buf = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) size);          // container length
        buf.putShort((short) PTP_CONTAINER_TYPE_COMMAND);
        buf.putShort((short) operation);
        buf.putInt(++sessionTransactionId);  // transaction id
        for (int i = 0; i < nParams; i++) buf.putInt(params[i]);
        byte[] payload = buf.array();
        int written = connection.bulkTransfer(endpointOut, payload, payload.length, 3000);
        return written;
    }

    /** Read a PTP response container from the IN endpoint. */
    private PtpResponse readResponse(int timeoutMs) {
        PtpResponse r = new PtpResponse();
        if (connection == null || endpointIn == null) {
            r.code = -1; return r;
        }
        byte[] buf = new byte[Math.max(512, endpointIn.getMaxPacketSize())];
        int n = connection.bulkTransfer(endpointIn, buf, buf.length, timeoutMs);
        if (n < 12) { r.code = -2; return r; }
        ByteBuffer bb = ByteBuffer.wrap(buf, 0, n).order(ByteOrder.LITTLE_ENDIAN);
        int length = bb.getShort() & 0xFFFF;
        int type = bb.getShort() & 0xFFFF;
        r.code = bb.getShort() & 0xFFFF;
        bb.getInt(); // transaction id
        // Remaining = params
        int paramCount = (Math.min(length, n) - 12) / 4;
        r.params = new int[paramCount];
        for (int i = 0; i < paramCount; i++) r.params[i] = bb.getInt();
        return r;
    }

    /** Send a command + optionally receive/send data, then read response. */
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
                int length = bb.getShort() & 0xFFFF;
                int type = bb.getShort() & 0xFFFF;
                if (type == PTP_CONTAINER_TYPE_DATA) {
                    int dataLen = Math.min(full.length, length) - 12;
                    if (dataLen > 0) {
                        resp.data = new byte[dataLen];
                        System.arraycopy(full, 12, resp.data, 0, dataLen);
                    }
                }
            }
            resp = readResponse(3000);
            return resp;
        }

        // For commands without data phase, just read response
        resp = readResponse(3000);
        return resp;
    }

    private boolean ptpOpenSession() {
        for (int attempt = 0; attempt < 3; attempt++) {
            PtpResponse r = sendOperationWithDataPhase(PTP_OC_OpenSession, new int[]{ 1 }, PHASE_NONE);
            if (r.code == PTP_RC_OK) {
                sessionOpen = true;
                liveViewEnabled = false;
                return true;
            }
            if (r.code == PTP_RC_SessionNotOpen) {
                // try close then reopen
                sendOperationWithDataPhase(PTP_OC_CloseSession, new int[0], PHASE_NONE);
                sessionOpen = false;
            }
            try { Thread.sleep(300); } catch (InterruptedException ignored) {}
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
        return false;
    }

    private UsbInterface findPTPInterface(UsbDevice device) {
        int n = device.getInterfaceCount();
        for (int i = 0; i < n; i++) {
            UsbInterface iface = device.getInterface(i);
            if (iface.getInterfaceClass() == USB_CLASS_PTP) return iface;
        }
        return null;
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
