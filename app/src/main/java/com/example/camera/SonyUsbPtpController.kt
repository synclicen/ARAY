package com.example.camera

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.model.UsbCameraInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class SonyConnectionState {
    data object Disconnected : SonyConnectionState()
    data class RequestingPermission(val deviceName: String) : SonyConnectionState()
    data class Connecting(val deviceName: String, val step: String) : SonyConnectionState()
    data class Connected(
        val deviceName: String,
        val protocolVersion: Int,
        val fps: Int = 0,
        val resolutionLabel: String = "",
        val liveViewHint: String = "",
        val isWifi: Boolean = false,
        val iso: String = "",
        val shutterSpeed: String = "",
        val aperture: String = ""
    ) : SonyConnectionState()
    data class Error(val message: String, val tip: String? = null) : SonyConnectionState()
}

/**
 * Battle-tested pure-Kotlin Sony Alpha USB PTP/SDIO controller aligned with synclicen2/Aray2:
 * - Priority PTP interface discovery (class 6/1/1 -> class 6 -> Sony vendor 0xFF)
 * - MSC (0x08) / UVC (0x0E) diagnostics if camera USB mode is not 'PC Remote'
 * - Endpoint HALT clearing, stale buffer draining, and 3-attempt OpenSession recovery (with PTP DeviceReset 0x21/0x66)
 * - ISO 15740 pre-session explicitTxId = 0 for GetDeviceInfo & OpenSession
 * - Sony SDIO 3-phase handshake trying v200 (0x00C8 for A7/A7II/A7III) then v300 (0x012C for A7IV/A7C)
 * - Live View GetObjectInfo(0xFFFFC002) preflight + ZLP skipping + unknown-length (0xFFFFFFFF) containers
 * - Separate interrupt endpoint event drain loop detecting physical shutter events (0xC201 / 0x4002)
 * - Clean S1/S2 shutter release (always released in finally) + 20s full-res JPEG polling on 0xFFFFC001
 */
class SonyUsbPtpController(private val context: Context) {

    companion object {
        private const val TAG = "SonyUsbPtp"
        private const val ACTION_USB_PERMISSION = "com.example.SONY_PTP_USB_PERMISSION"

        const val SONY_VENDOR_ID = 0x054C
        private val KNOWN_CAMERA_VIDS = setOf(0x054C, 0x04A9, 0x04B0, 0x04CB, 0x04DA)

        private const val TYPE_COMMAND = 1
        private const val TYPE_DATA = 2
        private const val TYPE_EVENT = 4

        private const val EVENT_OBJECT_ADDED = 0x4002
        private const val EVENT_SONY_OBJECT_ADDED = 0xC201

        private const val RESP_OK = 0x2001
        private const val RESP_OPERATION_NOT_SUPPORTED = 0x2005
        private const val RESP_DEVICE_BUSY = 0x2019
        private const val RESP_SESSION_ALREADY_OPEN = 0x201E

        private const val OP_GET_DEVICE_INFO = 0x1001
        private const val OP_OPEN_SESSION = 0x1002
        private const val OP_CLOSE_SESSION = 0x1003
        private const val OP_GET_OBJECT_HANDLES = 0x1007
        private const val OP_GET_OBJECT_INFO = 0x1008
        private const val OP_GET_OBJECT = 0x1009
        private const val OP_INITIATE_CAPTURE = 0x100E

        private const val OP_SONY_SDIO_CONNECT = 0x9201
        private const val OP_SONY_GET_EXT_DEVICE_INFO = 0x9202
        private const val OP_SONY_CONTROL_DEVICE = 0x9207
        private const val OP_SONY_GET_ALL_EXT_DEVICE_INFO = 0x9209

        private const val PROP_SONY_SHUTTER_S1 = 0xD2C1
        private const val PROP_SONY_SHUTTER_S2 = 0xD2C2

        private const val HANDLE_SONY_CAPTURED = 0xFFFFC001.toInt()
        private const val HANDLE_SONY_LIVEVIEW = 0xFFFFC002.toInt()

        private const val MAX_CAPTURED_BITMAP_EDGE = 2560
        private const val PC_REMOTE_TIP =
            "Di Sony A7: Menu → Setup/Network → USB Connection → pilih 'PC Remote' & USB LUN = 'Single'. Gunakan kabel data USB OTG (bukan kabel cas), lalu cabut & colok ulang."
    }

    private data class PtpResult(val responseCode: Int, val data: ByteArray)

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioMutex = Mutex()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    @Volatile private var isCapturingPhoto: Boolean = false
    @Volatile private var objectAddedFlag: Boolean = false
    @Volatile private var lastCapturedFingerprint: String? = null
    @Volatile private var lastCaptureCompletedMs: Long = 0L

    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var epOut: UsbEndpoint? = null
    private var epIn: UsbEndpoint? = null
    private var epInt: UsbEndpoint? = null
    private var activeDevice: UsbDevice? = null
    private var transactionId: Int = 1
    private var isSonySdioActive: Boolean = false
    private var sdioVersion: Int = 0x00C8
    private var streamJob: Job? = null
    private var eventDrainJob: Job? = null
    private var receiverRegistered = false
    private var currentModelLabel: String = "Sony A7 (USB)"

    private val _connectionState = MutableStateFlow<SonyConnectionState>(SonyConnectionState.Disconnected)
    val connectionState: StateFlow<SonyConnectionState> = _connectionState.asStateFlow()

    private val _liveViewFrame = MutableStateFlow<Bitmap?>(null)
    val liveViewFrame: StateFlow<Bitmap?> = _liveViewFrame.asStateFlow()

    private val _connectedCamera = MutableStateFlow<UsbCameraInfo?>(null)
    val connectedCamera: StateFlow<UsbCameraInfo?> = _connectedCamera.asStateFlow()

    private val _diagnosticLogs = MutableStateFlow<List<String>>(emptyList())
    val diagnosticLogs: StateFlow<List<String>> = _diagnosticLogs.asStateFlow()

