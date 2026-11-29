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

    // v4.8.5: Plugin version — surfaced in error messages so we can verify which
    // version the user has installed when they report issues.
    private static final String PLUGIN_VERSION = "v1.0.136/ptp-v4.8.5";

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
    // v4.8.1: Sony Alpha (ILCE/A7/A9/A1) PC Remote vendor extensions
    // Reference: libgphoto2 camlibs/ptp2/sony.c — Sony uses MTP-layered control.
    // Camera must be set to "PC Remote" USB mode (NOT Mass Storage / MTP).
    private static final int PTP_OC_SONY_GetLiveViewImage      = 0x9201;
    private static final int PTP_OC_SONY_SetControlDeviceA     = 0x9202; // enable PC Remote subsystem
    private static final int PTP_OC_SONY_GetControlDeviceDesc  = 0xC686;
    // Sony SetControlDeviceA values (param 1 = device id, param 2 = mode)
    private static final int SONY_DEV_PC_REMOTE      = 0x0200;
    private static final int SONY_DEV_LIVE_VIEW      = 0x0201;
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
    private int sessionTransactionId = 0;
    private boolean sessionOpen = false;
    private boolean permissionGranted = false;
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
     */
    @PluginMethod
    public void getPluginInfo(PluginCall call) {
        JSObject ret = new JSObject();
        ret.put("version", PLUGIN_VERSION);
        ret.put("session_open", sessionOpen);
        ret.put("last_response_code", lastPtpResponseCode);
        ret.put("last_response_name", lastPtpResponseName);
        ret.put("current_device", currentDevice != null ? describeDevice(currentDevice) : null);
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

            // v4.8.4: SET_INTERFACE control transfer — explicitly set alt setting 0.
            // Some cameras (Sony A7 IV in PC Remote mode) need this before bulk transfers
            // work, even after claimInterface. Standard USB control request:
            //   bmRequestType = 0x01 (host→device, recipient=interface, type=standard)
            //   bRequest = 0x0B (SET_INTERFACE)
            //   wValue = 0 (alt setting 0)
            //   wIndex = interface number
            try {
                int setIfaceResult = connection.controlTransfer(
                    0x01,  // USB_DIR_OUT | USB_TYPE_STANDARD | USB_RECIP_INTERFACE
                    0x0B,  // SET_INTERFACE
                    0,     // alt setting 0
                    ptpInterface.getId(),
                    null, 0, 1000
                );
                Log.i(TAG, "SET_INTERFACE control transfer result: " + setIfaceResult);
            } catch (Exception e) {
                Log.w(TAG, "SET_INTERFACE failed (non-fatal): " + e.getMessage());
            }

            // v4.8.4: Give Sony (and other cameras) more time to settle after claimInterface.
            // v1.0.134 used 500ms — still not enough for Sony A7 IV PC Remote init.
            // Increased to 1000ms.
            try { Thread.sleep(1000); } catch (InterruptedException ignored) {}

            currentDevice = device;
            // v4.8.3: Reset transaction id before OpenSession (must be 0 per PTP spec)
            sessionTransactionId = 0;

            // Send PTP OpenSession
            boolean ok = ptpOpenSession();
            if (!ok) {
                // v4.8.4: Surface actual PTP response code in reject message — critical for debugging.
                // Without this, user sees generic 'OpenSession failed' and we can't diagnose.
                String hint = "";
                if (device.getVendorId() == VENDOR_SONY) {
                    hint = "\n\nSony tip:\n" +
                           "• Set USB Connection = 'PC Remote' (Setup → USB Connection → PC Remote)\n" +
                           "• Bukan MTP / Mass Storage — itu tidak akan jalan!\n" +
                           "• Matikan Wi-Fi/NFC di kamera supaya USB PC Remote aktif\n" +
                           "• Set 'PC Remote Function Setting → Still Img. Save Dest: PC Only'\n" +
                           "   agar foto terkirim ke HP, bukan hanya ke SD card";
                }
                call.reject(
                    "PTP OpenSession failed. [plugin " + PLUGIN_VERSION + "]\n\n" +
                    "Last PTP response: " + lastPtpResponseName +
                    " (0x" + Integer.toHexString(lastPtpResponseCode) + ")\n\n" +
                    "Device: " + describeDevice(device) + "\n" +
                    "TransactionID used: 0 (PTP spec requires 0 for OpenSession)\n" +
                    "Attempts: 5 retries with 1500ms delay." +
                    hint +
                    "\n\nIf error is DeviceBusy: pastikan kamera menyala, tidak sibuk (image review,\n" +
                    "AF hunting), dan tidak ada app lain (Imaging Edge, Camera Connect) yang\n" +
                    "pegang USB. Cabut & colok kabel, lalu retry."
                );
                closeCameraInternal();
                return;
            }

            // v4.8.1: Sony-specific setup — enable PC Remote subsystem before capture/live view.
            // Without SetControlDeviceA(PC_REMOTE), Sony refuses capturePhoto and GetLiveViewImage.
            if (device.getVendorId() == VENDOR_SONY) {
                enableSonyPcRemote();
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
            int[] liveViewParams = new int[0];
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
            } else if (vendorId == VENDOR_SONY) { // Sony Alpha (PC Remote mode)
                // v4.8.1: Sony GetLiveViewImage (0x9201) — requires PC Remote subsystem
                // enabled via SetControlDeviceA (done in openCamera).
                liveViewOp = PTP_OC_SONY_GetLiveViewImage;
                // First-time: also nudge SONY live view device A to enabled
                if (!liveViewEnabled) {
                    PtpResponse enableLv = sendOperationWithDataPhase(
                        PTP_OC_SONY_SetControlDeviceA,
                        new int[]{ SONY_DEV_LIVE_VIEW, 0x0100 },
                        PHASE_NONE
                    );
                    if (enableLv.code == PTP_RC_OK) liveViewEnabled = true;
                    else Log.w(TAG, "Sony SetControlDeviceA(LIVE_VIEW) returned 0x" + Integer.toHexString(enableLv.code));
                }
            } else {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", false);
                ret.put("message", "Live view not implemented for vendor 0x" + Integer.toHexString(vendorId));
                call.resolve(ret);
                return;
            }

            PtpResponse r = sendOperationWithDataPhase(liveViewOp, liveViewParams, PHASE_RECEIVE);
            if (r.code != PTP_RC_OK || r.data == null || r.data.length < 8) {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", true);
                ret.put("enabled", false);
                ret.put("message", "Live view not enabled — turn on Live View on the DSLR"
                    + (vendorId == VENDOR_SONY ? " (Sony: enable 'Live View Display' in camera menu)" : ""));
                call.resolve(ret);
                return;
            }

            // Canon/Nikon/Sony live view payload: header bytes followed by JPEG (FFD8...FFD9).
            // Header size varies: Canon=8 bytes, Nikon=128 bytes, Sony=8-16 bytes.
            // Find JPEG SOI marker (FFD8) and slice to EOI marker (FFD9).
            int soiIdx = findJpegSOI(r.data);
            int endIdx = findJpegEOI(r.data);
            if (soiIdx < 0 || endIdx < 0 || endIdx <= soiIdx) {
                JSObject ret = new JSObject();
                ret.put("ok", false);
                ret.put("supported", true);
                ret.put("message", "Live view data did not contain JPEG (got " + r.data.length + " bytes)");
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

    /**
     * v4.8.1: Sony-specific — enable PC Remote subsystem via SetControlDeviceA.
     * Required before any capture/live view operation on Sony Alpha cameras
     * (ILCE-7M4 / A7 IV, ILCE-7RM5, ILCE-1, etc.).
     *
     * Sends two vendor operations:
     *   1. SetControlDeviceA(0x0200, 0x0100) — enable PC Remote mode
     *   2. SetControlDeviceA(0x0201, 0x0100) — enable Live View (best-effort)
     *
     * Reference: libgphoto2 camlibs/ptp2/sony.c — sony_setup_pc_mode().
     */
    private void enableSonyPcRemote() {
        try {
            PtpResponse r1 = sendOperationWithDataPhase(
                PTP_OC_SONY_SetControlDeviceA,
                new int[]{ SONY_DEV_PC_REMOTE, 0x0100 },
                PHASE_NONE
            );
            Log.i(TAG, "Sony SetControlDeviceA(PC_REMOTE): 0x" + Integer.toHexString(r1.code));
            // Best-effort live view enable — ignore error if not supported
            PtpResponse r2 = sendOperationWithDataPhase(
                PTP_OC_SONY_SetControlDeviceA,
                new int[]{ SONY_DEV_LIVE_VIEW, 0x0100 },
                PHASE_NONE
            );
            Log.i(TAG, "Sony SetControlDeviceA(LIVE_VIEW): 0x" + Integer.toHexString(r2.code));
        } catch (Exception e) {
            Log.w(TAG, "Sony enablePcRemote failed (non-fatal): " + e.getMessage());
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
        // v4.8.3: Reset transaction id to 0 — PTP spec requires OpenSession to use TID=0.
        // v4.8.4: CRITICAL — reset TID INSIDE the loop, not just at the start.
        //         Sony strictly requires TID=0 for OpenSession. Previous code only reset
        //         TID once at start, so retry attempts 2-5 used TID=1,2,3,4 → all failed.
        //         Now EVERY attempt uses TID=0.
        lastPtpResponseCode = 0;
        lastPtpResponseName = "";
        for (int attempt = 0; attempt < 5; attempt++) {
            // v4.8.4: Reset TID to 0 BEFORE each attempt — every OpenSession must use TID=0.
            sessionTransactionId = 0;
            PtpResponse r = sendOperationWithDataPhase(PTP_OC_OpenSession, new int[]{ 1 }, PHASE_NONE);
            lastPtpResponseCode = r.code;
            lastPtpResponseName = ptpResponseCodeName(r.code);
            if (r.code == PTP_RC_OK) {
                sessionOpen = true;
                liveViewEnabled = false;
                Log.i(TAG, "PTP OpenSession succeeded on attempt " + (attempt + 1));
                return true;
            }
            Log.w(TAG, "PTP OpenSession attempt " + (attempt + 1) + " failed: "
                + lastPtpResponseName + " (0x" + Integer.toHexString(r.code) + ")");
            if (r.code == 0x201E) {  // SessionAlreadyOpen
                // Send CloseSession then retry — session might be left over from previous app
                sendOperationWithDataPhase(PTP_OC_CloseSession, new int[0], PHASE_NONE);
                sessionOpen = false;
                // TID will be reset to 0 at top of next loop iteration
            } else if (r.code == 0x2019) {  // DeviceBusy
                // Sony needs longer wait when PC Remote subsystem is initializing
                try { Thread.sleep(2000); } catch (InterruptedException ignored) {}
                continue;
            }
            // v4.8.4: retry delay 1500ms (was 1000ms — Sony needs more time)
            try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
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
        // v4.8.3: Prefer interface with all 3 endpoint types (bulk IN + bulk OUT + interrupt IN).
        // Sony A7 IV in PC Remote mode exposes multiple class-6 interfaces — the FIRST one
        // might be a stub, the actual PC Remote control interface has all 3 endpoints.
        UsbInterface fallback = null;
        int n = device.getInterfaceCount();
        for (int i = 0; i < n; i++) {
            UsbInterface iface = device.getInterface(i);
            if (iface.getInterfaceClass() != USB_CLASS_PTP) continue;
            // Count endpoint types on this interface
            int bulkIn = 0, bulkOut = 0, intIn = 0;
            int epCount = iface.getEndpointCount();
            for (int j = 0; j < epCount; j++) {
                UsbEndpoint ep = iface.getEndpoint(j);
                int type = ep.getType();
                int dir = ep.getDirection();
                if (type == UsbConstants.USB_ENDPOINT_XFER_BULK && dir == UsbConstants.USB_DIR_IN) bulkIn++;
                else if (type == UsbConstants.USB_ENDPOINT_XFER_BULK && dir == UsbConstants.USB_DIR_OUT) bulkOut++;
                else if (type == UsbConstants.USB_ENDPOINT_XFER_INT && dir == UsbConstants.USB_DIR_IN) intIn++;
            }
            // Preferred: has all 3 endpoint types (full PTP control interface)
            if (bulkIn >= 1 && bulkOut >= 1 && intIn >= 1) {
                Log.i(TAG, "PTP interface #" + i + " selected (full: bulkIn=" + bulkIn
                    + " bulkOut=" + bulkOut + " intIn=" + intIn + ")");
                return iface;
            }
            // Track first PTP interface as fallback (must have at least bulk IN + bulk OUT)
            if (fallback == null && bulkIn >= 1 && bulkOut >= 1) {
                fallback = iface;
                Log.i(TAG, "PTP interface #" + i + " as fallback (bulkIn=" + bulkIn
                    + " bulkOut=" + bulkOut + " intIn=" + intIn + ")");
            }
        }
        if (fallback != null) return fallback;
        // Last resort: return first PTP interface (even if endpoints incomplete)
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