    private val _physicalShutterEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val physicalShutterEvents: SharedFlow<Unit> = _physicalShutterEvents.asSharedFlow()

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val device: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent?.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent?.getParcelableExtra(UsbManager.EXTRA_DEVICE)
            }
            when (intent?.action) {
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted && device != null) {
                        addLog("Izin USB diberikan untuk ${device.productName ?: device.deviceName}")
                        connectDeviceAsync(device)
                    } else {
                        val msg = "Izin USB ditolak untuk ${device?.productName ?: "Kamera"}."
                        addLog(msg)
                        _connectionState.value = SonyConnectionState.Error(
                            message = msg,
                            tip = "Tekan Connect lagi dan pilih OK pada dialog izin USB Android."
                        )
                    }
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    if (device != null && activeDevice?.deviceName == device.deviceName) {
                        addLog("Kabel USB kamera dilepas.")
                        scope.launch { disconnect() }
                    }
                }
            }
        }
    }

    init {
        registerReceiverIfNeeded()
    }

    private fun addLog(message: String) {
        Log.i(TAG, message)
        val entry = "[${timeFmt.format(Date())}] $message"
        _diagnosticLogs.value = (listOf(entry) + _diagnosticLogs.value).take(40)
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_USB_PERMISSION)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        // RECEIVER_EXPORTED is required on Android 14+ (targetSdk 34+) so OS UsbService broadcasts arrive reliably
        ContextCompat.registerReceiver(context, usbReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiverRegistered = true
    }

    fun scanPtpDevices(): List<UsbDevice> {
        val manager = usbManager ?: return emptyList()
        return manager.deviceList.values.filter { dev ->
            findPreferredPtpInterface(dev) != null || dev.vendorId in KNOWN_CAMERA_VIDS
        }.sortedByDescending { (if (it.vendorId == SONY_VENDOR_ID) 4 else 0) + (if (findPreferredPtpInterface(it) != null) 2 else 0) }
    }

    fun findBestCameraDevice(preferredDeviceName: String? = null): UsbDevice? {
        val devices = usbManager?.deviceList?.values ?: return null
        if (preferredDeviceName != null) {
            devices.firstOrNull { it.deviceName == preferredDeviceName }?.let { return it }
        }
        return devices.firstOrNull { it.vendorId == SONY_VENDOR_ID }
            ?: devices.firstOrNull { findPreferredPtpInterface(it) != null }
    }

    fun isConnected(): Boolean = _connectionState.value is SonyConnectionState.Connected && connection != null

    fun connectPreferredOrFirst(preferredDeviceId: String? = null) {
        registerReceiverIfNeeded()
        val manager = usbManager ?: run {
            _connectionState.value = SonyConnectionState.Error("USB Host API tidak tersedia di perangkat ini.")
            return
        }
        val target = findBestCameraDevice(preferredDeviceId)
        if (target == null) {
            addLog("Kamera Sony A7 belum terdeteksi di port USB OTG.")
            _connectionState.value = SonyConnectionState.Error(
                message = "Tidak ada kamera USB OTG terdeteksi.",
                tip = PC_REMOTE_TIP
            )
            return
        }
        if (activeDevice?.deviceName == target.deviceName && isConnected()) {
            return
        }
        if (manager.hasPermission(target)) {
            connectDeviceAsync(target)
        } else {
            requestPermission(target)
        }
    }

    private fun requestPermission(device: UsbDevice) {
        val manager = usbManager ?: return
        val label = device.productName ?: "Sony Camera"
        addLog("Meminta izin akses USB untuk $label...")
        _connectionState.value = SonyConnectionState.RequestingPermission(label)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val intent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
        val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, flags)
        manager.requestPermission(device, pendingIntent)
    }

    private fun connectDeviceAsync(device: UsbDevice) {
        scope.launch {
            val label = device.productName ?: if (device.vendorId == SONY_VENDOR_ID) "Sony Alpha (USB)" else "PTP Camera"
            _connectionState.value = SonyConnectionState.Connecting(label, "Membuka sesi PTP $label...")
            val result = openAndConnect(device)
            result.onFailure { err ->
                _connectionState.value = SonyConnectionState.Error(
                    message = err.message ?: "Gagal membuka koneksi USB PTP ke Sony A7.",
                    tip = PC_REMOTE_TIP
                )
            }
        }
    }

    private suspend fun openAndConnect(device: UsbDevice): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            disconnectInternal()
            val manager = usbManager ?: throw IllegalStateException("UsbManager null")

            // Log all exposed USB interfaces for crystal-clear diagnostics
            val classList = (0 until device.interfaceCount).joinToString(" | ") { idx ->
                val i = device.getInterface(idx)
                "IF$idx:0x${i.interfaceClass.toString(16)}/${i.interfaceSubclass}/${i.interfaceProtocol}(${i.endpointCount}ep)"
            }
            addLog("USB ${device.productName ?: "Kamera"} VID:0x${device.vendorId.toString(16)} PID:0x${device.productId.toString(16)} [$classList]")

            val intf = findPreferredPtpInterface(device)
            if (intf == null) {
                val hasMsc = (0 until device.interfaceCount).any {
                    device.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
                }
                val hasUvc = (0 until device.interfaceCount).any {
                    device.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_VIDEO
                }
                val reason = when {
                    hasMsc ->
                        "Kamera Sony terdeteksi dalam mode Mass Storage (MSC), bukan PC Remote. Buka Menu → Setup/Network → USB Connection → pilih 'PC Remote', lalu cabut & colok ulang kabel."
                    hasUvc ->
                        "Kamera Sony terdeteksi dalam mode USB Streaming (UVC Webcam), bukan PTP PC Remote. Ubah mode USB kamera ke 'PC Remote'."
                    else ->
                        "Antarmuka PTP Still Image (Class 0x06) tidak ditemukan ($classList). Pastikan USB Connection kamera diset ke 'PC Remote'."
                }
                throw IllegalStateException(reason)
            }

            var outEndpoint: UsbEndpoint? = null
            var inEndpoint: UsbEndpoint? = null
            var intEndpoint: UsbEndpoint? = null
            for (i in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(i)
                when {
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == UsbConstants.USB_DIR_OUT ->
                        outEndpoint = ep
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == UsbConstants.USB_DIR_IN ->
                        inEndpoint = ep
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_INT && ep.direction == UsbConstants.USB_DIR_IN ->
                        intEndpoint = ep
                }
            }
            if (outEndpoint == null || inEndpoint == null) {
                throw IllegalStateException("Endpoint bulk IN/OUT PTP tidak lengkap pada antarmuka kamera.")
            }

            val conn = manager.openDevice(device)
                ?: throw IllegalStateException("Gagal membuka koneksi USB. Pastikan izin akses diberikan & kabel OTG mendukung data.")

            // Force claim detaches Android's built-in MTP/media host driver if it grabbed the camera
            if (!conn.claimInterface(intf, true)) {
                conn.close()
                throw IllegalStateException("Tidak dapat mengklaim antarmuka PTP. Tutup aplikasi kamera/MTP lain lalu coba lagi.")
            }
            runCatching { conn.setInterface(intf) }

            connection = conn
            usbInterface = intf
            epOut = outEndpoint
            epIn = inEndpoint
            epInt = intEndpoint
            activeDevice = device
            transactionId = 1

            addLog(
                "Klaim IF${intf.id} (OUT:0x${outEndpoint.address.toString(16)}/${outEndpoint.maxPacketSize}B, " +
                    "IN:0x${inEndpoint.address.toString(16)}/${inEndpoint.maxPacketSize}B)"
            )

            // Give Sony A7 USB stack time to settle after permission dialog / interface claim
            clearEndpointHalt(conn, outEndpoint)
            clearEndpointHalt(conn, inEndpoint)
            intEndpoint?.let { clearEndpointHalt(conn, it) }
            delay(200)
            drainStaleBulkIn(conn, inEndpoint)

            // Step 1: Open PTP Session with progressive recovery (ISO 15740 uses txId = 0 pre-session)
            _connectionState.value = SonyConnectionState.Connecting(device.productName ?: "Sony A7", "Membuka sesi PTP (0x1002)...")
            val parsedModel = openSessionWithRecovery(conn, intf, outEndpoint, inEndpoint, device)
            currentModelLabel = parsedModel

            // Step 2: Sony Alpha SDIO PC Remote Handshake
            isSonySdioActive = false
            var hint = "Menyiapkan aliran Live View..."
            if (device.vendorId == SONY_VENDOR_ID) {
                _connectionState.value = SonyConnectionState.Connecting(parsedModel, "Handshake Sony SDIO PC Remote...")
                isSonySdioActive = initSonySdioHandshake()
                if (!isSonySdioActive) {
                    hint = "Mode PTP standar aktif. Pastikan USB Connection = 'PC Remote' & USB LUN = 'Single' di Sony A7."
                }
            } else {
                hint = "Kamera PTP non-Sony terhubung (Live View SDIO hanya untuk Sony Alpha)."
            }

            _connectedCamera.value = UsbCameraInfo(
                id = device.deviceName,
                label = parsedModel,
                vendorName = vendorNameFor(device.vendorId),
                vendorId = device.vendorId,
                productId = device.productId,
                isPtp = true
            )
            _connectionState.value = SonyConnectionState.Connected(
                deviceName = parsedModel,
                protocolVersion = sdioVersion,
                fps = 0,
                liveViewHint = hint
            )

            if (isSonySdioActive) {
                // Ensure shutter S2/S1 start cleanly released so physical button is never locked
                ioMutex.withLock {
                    runCatching { sendControlCommand(PROP_SONY_SHUTTER_S2, 0x01) }
                    runCatching { sendControlCommand(PROP_SONY_SHUTTER_S1, 0x01) }
                }
                startEventDrainLoop()
                startLiveviewPolling()
            } else {
                addLog(hint)
            }
            parsedModel
        }.onFailure { err ->
            disconnectInternal()
            addLog("Gagal USB PTP: ${err.message}")
        }
    }

    private suspend fun openSessionWithRecovery(
        conn: UsbDeviceConnection,
        intf: UsbInterface,
        outEp: UsbEndpoint,
        inEp: UsbEndpoint,
        device: UsbDevice
    ): String {
        var deviceModel: String? = null
        // Optional pre-session GetDeviceInfo (0x1001, txId=0) — helps wake Sony A7 USB controller
        runCatching {
            val preInfo = ioMutex.withLock {
                sendCommandAndReceive(OP_GET_DEVICE_INFO, intArrayOf(), timeoutMs = 2000, explicitTxId = 0)
            }
            if (preInfo.data.isNotEmpty()) {
                deviceModel = parseModelFromDeviceInfo(preInfo.data)
                addLog("GetDeviceInfo OK: ${deviceModel ?: "terbaca (${preInfo.data.size}B)"}")
            }
        }.onFailure {
            addLog("Info pra-sesi dilewati (${it.message}), lanjut OpenSession...")
            clearEndpointHalt(conn, outEp)
            clearEndpointHalt(conn, inEp)
            drainStaleBulkIn(conn, inEp)
        }

        // Up to 3 attempts to send OpenSession (0x1002)
        var lastError: Throwable? = null
        for (attempt in 1..3) {
            try {
                if (attempt == 2) {
                    addLog("Percobaan #2: Clear HALT endpoint & tunggu 300ms...")
                    clearEndpointHalt(conn, outEp)
                    clearEndpointHalt(conn, inEp)
                    drainStaleBulkIn(conn, inEp)
                    delay(300)
                } else if (attempt == 3) {
                    addLog("Percobaan #3: PTP DeviceReset (0x21/0x66) & ulangi...")
                    sendPtpDeviceReset(conn, intf)
                    delay(450)
                    clearEndpointHalt(conn, outEp)
                    clearEndpointHalt(conn, inEp)
                    drainStaleBulkIn(conn, inEp)
                }

                val openResp = ioMutex.withLock {
                    sendCommandAndReceive(OP_OPEN_SESSION, intArrayOf(1), timeoutMs = 3000, explicitTxId = 0)
                }
                addLog("PTP OpenSession (#$attempt): 0x${openResp.responseCode.toString(16).uppercase()}")
                when (openResp.responseCode) {
                    RESP_OK -> {
                        transactionId = 1
                        lastError = null
                        break
                    }
                    RESP_SESSION_ALREADY_OPEN -> {
                        addLog("Sesi sebelumnya masih terbuka (0x201E). Tutup & buka ulang...")
                        runCatching {
                            ioMutex.withLock {
                                sendCommandAndReceive(OP_CLOSE_SESSION, intArrayOf(), timeoutMs = 1500, explicitTxId = 1)
                            }
                            delay(150)
                            ioMutex.withLock {
                                sendCommandAndReceive(OP_OPEN_SESSION, intArrayOf(1), timeoutMs = 2500, explicitTxId = 0)
                            }
                        }
                        transactionId = 1
                        lastError = null
                        break
                    }
                    else -> {
                        lastError = IllegalStateException(
                            "Kamera menolak OpenSession (kode 0x${openResp.responseCode.toString(16).uppercase()})."
                        )
                    }
                }
            } catch (e: Exception) {
                lastError = e
                addLog("OpenSession #$attempt gagal: ${e.message}")
            }
        }
        if (lastError != null) {
            throw IllegalStateException(
                "Gagal mengirim perintah PTP 0x1002 setelah 3 percobaan (${lastError.message}). " +
                    "Pastikan mode USB Sony A7 = 'PC Remote' dan gunakan kabel data USB OTG."
            )
        }

        if (deviceModel.isNullOrBlank()) {
            deviceModel = runCatching {
                val infoResp = ioMutex.withLock {
                    sendCommandAndReceive(OP_GET_DEVICE_INFO, intArrayOf(), timeoutMs = 2500)
                }
                parseModelFromDeviceInfo(infoResp.data)
            }.getOrNull()
        }
        return deviceModel ?: device.productName ?: "Sony Alpha (USB)"
    }

    /**
     * Exact Sony Alpha SDIO PC Remote handshake sequence from Aray2:
     * 1) SDIO_Connect(1, 0, 0)
     * 2) SDIO_Connect(2, 0, 0)
     * 3) SDIO_GetExtDeviceInfo(0x00C8 for A7/A7II/A7III, then 0x012C for A7IV/A7C)
     * 4) SDIO_Connect(3, 0, 0)
     * 5) SDIO_GetAllExtDeviceInfo()
     */
    private suspend fun initSonySdioHandshake(): Boolean {
        return runCatching {
            val r1 = ioMutex.withLock {
                sendCommandAndReceive(OP_SONY_SDIO_CONNECT, intArrayOf(1, 0, 0), timeoutMs = 2500)
            }
            addLog("SDIO phase 1: 0x${r1.responseCode.toString(16).uppercase()}")
            delay(60)

            val r2 = ioMutex.withLock {
                sendCommandAndReceive(OP_SONY_SDIO_CONNECT, intArrayOf(2, 0, 0), timeoutMs = 2500)
            }
            addLog("SDIO phase 2: 0x${r2.responseCode.toString(16).uppercase()}")
            delay(60)

            var extOk = false
            for (ver in listOf(0x00C8, 0x012C)) {
                val ext = ioMutex.withLock {
                    runCatching {
                        sendCommandAndReceive(OP_SONY_GET_EXT_DEVICE_INFO, intArrayOf(ver), timeoutMs = 2500)
                    }.getOrNull()
                }
                if (ext != null && ext.responseCode == RESP_OK) {
                    sdioVersion = ver
                    extOk = true
                    addLog("SDIO GetExtDeviceInfo(0x${ver.toString(16)}): OK (${ext.data.size}B)")
                    break
                }
            }
            if (!extOk) {
                addLog("SDIO GetExtDeviceInfo tidak OK, lanjut phase 3...")
            }

            val r3 = ioMutex.withLock {
                sendCommandAndReceive(OP_SONY_SDIO_CONNECT, intArrayOf(3, 0, 0), timeoutMs = 2500)
            }
            addLog("SDIO phase 3: 0x${r3.responseCode.toString(16).uppercase()}")
            delay(150)

            // Enable property & live view reporting on older/newer Sony A7 bodies
            runCatching {
                val allExt = ioMutex.withLock {
                    sendCommandAndReceive(OP_SONY_GET_ALL_EXT_DEVICE_INFO, intArrayOf(), timeoutMs = 3000)
                }
                addLog("SDIO GetAllExtDeviceInfo: 0x${allExt.responseCode.toString(16).uppercase()} (${allExt.data.size}B)")
            }.onFailure {
                addLog("GetAllExtDeviceInfo opsional dilewati: ${it.message}")
            }

            val ok = (r1.responseCode == RESP_OK || r1.responseCode == RESP_SESSION_ALREADY_OPEN) &&
                (r2.responseCode == RESP_OK || r3.responseCode == RESP_OK)
            if (ok) {
                addLog("Sony PC Remote (SDIO v${sdioVersion / 100}) siap untuk Live View.")
            } else {
                addLog("SDIO ditolak (pastikan dial/menu Sony A7 di mode pemotretan & USB = PC Remote).")
            }
            ok
        }.onFailure {
            addLog("Handshake SDIO gagal: ${it.message}")
        }.getOrDefault(false)
    }

    fun restartLiveView() {
        if (connection == null) return
        if (!isSonySdioActive) {
            scope.launch {
                val ok = initSonySdioHandshake()
                isSonySdioActive = ok
                if (ok) {
                    updateConnectedHint("Meminta frame Live View...")
                    startEventDrainLoop()
                    startLiveviewPolling()
                } else {
                    updateConnectedHint("Handshake SDIO belum berhasil. Pastikan USB Connection = PC Remote & layar kamera aktif.")
                }
            }
        } else {
            updateConnectedHint("Menyambungkan ulang Live View...")
            startLiveviewPolling()
        }
    }

    private fun updateConnectedHint(hint: String) {
        val cur = _connectionState.value
        if (cur is SonyConnectionState.Connected) {
            _connectionState.value = cur.copy(liveViewHint = hint)
        }
    }

    private fun startEventDrainLoop() {
        eventDrainJob?.cancel()
        val intEp = epInt
        if (intEp == null) {
            addLog("Peringatan: Endpoint interrupt (epInt) tidak tersedia; event shutter fisik mungkin tidak diterima.")
            return
        }
        val conn = connection ?: return
        addLog("Memantau tombol shutter fisik pada epInt 0x${intEp.address.toString(16)}...")
        eventDrainJob = scope.launch {
            val buf = ByteArray(intEp.maxPacketSize.coerceAtLeast(64))
            var lastLoggedOtherEvent = -1
            while (currentCoroutineContext().isActive && connection === conn) {
                val read = runCatching { conn.bulkTransfer(intEp, buf, buf.size, 250) }.getOrDefault(-1)
                if (read >= 8) {
                    val hdr = ByteBuffer.wrap(buf, 0, minOf(read, 12)).order(ByteOrder.LITTLE_ENDIAN)
                    val len = hdr.int
                    val type = hdr.short.toInt() and 0xFFFF
                    val code = hdr.short.toInt() and 0xFFFF
                    if (type == TYPE_EVENT && len >= 8) {
                        if (code == EVENT_SONY_OBJECT_ADDED || code == EVENT_OBJECT_ADDED) {
                            objectAddedFlag = true
                            val sinceLastDone = SystemClock.elapsedRealtime() - lastCaptureCompletedMs
                            if (!isCapturingPhoto && sinceLastDone > 1200L) {
                                addLog("Shutter fisik terdeteksi (event 0x${code.toString(16).uppercase()}, ${read}B).")
                                _physicalShutterEvents.tryEmit(Unit)
                            }
                        } else if (code != lastLoggedOtherEvent) {
                            lastLoggedOtherEvent = code
                            addLog("Event PTP diterima: 0x${code.toString(16).uppercase()} (${read}B).")
                        }
                    }
                }
                delay(40)
            }
        }
    }

    private fun startLiveviewPolling() {
        streamJob?.cancel()
        streamJob = scope.launch {
            updateConnectedHint("Meminta frame Live View dari Sony A7...")
            var frameCount = 0
            var fpsWindowStart = SystemClock.elapsedRealtime()
            var consecutiveErrors = 0
            var lastLoggedCode = -1
            var useObjectInfoPreflight = true

            while (currentCoroutineContext().isActive && connection != null) {
                if (isCapturingPhoto) {
                    delay(80)
                    continue
                }
                val pollResult = ioMutex.withLock {
                    if (isCapturingPhoto || connection == null) return@withLock null
                    runCatching {
                        // Crucial for Sony A7: GetObjectInfo(0xFFFFC002) arms the live view buffer on many bodies!
                        if (useObjectInfoPreflight) {
                            val info = runCatching {
                                sendCommandAndReceive(OP_GET_OBJECT_INFO, intArrayOf(HANDLE_SONY_LIVEVIEW), timeoutMs = 1000)
                            }.getOrNull()
                            if (info == null || info.responseCode == RESP_OPERATION_NOT_SUPPORTED) {
                                useObjectInfoPreflight = false
                            }
                        }
                        sendCommandAndReceive(OP_GET_OBJECT, intArrayOf(HANDLE_SONY_LIVEVIEW), timeoutMs = 1800)
                    }
                }

                if (pollResult == null) {
                    delay(60)
                    continue
                }

                val resp = pollResult.getOrNull()
                if (resp != null && resp.responseCode == RESP_OK && resp.data.isNotEmpty()) {
                    val jpegBytes = extractEmbeddedJpeg(resp.data)
                    if (jpegBytes != null && jpegBytes.isNotEmpty()) {
                        val bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                        if (bmp != null) {
                            consecutiveErrors = 0
                            lastLoggedCode = -1
                            _liveViewFrame.value = bmp
                            frameCount++
                            val now = SystemClock.elapsedRealtime()
                            val cur = _connectionState.value
                            if (now - fpsWindowStart >= 1000L) {
                                val fps = (frameCount * 1000L / (now - fpsWindowStart)).toInt()
                                if (cur is SonyConnectionState.Connected) {
                                    _connectionState.value = cur.copy(
                                        fps = fps,
                                        resolutionLabel = "${bmp.width}×${bmp.height}",
                                        liveViewHint = ""
                                    )
                                }
                                frameCount = 0
                                fpsWindowStart = now
                            } else if (cur is SonyConnectionState.Connected && cur.liveViewHint.isNotEmpty()) {
                                _connectionState.value = cur.copy(
                                    resolutionLabel = "${bmp.width}×${bmp.height}",
                                    liveViewHint = ""
                                )
                            }
                        }
                    } else {
                        consecutiveErrors++
                        if (consecutiveErrors == 5 || consecutiveErrors % 25 == 0) {
                            val msg = "Frame diterima (${resp.data.size}B) namun marker JPEG tidak ditemukan."
                            updateConnectedHint(msg)
                            addLog(msg)
                        }
                        delay(50)
                    }
                } else if (resp != null && resp.responseCode == RESP_DEVICE_BUSY) {
                    delay(110)
                } else {
                    consecutiveErrors++
                    val code = resp?.responseCode ?: -1
                    if (code != lastLoggedCode && (consecutiveErrors == 3 || consecutiveErrors % 20 == 0)) {
                        lastLoggedCode = code
                        val errMsg = if (resp != null) {
                            "Live View respons 0x${code.toString(16).uppercase()}. Pastikan layar kamera aktif & mode Foto (bukan Playback)."
                        } else {
                            pollResult.exceptionOrNull()?.message ?: "Menunggu respons Live View..."
                        }
                        updateConnectedHint(errMsg)
                        addLog(errMsg)
                    }
                    if (consecutiveErrors >= 15) {
                        connection?.let { c -> epIn?.let { clearEndpointHalt(c, it) } }
                        delay(250)
                        consecutiveErrors = 0
                    } else {
                        delay(70)
                    }
                }
                delay(25)
            }
        }
    }

    suspend fun capturePhoto(): Bitmap? = withContext(Dispatchers.IO) {
        if (connection == null) return@withContext null
        isCapturingPhoto = true
        objectAddedFlag = false
        val previousFingerprint = lastCapturedFingerprint
        try {
            val bytes = if (isSonySdioActive) {
                addLog("Memicu shutter Sony A7 (USB SDIO)...")
                try {
                    ioMutex.withLock {
                        // Start cleanly released so physical shutter never stays locked
                        runCatching { sendControlCommand(PROP_SONY_SHUTTER_S2, 0x01) }
                        runCatching { sendControlCommand(PROP_SONY_SHUTTER_S1, 0x01) }
                        delay(60)
                        val s1Ok = runCatching { sendControlCommand(PROP_SONY_SHUTTER_S1, 0x02) }.isSuccess
                        addLog(if (s1Ok) "AF S1 ditekan..." else "S1 dilewati (MF?), lanjut S2...")
                        delay(350)
                        // Reset flag right before S2 so only the event triggered by THIS shot counts
                        objectAddedFlag = false
                        sendControlCommand(PROP_SONY_SHUTTER_S2, 0x02)
                        delay(220)
                    }
                } finally {
                    // Always release S2 & S1 even if AF or transfer throws
                    ioMutex.withLock {
                        runCatching { sendControlCommand(PROP_SONY_SHUTTER_S2, 0x01) }
                        delay(40)
                        runCatching { sendControlCommand(PROP_SONY_SHUTTER_S1, 0x01) }
                    }
                }
                runCatching {
                    pollSonyCapturedObject(
                        timeoutTotalMs = 20000L,
                        requireFreshObjectAdded = epInt != null,
                        previousFingerprint = previousFingerprint
                    )
                }
                    .onFailure { addLog("Polling 0xFFFFC001 gagal: ${it.message}") }
                    .getOrNull()
            } else {
                addLog("Memicu InitiateCapture PTP standar...")
                val capResp = ioMutex.withLock {
                    runCatching { sendCommandAndReceive(OP_INITIATE_CAPTURE, intArrayOf(0, 0), timeoutMs = 4000) }.getOrNull()
                }
                if (capResp?.responseCode != RESP_OK) return@withContext null
                delay(1200)
                val handles = ioMutex.withLock {
                    runCatching { sendCommandAndReceive(OP_GET_OBJECT_HANDLES, intArrayOf(-1, 0x3801, 0), timeoutMs = 5000) }.getOrNull()
                } ?: return@withContext null
                val lastHandle = parseLastObjectHandle(handles.data) ?: return@withContext null
                val obj = ioMutex.withLock {
                    runCatching { sendCommandAndReceive(OP_GET_OBJECT, intArrayOf(lastHandle), timeoutMs = 15000) }.getOrNull()
                }
                obj?.data?.takeIf { it.isNotEmpty() }
            }

            if (bytes != null) {
                decodeScaledBitmap(bytes, MAX_CAPTURED_BITMAP_EDGE)
            } else {
                addLog("Foto terbaru belum diterima dari Sony A7 — tidak menggunakan frame lama/Live View.")
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            addLog("Error capture: ${e.message}")
            null
        } finally {
            objectAddedFlag = false
            lastCaptureCompletedMs = SystemClock.elapsedRealtime()
            isCapturingPhoto = false
        }
    }

    suspend fun downloadPendingPhysicalPhoto(): Bitmap? = withContext(Dispatchers.IO) {
        if (connection == null || !isSonySdioActive) return@withContext null
        isCapturingPhoto = true
        objectAddedFlag = true
        val previousFingerprint = lastCapturedFingerprint
        try {
            addLog("Mengambil foto asli dari tombol shutter fisik Sony A7...")
            val bytes = runCatching {
                pollSonyCapturedObject(
                    timeoutTotalMs = 15000L,
                    skipZeroSizeCheck = true,
                    requireFreshObjectAdded = false,
                    previousFingerprint = previousFingerprint
                )
            }
                .onFailure { addLog("Gagal polling foto shutter fisik: ${it.message}") }
                .getOrNull()
            bytes?.let { decodeScaledBitmap(it, MAX_CAPTURED_BITMAP_EDGE) }
        } finally {
            objectAddedFlag = false
            lastCaptureCompletedMs = SystemClock.elapsedRealtime()
            isCapturingPhoto = false
        }
    }

    private suspend fun pollSonyCapturedObject(
        timeoutTotalMs: Long,
        skipZeroSizeCheck: Boolean = false,
        requireFreshObjectAdded: Boolean = false,
        previousFingerprint: String? = null
    ): ByteArray {
        val startMs = SystemClock.elapsedRealtime()
        // Wait for Sony's 0xC201 object-added event before reading 0xFFFFC001 so we never grab
        // the leftover photo still sitting in RAM from the previous shot or session.
        val objectAddedDeadlineMs = startMs + minOf(timeoutTotalMs, 6500L)
        var lastInfoSize = 0L
        var lastRespCode = -1
        var skippedStaleCount = 0

        while (SystemClock.elapsedRealtime() - startMs < timeoutTotalMs) {
            val now = SystemClock.elapsedRealtime()
            if (requireFreshObjectAdded && !objectAddedFlag && now < objectAddedDeadlineMs) {
                delay(120)
                continue
            }

            val result = ioMutex.withLock {
                val info = runCatching {
                    sendCommandAndReceive(OP_GET_OBJECT_INFO, intArrayOf(HANDLE_SONY_CAPTURED), timeoutMs = 1500)
                }.getOrNull()
                if (info != null && info.responseCode == RESP_OK && info.data.size >= 12) {
                    val compressedSize = ByteBuffer.wrap(info.data, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                    lastInfoSize = compressedSize
                    if (!skipZeroSizeCheck && compressedSize == 0L && !objectAddedFlag) {
                        return@withLock null
                    }
                }
                val resp = runCatching {
                    sendCommandAndReceive(OP_GET_OBJECT, intArrayOf(HANDLE_SONY_CAPTURED), timeoutMs = 15000)
                }.getOrNull()
                if (resp != null) {
                    lastRespCode = resp.responseCode
                    if (resp.responseCode == RESP_OK && resp.data.size > 4096) {
                        val startsWithJpeg = (resp.data[0].toInt() and 0xFF) == 0xFF &&
                            (resp.data[1].toInt() and 0xFF) == 0xD8
                        return@withLock if (startsWithJpeg) resp.data else (extractEmbeddedJpeg(resp.data) ?: resp.data)
                    }
                }
                null
            }

            if (result != null) {
                val fp = computeCaptureFingerprint(result)
                if (previousFingerprint != null && fp == previousFingerprint) {
                    skippedStaleCount++
                    if (skippedStaleCount == 1 || skippedStaleCount % 5 == 0) {
                        addLog("Buffer 0xFFFFC001 masih berisi foto sebelumnya — menunggu foto baru...")
                    }
                    delay(220)
                    continue
                }
                lastCapturedFingerprint = fp
                objectAddedFlag = false
                val mb = String.format(Locale.US, "%.2f", result.size / (1024f * 1024f))
                addLog("Foto asli baru diterima dari Sony A7 ($mb MB).")
                return result
            }
            delay(220)
        }
        throw IllegalStateException(
            "Timeout mengambil foto baru (info=${lastInfoSize}B, kode=0x${lastRespCode.toString(16).uppercase()}, stale=$skippedStaleCount). " +
                "Set Still Img. Save Dest. = 'PC+Camera' atau 'PC Only', format JPEG."
        )
    }

    private fun computeCaptureFingerprint(data: ByteArray): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        md.update(ByteBuffer.allocate(4).putInt(data.size).array())
        val chunk = 65536
        if (data.size <= chunk * 3) {
            md.update(data)
        } else {
            md.update(data, 0, chunk)
            val mid = (data.size - chunk) / 2
            md.update(data, mid, chunk)
            md.update(data, data.size - chunk, chunk)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun clearEndpointHalt(conn: UsbDeviceConnection, endpoint: UsbEndpoint) {
        runCatching { conn.controlTransfer(0x02, 0x01, 0x00, endpoint.address, null, 0, 500) }
    }

    private fun sendPtpDeviceReset(conn: UsbDeviceConnection, intf: UsbInterface) {
        runCatching { conn.controlTransfer(0x21, 0x66, 0x00, intf.id, null, 0, 1000) }
    }

    private fun drainStaleBulkIn(conn: UsbDeviceConnection, inEp: UsbEndpoint) {
        val junk = ByteArray(inEp.maxPacketSize.coerceAtLeast(512))
        repeat(4) {
            val n = runCatching { conn.bulkTransfer(inEp, junk, junk.size, 120) }.getOrDefault(-1)
            if (n <= 0) return
        }
    }

    private fun sendControlCommand(propCode: Int, value: Int) {
        val payload = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(value.toShort())
            .array()
        sendCommandWithData(OP_SONY_CONTROL_DEVICE, intArrayOf(propCode), payload)
    }

    private fun sendCommandWithData(opCode: Int, params: IntArray, dataPayload: ByteArray): PtpResult {
        val conn = connection ?: throw IllegalStateException("USB tidak terhubung")
        val out = epOut ?: throw IllegalStateException("Endpoint OUT null")
        val inEp = epIn ?: throw IllegalStateException("Endpoint IN null")
        val txId = transactionId++

        val cmdLen = 12 + params.size * 4
        val cmdBuf = ByteBuffer.allocate(cmdLen).order(ByteOrder.LITTLE_ENDIAN)
        cmdBuf.putInt(cmdLen)
        cmdBuf.putShort(TYPE_COMMAND.toShort())
        cmdBuf.putShort(opCode.toShort())
        cmdBuf.putInt(txId)
        params.forEach { cmdBuf.putInt(it) }
        val sentCmd = conn.bulkTransfer(out, cmdBuf.array(), cmdLen, 2500)
        if (sentCmd != cmdLen) {
            throw IllegalStateException("Gagal mengirim perintah 0x${opCode.toString(16).uppercase()} ($sentCmd/$cmdLen)")
        }

        val dataLen = 12 + dataPayload.size
        val dataBuf = ByteBuffer.allocate(dataLen).order(ByteOrder.LITTLE_ENDIAN)
        dataBuf.putInt(dataLen)
        dataBuf.putShort(TYPE_DATA.toShort())
        dataBuf.putShort(opCode.toShort())
        dataBuf.putInt(txId)
        dataBuf.put(dataPayload)
        val sentData = conn.bulkTransfer(out, dataBuf.array(), dataLen, 2500)
        if (sentData != dataLen) {
            throw IllegalStateException("Gagal mengirim payload 0x${opCode.toString(16).uppercase()} ($sentData/$dataLen)")
        }
        return readResponseContainer(conn, inEp, 2500).first
    }

    private fun sendCommandAndReceive(
        opCode: Int,
        params: IntArray,
        timeoutMs: Int = 2500,
        explicitTxId: Int? = null
    ): PtpResult {
        val conn = connection ?: throw IllegalStateException("USB tidak terhubung")
        val out = epOut ?: throw IllegalStateException("Endpoint OUT null")
        val inEp = epIn ?: throw IllegalStateException("Endpoint IN null")
        val txId = explicitTxId ?: transactionId++

        val cmdLen = 12 + params.size * 4
        val cmdBuf = ByteBuffer.allocate(cmdLen).order(ByteOrder.LITTLE_ENDIAN)
        cmdBuf.putInt(cmdLen)
        cmdBuf.putShort(TYPE_COMMAND.toShort())
        cmdBuf.putShort(opCode.toShort())
        cmdBuf.putInt(txId)
        params.forEach { cmdBuf.putInt(it) }

        val sent = conn.bulkTransfer(out, cmdBuf.array(), cmdLen, timeoutMs)
        if (sent != cmdLen) {
            throw IllegalStateException("Gagal mengirim PTP 0x${opCode.toString(16).uppercase()} (sent=$sent/$cmdLen)")
        }

        val dataOut = ByteArrayOutputStream()
        var containerCount = 0
        while (containerCount < 8) {
            containerCount++
            val (container, isData) = readResponseContainer(conn, inEp, timeoutMs)
            if (isData) {
                dataOut.write(container.data)
            } else {
                return PtpResult(container.responseCode, dataOut.toByteArray())
            }
        }
        throw IllegalStateException("Melebihi batas kontainer PTP untuk 0x${opCode.toString(16).uppercase()}")
    }

    private fun readResponseContainer(
        conn: UsbDeviceConnection,
        inEp: UsbEndpoint,
        timeoutMs: Int
    ): Pair<PtpResult, Boolean> {
        val packetSize = inEp.maxPacketSize.coerceAtLeast(512)
        val firstBuf = ByteArray(maxOf(packetSize, 16 * 1024))

        // Skip up to 5 Zero-Length Packets (ZLP) emitted by Sony USB controllers between containers
        var read = 0
        var zlpTries = 0
        while (zlpTries < 5) {
            read = conn.bulkTransfer(inEp, firstBuf, firstBuf.size, timeoutMs)
            if (read != 0) break
            zlpTries++
        }
        if (read < 12) {
            throw IllegalStateException("Respons PTP tidak lengkap ($read byte).")
        }

        val header = ByteBuffer.wrap(firstBuf, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
        val totalLenUnsigned = header.int.toLong() and 0xFFFFFFFFL
        val type = header.short.toInt() and 0xFFFF
        val code = header.short.toInt() and 0xFFFF
        header.int // txId

        val isUnknownLength = totalLenUnsigned == 0xFFFFFFFFL
        val out = ByteArrayOutputStream(
            if (!isUnknownLength && totalLenUnsigned in 12L..(16L * 1024L * 1024L))
                (totalLenUnsigned - 12L).toInt()
            else 16 * 1024
        )
        val alreadyRead = (read - 12).coerceAtLeast(0)
        if (alreadyRead > 0) {
            val copyLen = if (isUnknownLength) alreadyRead
            else minOf(alreadyRead.toLong(), (totalLenUnsigned - 12L).coerceAtLeast(0L)).toInt()
            if (copyLen > 0) out.write(firstBuf, 12, copyLen)
        }

        val extraBuf = ByteArray(32 * 1024)
        if (isUnknownLength) {
            var lastRead = read
            while (lastRead == firstBuf.size || lastRead % packetSize == 0) {
                val n = conn.bulkTransfer(inEp, extraBuf, extraBuf.size, timeoutMs)
                if (n <= 0) break
                out.write(extraBuf, 0, n)
                lastRead = n
                if (out.size() > 24 * 1024 * 1024) break
            }
        } else {
            var remaining = totalLenUnsigned - read.toLong()
            while (remaining > 0L) {
                val toRead = minOf(extraBuf.size.toLong(), remaining).toInt()
                val n = conn.bulkTransfer(inEp, extraBuf, toRead, timeoutMs)
                if (n < 0) break
                if (n == 0) continue
                out.write(extraBuf, 0, n)
                remaining -= n.toLong()
            }
        }
        return PtpResult(code, out.toByteArray()) to (type == TYPE_DATA)
    }

    private fun extractEmbeddedJpeg(data: ByteArray): ByteArray? {
        if (data.size < 16) return null
        if (data.size >= 8) {
            val hdr = ByteBuffer.wrap(data, 0, 8).order(ByteOrder.LITTLE_ENDIAN)
            val offset = hdr.int
            val size = hdr.int
            if (offset in 8 until data.size - 2 &&
                size in 16..(data.size - offset) &&
                (data[offset].toInt() and 0xFF) == 0xFF &&
                (data[offset + 1].toInt() and 0xFF) == 0xD8
            ) {
                return data.copyOfRange(offset, offset + size)
            }
        }
        var start = -1
        for (i in 0 until data.size - 1) {
            if ((data[i].toInt() and 0xFF) == 0xFF && (data[i + 1].toInt() and 0xFF) == 0xD8) {
                start = i
                break
            }
        }
        if (start < 0) return null
        var end = data.size
        for (i in data.size - 2 downTo start + 2) {
            if ((data[i].toInt() and 0xFF) == 0xFF && (data[i + 1].toInt() and 0xFF) == 0xD9) {
                end = i + 2
                break
            }
        }
        return data.copyOfRange(start, end)
    }

    private fun findPreferredPtpInterface(device: UsbDevice): UsbInterface? {
        val interfaces = (0 until device.interfaceCount).map { device.getInterface(it) }
        interfaces.firstOrNull {
            it.interfaceClass == UsbConstants.USB_CLASS_STILL_IMAGE &&
                it.interfaceSubclass == 1 &&
                it.interfaceProtocol == 1 &&
                hasBulkPair(it)
        }?.let { return it }
        interfaces.firstOrNull {
            it.interfaceClass == UsbConstants.USB_CLASS_STILL_IMAGE && hasBulkPair(it)
        }?.let { return it }
        interfaces.firstOrNull {
            it.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC &&
                device.vendorId == SONY_VENDOR_ID &&
                hasBulkPair(it)
        }?.let { return it }
        return null
    }

    private fun hasBulkPair(intf: UsbInterface): Boolean {
        var hasIn = false
        var hasOut = false
        for (i in 0 until intf.endpointCount) {
            val ep = intf.getEndpoint(i)
            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                if (ep.direction == UsbConstants.USB_DIR_IN) hasIn = true
                if (ep.direction == UsbConstants.USB_DIR_OUT) hasOut = true
            }
        }
        return hasIn && hasOut
    }

    private fun parseModelFromDeviceInfo(data: ByteArray): String? {
        if (data.size < 20) return null
        return runCatching {
            val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
            buf.position(8)
            skipPtpString(buf)
            buf.short
            skipPtpUInt16Array(buf)
            skipPtpUInt16Array(buf)
            skipPtpUInt16Array(buf)
            skipPtpUInt16Array(buf)
            skipPtpUInt16Array(buf)
            skipPtpString(buf)
            readPtpString(buf).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun parseLastObjectHandle(data: ByteArray): Int? {
        if (data.size < 8) return null
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val count = buf.int
        if (count <= 0 || data.size < 4 + count * 4) return null
        buf.position(4 + (count - 1) * 4)
        return buf.int
    }

    private fun skipPtpUInt16Array(buf: ByteBuffer) {
        val count = buf.int
        buf.position(buf.position() + count * 2)
    }

    private fun skipPtpString(buf: ByteBuffer) {
        val numChars = buf.get().toInt() and 0xFF
        buf.position(buf.position() + numChars * 2)
    }

    private fun readPtpString(buf: ByteBuffer): String {
        val numChars = buf.get().toInt() and 0xFF
        if (numChars <= 1) return ""
        val sb = StringBuilder()
        repeat(numChars) {
            val ch = buf.short.toInt().toChar()
            if (ch != '\u0000') sb.append(ch)
        }
        return sb.toString().trim()
    }

    private fun decodeScaledBitmap(bytes: ByteArray, maxEdge: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null
        var sample = 1
        while (maxOf(w, h) / sample > maxEdge * 2) sample *= 2
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = sample
        }) ?: return null
        val largest = maxOf(decoded.width, decoded.height)
        if (largest > maxEdge) {
            val scale = maxEdge.toFloat() / largest.toFloat()
            val nw = (decoded.width * scale).toInt().coerceAtLeast(1)
            val nh = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, nw, nh, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else decoded
    }.getOrNull()

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        disconnectInternal()
        addLog("Koneksi USB PTP diputus.")
    }

    private fun disconnectInternal() {
        streamJob?.cancel()
        eventDrainJob?.cancel()
        streamJob = null
        eventDrainJob = null
        isSonySdioActive = false
        objectAddedFlag = false
        lastCapturedFingerprint = null
        lastCaptureCompletedMs = 0L
        runCatching {
            if (connection != null) {
                runCatching { sendCommandAndReceive(OP_CLOSE_SESSION, intArrayOf(), timeoutMs = 400) }
                usbInterface?.let { connection?.releaseInterface(it) }
                connection?.close()
            }
        }
        connection = null
        usbInterface = null
        epOut = null
        epIn = null
        epInt = null
        activeDevice = null
        _connectedCamera.value = null
        _liveViewFrame.value = null
        if (_connectionState.value !is SonyConnectionState.Error) {
            _connectionState.value = SonyConnectionState.Disconnected
        }
    }

    fun release() {
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(usbReceiver) }
            receiverRegistered = false
        }
        disconnectInternal()
    }

    private fun vendorNameFor(vid: Int): String = when (vid) {
        0x054C -> "Sony"
        0x04A9 -> "Canon"
        0x04B0 -> "Nikon"
        0x04CB -> "Fujifilm"
        0x04DA -> "Panasonic"
        else -> "USB"
    }
}
