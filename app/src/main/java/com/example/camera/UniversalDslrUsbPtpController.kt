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

enum class PtpCameraBrand(val key: String, val displayName: String) {
    CANON("canon", "Canon EOS"),
    NIKON("nikon", "Nikon"),
    GENERIC("generic", "PTP DSLR");

    companion object {
        fun fromVendorId(vendorId: Int): PtpCameraBrand = when (vendorId) {
            UniversalDslrUsbPtpController.CANON_VENDOR_ID -> CANON
            UniversalDslrUsbPtpController.NIKON_VENDOR_ID -> NIKON
            else -> GENERIC
        }
    }
}

/**
 * Multi-brand USB PTP controller supporting:
 * - Canon EOS (0x04A9): SetRemoteMode (0x9114), SetEventMode (0x9115), EVFOutputDevice (0xD1B0),
 *   GetViewFinderData (0x9153), RemoteReleaseOn/Off (0x9128/0x9129) + legacy 0x910F fallback,
 *   GetEvent (0x9116) for RequestObjectTransfer (0xC186) / ObjectAddedEx (0xC181).
 * - Nikon DSLR / Z-series (0x04B0): StartLiveView (0x9201), EndLiveView (0x9202),
 *   GetLiveViewImage (0x9203), DeviceReady (0x90C8), GetEvent (0x90C7),
 *   InitiateCaptureRecInSdram (0x90C0) / RecInMedia (0x9207) / standard InitiateCapture (0x100E).
 * - Generic ISO 15740 PTP cameras (Fujifilm, Panasonic, Olympus, Pentax, etc.):
 *   OpenSession + InitiateCapture (0x100E) + GetObjectHandles diff + GetObject (0x1009).
 *
 * Emits the same [SonyConnectionState], [liveViewFrame], [diagnosticLogs], and
 * [physicalShutterEvents] contracts so Booth, Palm Trigger, Queue Numbers, and Diagnostics
 * work identically across Sony, Canon, Nikon, and other DSLR brands.
 */
class UniversalDslrUsbPtpController(private val context: Context) {

    companion object {
        private const val TAG = "UniversalDslrPtp"
        private const val ACTION_USB_PERMISSION = "com.example.UNIVERSAL_PTP_USB_PERMISSION"

        const val SONY_VENDOR_ID = 0x054C
        const val CANON_VENDOR_ID = 0x04A9
        const val NIKON_VENDOR_ID = 0x04B0
        const val FUJI_VENDOR_ID = 0x04CB
        const val PANASONIC_VENDOR_ID = 0x04DA
        const val OLYMPUS_VENDOR_ID = 0x07B4
        const val PENTAX_VENDOR_ID = 0x0A17

        private val NON_SONY_CAMERA_VIDS = setOf(
            CANON_VENDOR_ID,
            NIKON_VENDOR_ID,
            FUJI_VENDOR_ID,
            PANASONIC_VENDOR_ID,
            OLYMPUS_VENDOR_ID,
            PENTAX_VENDOR_ID
        )

        private const val TYPE_COMMAND = 1
        private const val TYPE_DATA = 2
        private const val TYPE_EVENT = 4

        // Standard ISO 15740 PTP response codes
        private const val RESP_OK = 0x2001
        private const val RESP_DEVICE_BUSY = 0x2019
        private const val RESP_SESSION_ALREADY_OPEN = 0x201E
        private const val RESP_CANON_NOT_READY = 0xA102

        // Standard ISO 15740 PTP opcodes
        private const val OP_GET_DEVICE_INFO = 0x1001
        private const val OP_OPEN_SESSION = 0x1002
        private const val OP_CLOSE_SESSION = 0x1003
        private const val OP_GET_OBJECT_HANDLES = 0x1007
        private const val OP_GET_OBJECT = 0x1009
        private const val OP_INITIATE_CAPTURE = 0x100E
        private const val OP_GET_PARTIAL_OBJECT = 0x101B
        private const val EVENT_OBJECT_ADDED = 0x4002

        // Canon EOS vendor opcodes & events
        private const val OP_CANON_GET_PARTIAL_OBJECT = 0x9107
        private const val OP_CANON_REMOTE_RELEASE = 0x910F
        private const val OP_CANON_SET_DEVICE_PROP_EX = 0x9110
        private const val OP_CANON_SET_REMOTE_MODE = 0x9114
        private const val OP_CANON_SET_EVENT_MODE = 0x9115
        private const val OP_CANON_GET_EVENT = 0x9116
        private const val OP_CANON_TRANSFER_COMPLETE = 0x9117
        private const val OP_CANON_REMOTE_RELEASE_ON = 0x9128
        private const val OP_CANON_REMOTE_RELEASE_OFF = 0x9129
        private const val OP_CANON_INITIATE_VIEWFINDER = 0x9151
        private const val OP_CANON_TERMINATE_VIEWFINDER = 0x9152
        private const val OP_CANON_GET_VIEWFINDER_DATA = 0x9153
        private const val PROP_CANON_EVF_OUTPUT_DEVICE = 0xD1B0
        private const val EVENT_CANON_OBJECT_ADDED_EX = 0xC181
        private const val EVENT_CANON_REQUEST_OBJECT_TRANSFER = 0xC186
        private const val EVENT_CANON_OBJECT_ADDED_EX2 = 0xC1A7
        private const val EVENT_CANON_REQUEST_OBJECT_TRANSFER_EX = 0xC1A9

        // Nikon vendor opcodes & events
        private const val OP_NIKON_CAPTURE_SDRAM = 0x90C0
        private const val OP_NIKON_GET_EVENT = 0x90C7
        private const val OP_NIKON_DEVICE_READY = 0x90C8
        private const val OP_NIKON_START_LIVEVIEW = 0x9201
        private const val OP_NIKON_END_LIVEVIEW = 0x9202
        private const val OP_NIKON_GET_LIVEVIEW_IMAGE = 0x9203
        private const val OP_NIKON_CAPTURE_MEDIA = 0x9207
        private const val EVENT_NIKON_OBJECT_ADDED_SDRAM = 0xC101
        private const val EVENT_NIKON_CAPTURE_COMPLETE_SDRAM = 0xC102

        private const val MAX_CAPTURED_BITMAP_EDGE = 2560
        private const val MAX_LIVEVIEW_BITMAP_EDGE = 1280

        private fun tipFor(brand: PtpCameraBrand): String = when (brand) {
            PtpCameraBrand.CANON ->
                "Di Canon EOS: matikan Wi-Fi kamera, set mode ke M/Av/Tv/P, pasang kartu SD (format JPEG), lalu hubungkan dengan kabel data USB OTG."
            PtpCameraBrand.NIKON ->
                "Di Nikon: pasang kartu SD (format JPEG), set mode ke M/A/S/P, tutup aplikasi galeri/MTP lain, lalu hubungkan dengan kabel data USB OTG."
            PtpCameraBrand.GENERIC ->
                "Pastikan kamera dalam mode USB PTP / PC Tether (bukan Mass Storage), gunakan kabel data USB OTG. Untuk Live View non-Sony/Canon/Nikon, gunakan USB Capture Card."
        }
    }

    private data class PtpResult(val responseCode: Int, val data: ByteArray)

    private val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioMutex = Mutex()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    @Volatile private var isCapturingPhoto = false
    @Volatile private var activeBrand = PtpCameraBrand.GENERIC
    @Volatile private var pendingPhysicalHandle: Int = 0
    @Volatile private var canonLiveViewParam: Int = 0x00100000
    @Volatile private var liveViewActive = false
    @Volatile private var supportedOps: Set<Int> = emptySet()
    @Volatile private var lastCaptureCompletedMs: Long = 0L
    private val downloadedHandles = HashSet<Int>()

    private var connection: UsbDeviceConnection? = null
    private var usbInterface: UsbInterface? = null
    private var epOut: UsbEndpoint? = null
    private var epIn: UsbEndpoint? = null
    private var epInt: UsbEndpoint? = null
    private var activeDevice: UsbDevice? = null
    private var transactionId: Int = 1
    private var streamJob: Job? = null
    private var eventDrainJob: Job? = null
    private var receiverRegistered = false
    private var currentModelLabel: String = "USB DSLR"
    private var knownHandlesSnapshot: Set<Int> = emptySet()
    private var pendingPreferredBrand: PtpCameraBrand? = null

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
                        val brand = device?.let { PtpCameraBrand.fromVendorId(it.vendorId) } ?: (pendingPreferredBrand ?: PtpCameraBrand.GENERIC)
                        val msg = "Izin USB ditolak untuk ${device?.productName ?: brand.displayName}."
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
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        ContextCompat.registerReceiver(context, usbReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        receiverRegistered = true
    }

    fun isConnected(): Boolean = _connectionState.value is SonyConnectionState.Connected && connection != null

    fun findBestNonSonyDevice(
        preferredDeviceId: String? = null,
        preferredBrand: PtpCameraBrand? = null
    ): UsbDevice? {
        val devices = usbManager?.deviceList?.values?.filter { it.vendorId != SONY_VENDOR_ID } ?: return null
        if (preferredDeviceId != null) {
            devices.firstOrNull { it.deviceName == preferredDeviceId && (findPreferredPtpInterface(it) != null || it.vendorId in NON_SONY_CAMERA_VIDS) }
                ?.let { return it }
        }
        if (preferredBrand == PtpCameraBrand.CANON) {
            devices.firstOrNull { it.vendorId == CANON_VENDOR_ID }?.let { return it }
        }
        if (preferredBrand == PtpCameraBrand.NIKON) {
            devices.firstOrNull { it.vendorId == NIKON_VENDOR_ID }?.let { return it }
        }
        return devices.firstOrNull { it.vendorId in NON_SONY_CAMERA_VIDS && findPreferredPtpInterface(it) != null }
            ?: devices.firstOrNull { it.vendorId in NON_SONY_CAMERA_VIDS }
            ?: devices.firstOrNull { findPreferredPtpInterface(it) != null }
    }

    fun connect(preferredDeviceId: String? = null, preferredBrand: PtpCameraBrand? = null) {
        registerReceiverIfNeeded()
        pendingPreferredBrand = preferredBrand
        val manager = usbManager ?: run {
            _connectionState.value = SonyConnectionState.Error("USB Host API tidak tersedia di perangkat ini.")
            return
        }
        val target = findBestNonSonyDevice(preferredDeviceId, preferredBrand)
        if (target == null) {
            val brand = preferredBrand ?: PtpCameraBrand.GENERIC
            addLog("Kamera ${brand.displayName} belum terdeteksi di port USB OTG.")
            _connectionState.value = SonyConnectionState.Error(
                message = "Tidak ada kamera ${brand.displayName} USB OTG terdeteksi.",
                tip = tipFor(brand)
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
        val brand = PtpCameraBrand.fromVendorId(device.vendorId)
        val label = device.productName ?: brand.displayName
        addLog("Meminta izin akses USB untuk $label...")
        _connectionState.value = SonyConnectionState.RequestingPermission(label)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val intent = Intent(ACTION_USB_PERMISSION).setPackage(context.packageName)
        val pendingIntent = PendingIntent.getBroadcast(context, 1, intent, flags)
        manager.requestPermission(device, pendingIntent)
    }

    private fun connectDeviceAsync(device: UsbDevice) {
        scope.launch {
            val brand = PtpCameraBrand.fromVendorId(device.vendorId)
            val label = device.productName ?: brand.displayName
            _connectionState.value = SonyConnectionState.Connecting(label, "Membuka sesi PTP $label...")
            openAndConnect(device).onFailure { err ->
                _connectionState.value = SonyConnectionState.Error(
                    message = err.message ?: "Gagal membuka koneksi USB PTP ke $label.",
                    tip = tipFor(brand)
                )
            }
        }
    }

    private suspend fun openAndConnect(device: UsbDevice): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            disconnectInternal()
            val manager = usbManager ?: throw IllegalStateException("UsbManager null")
            val brand = PtpCameraBrand.fromVendorId(device.vendorId)
            activeBrand = brand

            val classList = (0 until device.interfaceCount).joinToString(" | ") { idx ->
                val i = device.getInterface(idx)
                "IF$idx:0x${i.interfaceClass.toString(16)}/${i.interfaceSubclass}/${i.interfaceProtocol}(${i.endpointCount}ep)"
            }
            addLog("USB ${device.productName ?: brand.displayName} VID:0x${device.vendorId.toString(16)} PID:0x${device.productId.toString(16)} [$classList]")

            val intf = findPreferredPtpInterface(device)
            if (intf == null) {
                val hasMsc = (0 until device.interfaceCount).any {
                    device.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
                }
                val hasUvc = (0 until device.interfaceCount).any {
                    device.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_VIDEO
                }
                throw IllegalStateException(
                    when {
                        hasMsc -> "Kamera terdeteksi dalam mode Mass Storage (MSC), bukan PTP. Ubah pengaturan USB kamera ke PTP / PC Tether lalu colok ulang."
                        hasUvc -> "Kamera terdeteksi dalam mode Webcam (UVC). Gunakan opsi 'USB Capture Card' atau ubah mode USB kamera ke PTP."
                        else -> "Antarmuka PTP Still Image (Class 0x06) tidak ditemukan ($classList)."
                    }
                )
            }

            var outEndpoint: UsbEndpoint? = null
            var inEndpoint: UsbEndpoint? = null
            var intEndpoint: UsbEndpoint? = null
            for (i in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(i)
                when {
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == UsbConstants.USB_DIR_OUT -> outEndpoint = ep
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == UsbConstants.USB_DIR_IN -> inEndpoint = ep
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_INT && ep.direction == UsbConstants.USB_DIR_IN -> intEndpoint = ep
                }
            }
            if (outEndpoint == null || inEndpoint == null) {
                throw IllegalStateException("Endpoint bulk IN/OUT PTP tidak lengkap pada kamera.")
            }

            val conn = manager.openDevice(device)
                ?: throw IllegalStateException("Gagal membuka perangkat USB. Pastikan izin akses diberikan & kabel OTG mendukung data.")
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
            pendingPhysicalHandle = 0
            downloadedHandles.clear()
            lastCaptureCompletedMs = 0L
            supportedOps = emptySet()

            clearEndpointHalt(conn, outEndpoint)
            clearEndpointHalt(conn, inEndpoint)
            intEndpoint?.let { clearEndpointHalt(conn, it) }
            delay(180)
            drainStaleBulkIn(conn, inEndpoint)

            val parsedModel = openSessionWithRecovery(conn, intf, outEndpoint, inEndpoint, device, brand)
            currentModelLabel = parsedModel

            var liveViewHint = ""
            when (brand) {
                PtpCameraBrand.CANON -> {
                    _connectionState.value = SonyConnectionState.Connecting(parsedModel, "Handshake Canon EOS Remote...")
                    val ok = initCanonRemoteHandshake()
                    liveViewHint = if (ok) "Menyiapkan Live View Canon EOS..." else "Mode PTP Canon dasar aktif. Pastikan Wi-Fi kamera mati & dial di M/Av/Tv/P."
                }
                PtpCameraBrand.NIKON -> {
                    _connectionState.value = SonyConnectionState.Connecting(parsedModel, "Menyiapkan Live View Nikon...")
                    val ok = startNikonLiveViewLocked()
                    liveViewHint = if (ok) "Menyiapkan Live View Nikon..." else "Terhubung (capture aktif). Jika Live View tidak muncul, pastikan mode M/A/S/P & kartu SD terpasang."
                }
                PtpCameraBrand.GENERIC -> {
                    liveViewHint = "Mode PTP standar aktif (capture foto siap). Live View USB khusus Sony/Canon/Nikon — gunakan Capture Card jika perlu preview eksternal."
                }
            }

            // Snapshot existing object handles for fallback handle-diff capture
            ioMutex.withLock {
                knownHandlesSnapshot = fetchAllObjectHandles()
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
                protocolVersion = 100,
                fps = 0,
                liveViewHint = liveViewHint
            )

            when (brand) {
                PtpCameraBrand.CANON -> {
                    startCanonEventAndLiveViewLoop()
                }
                PtpCameraBrand.NIKON -> {
                    startNikonEventLoop()
                    startNikonLiveViewLoop()
                }
                PtpCameraBrand.GENERIC -> {
                    startGenericInterruptEventLoop()
                    addLog(liveViewHint)
                }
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
        device: UsbDevice,
        brand: PtpCameraBrand
    ): String {
        var lastError: Throwable? = null
        repeat(3) { attempt ->
            try {
                // ISO 15740: pre-session commands use transactionId = 0
                val info = runCatching {
                    sendCommandAndReceive(OP_GET_DEVICE_INFO, intArrayOf(), timeoutMs = 2000, explicitTxId = 0)
                }.getOrNull()
                if (info != null && info.responseCode == RESP_OK && info.data.isNotEmpty()) {
                    supportedOps = parseSupportedOps(info.data)
                    addLog("GetDeviceInfo OK (${supportedOps.size} opcodes didukung)")
                }

                val openRes = sendCommandAndReceive(OP_OPEN_SESSION, intArrayOf(1), timeoutMs = 2500, explicitTxId = 0)
                when (openRes.responseCode) {
                    RESP_OK -> {
                        transactionId = 1
                        val model = info?.data?.let { parseModelFromDeviceInfo(it) }
                            ?: device.productName
                            ?: brand.displayName
                        addLog("Sesi PTP terbuka: $model")
                        return model
                    }
                    RESP_SESSION_ALREADY_OPEN -> {
                        addLog("Sesi sebelumnya masih terbuka — menutup lalu membuka ulang...")
                        runCatching { sendCommandAndReceive(OP_CLOSE_SESSION, intArrayOf(), timeoutMs = 800) }
                        delay(150)
                        val retry = sendCommandAndReceive(OP_OPEN_SESSION, intArrayOf(1), timeoutMs = 2500, explicitTxId = 0)
                        if (retry.responseCode == RESP_OK || retry.responseCode == RESP_SESSION_ALREADY_OPEN) {
                            transactionId = 1
                            val model = info?.data?.let { parseModelFromDeviceInfo(it) }
                                ?: device.productName
                                ?: brand.displayName
                            addLog("Sesi PTP pulih: $model")
                            return model
                        }
                        throw IllegalStateException("OpenSession gagal setelah close (0x${retry.responseCode.toString(16)})")
                    }
                    else -> throw IllegalStateException("OpenSession ditolak (0x${openRes.responseCode.toString(16)})")
                }
            } catch (e: Exception) {
                lastError = e
                addLog("Percobaan OpenSession ${attempt + 1}/3 gagal: ${e.message}")
                if (attempt < 2) {
                    sendPtpDeviceReset(conn, intf)
                    clearEndpointHalt(conn, outEp)
                    clearEndpointHalt(conn, inEp)
                    delay(450)
                    drainStaleBulkIn(conn, inEp)
                }
            }
        }
        throw lastError ?: IllegalStateException("Tidak dapat membuka sesi PTP dengan kamera.")
    }

    // -------------------------------------------------------------------------
    // CANON EOS (0x04A9)
    // -------------------------------------------------------------------------

    private suspend fun initCanonRemoteHandshake(): Boolean = ioMutex.withLock {
        val remote = runCatching { sendCommandAndReceive(OP_CANON_SET_REMOTE_MODE, intArrayOf(1), timeoutMs = 2000) }.getOrNull()
        addLog("Canon SetRemoteMode(0x9114): 0x${(remote?.responseCode ?: -1).toString(16)}")
        val evt = runCatching { sendCommandAndReceive(OP_CANON_SET_EVENT_MODE, intArrayOf(1), timeoutMs = 2000) }.getOrNull()
        addLog("Canon SetEventMode(0x9115): 0x${(evt?.responseCode ?: -1).toString(16)}")

        // Drain initial ~11KB property dump from Canon EOS
        repeat(3) {
            val dump = runCatching { sendCommandAndReceive(OP_CANON_GET_EVENT, intArrayOf(), timeoutMs = 1800) }.getOrNull()
            if (dump == null || dump.data.size <= 8) return@repeat
        }

        // Route Live View (EVF) to both camera LCD and host (0x03), fallback host-only (0x02)
        var evfOk = setCanonDevicePropEx(PROP_CANON_EVF_OUTPUT_DEVICE, 0x03)
        if (!evfOk) {
            evfOk = setCanonDevicePropEx(PROP_CANON_EVF_OUTPUT_DEVICE, 0x02)
        }
        if (!evfOk) {
            val initVf = runCatching { sendCommandAndReceive(OP_CANON_INITIATE_VIEWFINDER, intArrayOf(), timeoutMs = 2000) }.getOrNull()
            evfOk = initVf?.responseCode == RESP_OK
            addLog("Canon InitiateViewfinder(0x9151): 0x${(initVf?.responseCode ?: -1).toString(16)}")
        }
        liveViewActive = evfOk
        canonLiveViewParam = 0x00100000
        delay(250)
        (remote?.responseCode == RESP_OK) || evfOk
    }

    private fun setCanonDevicePropEx(propCode: Int, value: Int): Boolean {
        val payload = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(12)
            .putInt(propCode)
            .putInt(value)
            .array()
        val res = runCatching { sendCommandWithData(OP_CANON_SET_DEVICE_PROP_EX, intArrayOf(), payload) }.getOrNull()
        addLog("Canon SetDevicePropValueEx(0x${propCode.toString(16)}=$value): 0x${(res?.responseCode ?: -1).toString(16)}")
        return res?.responseCode == RESP_OK
    }

    private fun startCanonEventAndLiveViewLoop() {
        streamJob?.cancel()
        streamJob = scope.launch {
            var frameCount = 0
            var fpsWindowStart = SystemClock.elapsedRealtime()
            var lastEventPollMs = 0L
            var paramTriedAlt = false
            var consecutiveErrors = 0
            var firstFrameLogged = false

            while (currentCoroutineContext().isActive && connection != null) {
                if (isCapturingPhoto) {
                    delay(80)
                    continue
                }
                val now = SystemClock.elapsedRealtime()
                val frameResult = ioMutex.withLock {
                    // Poll Canon EOS events every ~300ms so physical shutter & camera state arrive smoothly
                    if (now - lastEventPollMs >= 300L) {
                        lastEventPollMs = now
                        val evtRes = runCatching {
                            sendCommandAndReceive(OP_CANON_GET_EVENT, intArrayOf(), timeoutMs = 1200)
                        }.getOrNull()
                        if (evtRes != null && evtRes.responseCode == RESP_OK && evtRes.data.size >= 8) {
                            handleCanonEvents(evtRes.data)
                        }
                    }

                    // Pull Live View JPEG frame
                    val res = runCatching {
                        val params = if (canonLiveViewParam == -1) intArrayOf() else intArrayOf(canonLiveViewParam)
                        sendCommandAndReceive(OP_CANON_GET_VIEWFINDER_DATA, params, timeoutMs = 2000)
                    }.getOrNull()
                    res
                }

                if (frameResult != null && frameResult.responseCode == RESP_OK && frameResult.data.size > 512) {
                    val jpeg = extractEmbeddedJpeg(frameResult.data)
                    val bmp = jpeg?.let { decodeScaledBitmap(it, MAX_LIVEVIEW_BITMAP_EDGE) }
                    if (bmp != null) {
                        consecutiveErrors = 0
                        _liveViewFrame.value = bmp
                        frameCount++
                        if (!firstFrameLogged) {
                            firstFrameLogged = true
                            addLog("Live View Canon aktif (${bmp.width}×${bmp.height})")
                        }
                        val elapsed = SystemClock.elapsedRealtime() - fpsWindowStart
                        if (elapsed >= 1000L || !firstFrameLogged) {
                            val fps = ((frameCount * 1000f) / elapsed.coerceAtLeast(1L)).toInt()
                            frameCount = 0
                            fpsWindowStart = SystemClock.elapsedRealtime()
                            updateConnectedMetrics(fps = fps, resolution = "${bmp.width}×${bmp.height}", hint = "")
                        }
                    }
                    delay(45)
                } else {
                    consecutiveErrors++
                    val code = frameResult?.responseCode ?: -1
                    if (!paramTriedAlt && consecutiveErrors == 4 && code != RESP_CANON_NOT_READY && code != RESP_DEVICE_BUSY) {
                        paramTriedAlt = true
                        canonLiveViewParam = when (canonLiveViewParam) {
                            0x00100000 -> 0x00200000
                            0x00200000 -> -1
                            else -> 0x00100000
                        }
                        addLog("Canon Live View mencoba parameter alternatif 0x${canonLiveViewParam.toString(16)}")
                    } else if (consecutiveErrors == 12 && !firstFrameLogged) {
                        updateConnectedMetrics(
                            fps = 0,
                            resolution = "",
                            hint = "Live View Canon belum siap (kode 0x${code.toString(16)}). Pastikan tidak dalam menu/playback kamera."
                        )
                    }
                    delay(if (code == RESP_CANON_NOT_READY || code == RESP_DEVICE_BUSY) 180 else 120)
                }
            }
        }
    }

    private fun handleCanonEvents(data: ByteArray) {
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        while (buf.remaining() >= 8) {
            val startPos = buf.position()
            val recSize = buf.int
            val eventCode = buf.int
            if (recSize < 8 || startPos + recSize > data.size) break
            if ((eventCode == EVENT_CANON_REQUEST_OBJECT_TRANSFER ||
                    eventCode == EVENT_CANON_OBJECT_ADDED_EX ||
                    eventCode == EVENT_CANON_REQUEST_OBJECT_TRANSFER_EX ||
                    eventCode == EVENT_CANON_OBJECT_ADDED_EX2) && recSize >= 12
            ) {
                val objHandle = buf.int
                if (objHandle != 0 && objHandle !in downloadedHandles) {
                    pendingPhysicalHandle = objHandle
                    val sinceLast = SystemClock.elapsedRealtime() - lastCaptureCompletedMs
                    if (!isCapturingPhoto && sinceLast > 1200L) {
                        addLog("Shutter fisik Canon terdeteksi (handle=0x${objHandle.toString(16)})")
                        _physicalShutterEvents.tryEmit(Unit)
                    }
                }
            }
            buf.position(startPos + recSize)
        }
    }

    private suspend fun captureCanonPhotoBytes(): ByteArray? {
        pendingPhysicalHandle = 0
        val beforeHandles = ioMutex.withLock { fetchAllObjectHandles() }

        // Fire Canon shutter (prefer modern 0x9128/0x9129, fallback to legacy 0x910F or 0x100E)
        ioMutex.withLock {
            val useModern = supportedOps.isEmpty() || OP_CANON_REMOTE_RELEASE_ON in supportedOps
            if (useModern) {
                addLog("Canon RemoteReleaseOn (0x9128)...")
                val half = runCatching { sendCommandAndReceive(OP_CANON_REMOTE_RELEASE_ON, intArrayOf(1, 0), timeoutMs = 4000) }.getOrNull()
                if (half?.responseCode == RESP_OK) {
                    delay(180)
                    try {
                        val full = runCatching { sendCommandAndReceive(OP_CANON_REMOTE_RELEASE_ON, intArrayOf(2, 0), timeoutMs = 6000) }.getOrNull()
                        addLog("Canon Shutter penuh: 0x${(full?.responseCode ?: -1).toString(16)}")
                        delay(180)
                    } finally {
                        runCatching { sendCommandAndReceive(OP_CANON_REMOTE_RELEASE_OFF, intArrayOf(2), timeoutMs = 2000) }
                        runCatching { sendCommandAndReceive(OP_CANON_REMOTE_RELEASE_OFF, intArrayOf(1), timeoutMs = 2000) }
                    }
                } else {
                    val legacy = runCatching { sendCommandAndReceive(OP_CANON_REMOTE_RELEASE, intArrayOf(), timeoutMs = 6000) }.getOrNull()
                    addLog("Canon Legacy RemoteRelease(0x910F): 0x${(legacy?.responseCode ?: -1).toString(16)}")
                    if (legacy?.responseCode != RESP_OK) {
                        sendCommandAndReceive(OP_INITIATE_CAPTURE, intArrayOf(0, 0), timeoutMs = 6000)
                    }
                }
            } else if (OP_CANON_REMOTE_RELEASE in supportedOps) {
                sendCommandAndReceive(OP_CANON_REMOTE_RELEASE, intArrayOf(), timeoutMs = 6000)
            } else {
                sendCommandAndReceive(OP_INITIATE_CAPTURE, intArrayOf(0, 0), timeoutMs = 6000)
            }
        }

        // Poll Canon GetEvent for RequestObjectTransfer / ObjectAddedEx handle, with GetObjectHandles diff fallback
        val startMs = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - startMs < 15000L) {
            val bytes = ioMutex.withLock {
                if (pendingPhysicalHandle == 0) {
                    val evt = runCatching { sendCommandAndReceive(OP_CANON_GET_EVENT, intArrayOf(), timeoutMs = 1500) }.getOrNull()
                    if (evt != null && evt.responseCode == RESP_OK && evt.data.size >= 8) {
                        handleCanonEvents(evt.data)
                    }
                }
                val handle = if (pendingPhysicalHandle != 0 &&
                    pendingPhysicalHandle !in beforeHandles &&
                    pendingPhysicalHandle !in downloadedHandles
                ) {
                    pendingPhysicalHandle
                } else {
                    val after = fetchAllObjectHandles()
                    after.firstOrNull { it !in beforeHandles && it !in downloadedHandles } ?: 0
                }
                if (handle != 0) {
                    val downloaded = downloadObjectByHandle(handle, isCanon = true)
                    if (downloaded != null) {
                        downloadedHandles.add(handle)
                        pendingPhysicalHandle = 0
                        knownHandlesSnapshot = fetchAllObjectHandles()
                        return@withLock downloaded
                    }
                }
                null
            }
            if (bytes != null) return bytes
            delay(250)
        }
        addLog("Timeout menunggu file foto dari Canon EOS.")
        return null
    }

    // -------------------------------------------------------------------------
    // NIKON DSLR / Z-SERIES (0x04B0)
    // -------------------------------------------------------------------------

    private suspend fun startNikonLiveViewLocked(): Boolean = ioMutex.withLock {
        val start = runCatching { sendCommandAndReceive(OP_NIKON_START_LIVEVIEW, intArrayOf(), timeoutMs = 3000) }.getOrNull()
        addLog("Nikon StartLiveView(0x9201): 0x${(start?.responseCode ?: -1).toString(16)}")
        if (start == null || (start.responseCode != RESP_OK && start.responseCode != RESP_DEVICE_BUSY)) {
            return@withLock false
        }
        // Poll DeviceReady (0x90C8) until camera finishes lifting mirror / initializing sensor
        val deadline = SystemClock.elapsedRealtime() + 4000L
        while (SystemClock.elapsedRealtime() < deadline) {
            val ready = runCatching { sendCommandAndReceive(OP_NIKON_DEVICE_READY, intArrayOf(), timeoutMs = 1200) }.getOrNull()
            if (ready?.responseCode == RESP_OK) {
                liveViewActive = true
                return@withLock true
            }
            delay(180)
        }
        liveViewActive = true
        true
    }

    private fun startNikonEventLoop() {
        eventDrainJob?.cancel()
        eventDrainJob = scope.launch {
            while (currentCoroutineContext().isActive && connection != null) {
                if (isCapturingPhoto) {
                    delay(120)
                    continue
                }
                ioMutex.withLock {
                    val evt = runCatching { sendCommandAndReceive(OP_NIKON_GET_EVENT, intArrayOf(), timeoutMs = 1000) }.getOrNull()
                    if (evt != null && evt.responseCode == RESP_OK && evt.data.size >= 2) {
                        handleNikonEvents(evt.data)
                    }
                }
                delay(350)
            }
        }
    }

    private fun handleNikonEvents(data: ByteArray) {
        if (data.size < 2) return
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val count = buf.short.toInt() and 0xFFFF
        repeat(count) {
            if (buf.remaining() < 6) return
            val code = buf.short.toInt() and 0xFFFF
            val param = buf.int
            if (code == EVENT_NIKON_OBJECT_ADDED_SDRAM || code == EVENT_OBJECT_ADDED) {
                if (param != 0 && param !in downloadedHandles) {
                    pendingPhysicalHandle = param
                    val sinceLast = SystemClock.elapsedRealtime() - lastCaptureCompletedMs
                    if (!isCapturingPhoto && sinceLast > 1200L) {
                        addLog("Shutter fisik Nikon terdeteksi (code=0x${code.toString(16)}, handle=0x${param.toString(16)})")
                        _physicalShutterEvents.tryEmit(Unit)
                    }
                }
            } else if (code == EVENT_NIKON_CAPTURE_COMPLETE_SDRAM && !isCapturingPhoto) {
                addLog("Capture selesai di SDRAM Nikon.")
            }
        }
    }

    private fun startNikonLiveViewLoop() {
        streamJob?.cancel()
        streamJob = scope.launch {
            var frameCount = 0
            var fpsWindowStart = SystemClock.elapsedRealtime()
            var firstFrameLogged = false
            var consecutiveErrors = 0

            while (currentCoroutineContext().isActive && connection != null) {
                if (isCapturingPhoto) {
                    delay(80)
                    continue
                }
                val frameResult = ioMutex.withLock {
                    runCatching {
                        sendCommandAndReceive(OP_NIKON_GET_LIVEVIEW_IMAGE, intArrayOf(), timeoutMs = 2000)
                    }.getOrNull()
                }
                if (frameResult != null && frameResult.responseCode == RESP_OK && frameResult.data.size > 512) {
                    val jpeg = extractEmbeddedJpeg(frameResult.data)
                    val bmp = jpeg?.let { decodeScaledBitmap(it, MAX_LIVEVIEW_BITMAP_EDGE) }
                    if (bmp != null) {
                        consecutiveErrors = 0
                        _liveViewFrame.value = bmp
                        frameCount++
                        if (!firstFrameLogged) {
                            firstFrameLogged = true
                            addLog("Live View Nikon aktif (${bmp.width}×${bmp.height})")
                        }
                        val elapsed = SystemClock.elapsedRealtime() - fpsWindowStart
                        if (elapsed >= 1000L) {
                            val fps = ((frameCount * 1000f) / elapsed.coerceAtLeast(1L)).toInt()
                            frameCount = 0
                            fpsWindowStart = SystemClock.elapsedRealtime()
                            updateConnectedMetrics(fps = fps, resolution = "${bmp.width}×${bmp.height}", hint = "")
                        }
                    }
                    delay(45)
                } else {
                    consecutiveErrors++
                    val code = frameResult?.responseCode ?: -1
                    if (consecutiveErrors == 12 && !firstFrameLogged) {
                        updateConnectedMetrics(
                            fps = 0,
                            resolution = "",
                            hint = "Live View Nikon belum tersedia (kode 0x${code.toString(16)}). Tekan Retry Live View atau cek baterai/mode kamera."
                        )
                    }
                    delay(if (code == RESP_DEVICE_BUSY) 180 else 120)
                }
            }
        }
    }

    private suspend fun captureNikonPhotoBytes(): ByteArray? {
        pendingPhysicalHandle = 0
        val beforeHandles = ioMutex.withLock { fetchAllObjectHandles() }

        ioMutex.withLock {
            val useSdram = supportedOps.isEmpty() || OP_NIKON_CAPTURE_SDRAM in supportedOps
            val capRes = if (useSdram) {
                runCatching { sendCommandAndReceive(OP_NIKON_CAPTURE_SDRAM, intArrayOf(0xFFFFFFFF.toInt()), timeoutMs = 6000) }.getOrNull()
            } else null

            if (capRes?.responseCode == RESP_OK) {
                addLog("Nikon InitiateCaptureRecInSdram(0x90C0) OK")
            } else {
                addLog("Nikon SDRAM fallback (kode=0x${(capRes?.responseCode ?: -1).toString(16)}) → mencoba RecInMedia(0x9207)...")
                val mediaRes = runCatching { sendCommandAndReceive(OP_NIKON_CAPTURE_MEDIA, intArrayOf(0xFFFFFFFF.toInt(), 0), timeoutMs = 6000) }.getOrNull()
                if (mediaRes?.responseCode != RESP_OK) {
                    sendCommandAndReceive(OP_INITIATE_CAPTURE, intArrayOf(0, 0), timeoutMs = 6000)
                }
            }
        }

        val startMs = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - startMs < 15000L) {
            val bytes = ioMutex.withLock {
                if (pendingPhysicalHandle == 0) {
                    val evt = runCatching { sendCommandAndReceive(OP_NIKON_GET_EVENT, intArrayOf(), timeoutMs = 1200) }.getOrNull()
                    if (evt != null && evt.responseCode == RESP_OK && evt.data.size >= 2) {
                        handleNikonEvents(evt.data)
                    }
                }
                val handle = if (pendingPhysicalHandle != 0 &&
                    pendingPhysicalHandle !in beforeHandles &&
                    pendingPhysicalHandle !in downloadedHandles
                ) {
                    pendingPhysicalHandle
                } else {
                    val after = fetchAllObjectHandles()
                    after.firstOrNull { it !in beforeHandles && it !in downloadedHandles } ?: 0
                }
                if (handle != 0) {
                    val downloaded = downloadObjectByHandle(handle, isCanon = false)
                    if (downloaded != null) {
                        downloadedHandles.add(handle)
                        pendingPhysicalHandle = 0
                        knownHandlesSnapshot = fetchAllObjectHandles()
                        return@withLock downloaded
                    }
                }
                null
            }
            if (bytes != null) return bytes
            delay(250)
        }
        addLog("Timeout menunggu file foto dari Nikon.")
        return null
    }

    // -------------------------------------------------------------------------
    // GENERIC ISO 15740 PTP (Fujifilm, Panasonic, Olympus, Pentax, etc.)
    // -------------------------------------------------------------------------

    private fun startGenericInterruptEventLoop() {
        val intEp = epInt ?: return
        eventDrainJob?.cancel()
        eventDrainJob = scope.launch {
            val buf = ByteArray(intEp.maxPacketSize.coerceAtLeast(64))
            while (currentCoroutineContext().isActive && connection != null) {
                val n = runCatching { connection?.bulkTransfer(intEp, buf, buf.size, 300) ?: -1 }.getOrDefault(-1)
                if (n >= 12) {
                    val hdr = ByteBuffer.wrap(buf, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
                    hdr.int
                    val type = hdr.short.toInt() and 0xFFFF
                    val code = hdr.short.toInt() and 0xFFFF
                    hdr.int
                    if (type == TYPE_EVENT && code == EVENT_OBJECT_ADDED && n >= 16) {
                        val handle = ByteBuffer.wrap(buf, 12, 4).order(ByteOrder.LITTLE_ENDIAN).int
                        if (handle != 0 && handle !in downloadedHandles) {
                            pendingPhysicalHandle = handle
                            val sinceLast = SystemClock.elapsedRealtime() - lastCaptureCompletedMs
                            if (!isCapturingPhoto && sinceLast > 1200L) {
                                addLog("Shutter fisik kamera terdeteksi (handle=0x${handle.toString(16)})")
                                _physicalShutterEvents.tryEmit(Unit)
                            }
                        }
                    }
                }
                delay(60)
            }
        }
    }

    private suspend fun captureGenericPhotoBytes(): ByteArray? {
        pendingPhysicalHandle = 0
        val beforeHandles = ioMutex.withLock { fetchAllObjectHandles() }
        ioMutex.withLock {
            val res = runCatching { sendCommandAndReceive(OP_INITIATE_CAPTURE, intArrayOf(0, 0), timeoutMs = 6000) }.getOrNull()
            addLog("Generic InitiateCapture(0x100E): 0x${(res?.responseCode ?: -1).toString(16)}")
        }
        val startMs = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - startMs < 15000L) {
            val bytes = ioMutex.withLock {
                val handle = if (pendingPhysicalHandle != 0 &&
                    pendingPhysicalHandle !in beforeHandles &&
                    pendingPhysicalHandle !in downloadedHandles
                ) {
                    pendingPhysicalHandle
                } else {
                    val after = fetchAllObjectHandles()
                    after.firstOrNull { it !in beforeHandles && it !in downloadedHandles } ?: 0
                }
                if (handle != 0) {
                    val downloaded = downloadObjectByHandle(handle, isCanon = false)
                    if (downloaded != null) {
                        downloadedHandles.add(handle)
                        pendingPhysicalHandle = 0
                        knownHandlesSnapshot = fetchAllObjectHandles()
                        return@withLock downloaded
                    }
                }
                null
            }
            if (bytes != null) return bytes
            delay(300)
        }
        return null
    }

    // -------------------------------------------------------------------------
    // SHARED CAPTURE / LIVE VIEW CONTROLS
    // -------------------------------------------------------------------------

    suspend fun restartLiveView() = withContext(Dispatchers.IO) {
        if (connection == null) return@withContext
        when (activeBrand) {
            PtpCameraBrand.CANON -> {
                addLog("Memulai ulang Live View Canon EOS...")
                ioMutex.withLock {
                    setCanonDevicePropEx(PROP_CANON_EVF_OUTPUT_DEVICE, 0x03) ||
                        setCanonDevicePropEx(PROP_CANON_EVF_OUTPUT_DEVICE, 0x02)
                }
                startCanonEventAndLiveViewLoop()
            }
            PtpCameraBrand.NIKON -> {
                addLog("Memulai ulang Live View Nikon...")
                startNikonLiveViewLocked()
                startNikonLiveViewLoop()
            }
            PtpCameraBrand.GENERIC -> {
                addLog("Kamera PTP generik tidak mendukung Live View vendor USB.")
            }
        }
    }

    suspend fun capturePhoto(): Bitmap? = withContext(Dispatchers.IO) {
        if (connection == null) return@withContext null
        isCapturingPhoto = true
        try {
            val bytes = when (activeBrand) {
                PtpCameraBrand.CANON -> captureCanonPhotoBytes()
                PtpCameraBrand.NIKON -> captureNikonPhotoBytes()
                PtpCameraBrand.GENERIC -> captureGenericPhotoBytes()
            }
            if (bytes != null && bytes.size > 4096) {
                val mb = String.format(Locale.US, "%.2f", bytes.size / (1024f * 1024f))
                addLog("Foto diterima dari $currentModelLabel ($mb MB).")
                decodeScaledBitmap(bytes, MAX_CAPTURED_BITMAP_EDGE)
            } else {
                addLog("Foto terbaru belum diterima dari $currentModelLabel — tidak menggunakan frame lama/Live View.")
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            addLog("Error capture $currentModelLabel: ${e.message}")
            null
        } finally {
            lastCaptureCompletedMs = SystemClock.elapsedRealtime()
            isCapturingPhoto = false
        }
    }

    suspend fun downloadPendingPhysicalPhoto(): Bitmap? = withContext(Dispatchers.IO) {
        if (connection == null) return@withContext null
        isCapturingPhoto = true
        try {
            val startMs = SystemClock.elapsedRealtime()
            while (SystemClock.elapsedRealtime() - startMs < 10000L) {
                val bytes = ioMutex.withLock {
                    val handle = if (pendingPhysicalHandle != 0 && pendingPhysicalHandle !in downloadedHandles) {
                        pendingPhysicalHandle
                    } else {
                        val after = fetchAllObjectHandles()
                        after.firstOrNull { it !in knownHandlesSnapshot && it !in downloadedHandles } ?: 0
                    }
                    if (handle != 0) {
                        val data = downloadObjectByHandle(handle, isCanon = activeBrand == PtpCameraBrand.CANON)
                        if (data != null) {
                            downloadedHandles.add(handle)
                            pendingPhysicalHandle = 0
                            knownHandlesSnapshot = fetchAllObjectHandles()
                            return@withLock data
                        }
                    }
                    null
                }
                if (bytes != null) {
                    return@withContext decodeScaledBitmap(bytes, MAX_CAPTURED_BITMAP_EDGE)
                }
                delay(250)
            }
            null
        } finally {
            lastCaptureCompletedMs = SystemClock.elapsedRealtime()
            isCapturingPhoto = false
        }
    }

    private fun downloadObjectByHandle(handle: Int, isCanon: Boolean): ByteArray? {
        val resp = runCatching {
            sendCommandAndReceive(OP_GET_OBJECT, intArrayOf(handle), timeoutMs = 15000)
        }.getOrNull()
        if (resp != null && resp.responseCode == RESP_OK && resp.data.size > 4096) {
            if (isCanon) {
                runCatching { sendCommandAndReceive(OP_CANON_TRANSFER_COMPLETE, intArrayOf(handle), timeoutMs = 1000) }
            }
            return normalizeJpegBytes(resp.data)
        }
        // Chunked partial read fallback (essential for large JPEGs on older Canon/Nikon firmware)
        val out = ByteArrayOutputStream()
        var offset = 0
        val chunkSize = 512 * 1024
        val partialOp = if (isCanon) OP_CANON_GET_PARTIAL_OBJECT else OP_GET_PARTIAL_OBJECT
        while (offset < 24 * 1024 * 1024) {
            val part = runCatching {
                sendCommandAndReceive(partialOp, intArrayOf(handle, offset, chunkSize), timeoutMs = 6000)
            }.getOrNull() ?: break
            if (part.responseCode != RESP_OK || part.data.isEmpty()) break
            out.write(part.data)
            offset += part.data.size
            if (part.data.size < chunkSize) break
        }
        if (isCanon && out.size() > 4096) {
            runCatching { sendCommandAndReceive(OP_CANON_TRANSFER_COMPLETE, intArrayOf(handle), timeoutMs = 1000) }
        }
        return if (out.size() > 4096) normalizeJpegBytes(out.toByteArray()) else null
    }

    private fun normalizeJpegBytes(data: ByteArray): ByteArray {
        val startsWithJpeg = data.size >= 2 && (data[0].toInt() and 0xFF) == 0xFF && (data[1].toInt() and 0xFF) == 0xD8
        return if (startsWithJpeg) data else (extractEmbeddedJpeg(data) ?: data)
    }

    private fun fetchAllObjectHandles(): Set<Int> {
        val res = runCatching {
            sendCommandAndReceive(OP_GET_OBJECT_HANDLES, intArrayOf(0xFFFFFFFF.toInt(), 0, 0), timeoutMs = 2000)
        }.getOrNull() ?: return emptySet()
        if (res.responseCode != RESP_OK || res.data.size < 4) return emptySet()
        val buf = ByteBuffer.wrap(res.data).order(ByteOrder.LITTLE_ENDIAN)
        val count = buf.int.coerceIn(0, (res.data.size - 4) / 4)
        val set = LinkedHashSet<Int>(count)
        repeat(count) { set.add(buf.int) }
        return set
    }

    private fun updateConnectedMetrics(fps: Int, resolution: String, hint: String) {
        val cur = _connectionState.value
        if (cur is SonyConnectionState.Connected) {
            _connectionState.value = cur.copy(
                fps = fps,
                resolutionLabel = resolution.ifBlank { cur.resolutionLabel },
                liveViewHint = hint
            )
        }
    }

    // -------------------------------------------------------------------------
    // LOW-LEVEL USB PTP TRANSPORT
    // -------------------------------------------------------------------------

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
            throw IllegalStateException("Gagal mengirim perintah 0x${opCode.toString(16).uppercase()}")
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
            throw IllegalStateException("Gagal mengirim payload 0x${opCode.toString(16).uppercase()}")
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
            throw IllegalStateException("Gagal mengirim PTP 0x${opCode.toString(16).uppercase()} ($sent/$cmdLen)")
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
        // Scan for standard JPEG SOI marker (0xFF 0xD8 0xFF) which handles Canon records & Nikon 128/384/512/1024B headers cleanly
        var start = -1
        for (i in 0 until data.size - 2) {
            if ((data[i].toInt() and 0xFF) == 0xFF &&
                (data[i + 1].toInt() and 0xFF) == 0xD8 &&
                (data[i + 2].toInt() and 0xFF) == 0xFF
            ) {
                start = i
                break
            }
        }
        if (start < 0) {
            for (i in 0 until data.size - 1) {
                if ((data[i].toInt() and 0xFF) == 0xFF && (data[i + 1].toInt() and 0xFF) == 0xD8) {
                    start = i
                    break
                }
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

    private fun parseSupportedOps(data: ByteArray): Set<Int> {
        if (data.size < 20) return emptySet()
        return runCatching {
            val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
            buf.position(8)
            skipPtpString(buf)
            buf.short // functionalMode
            val count = buf.int.coerceIn(0, 512)
            val ops = HashSet<Int>(count)
            repeat(count) {
                ops.add(buf.short.toInt() and 0xFFFF)
            }
            ops
        }.getOrDefault(emptySet())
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
        addLog("Koneksi USB PTP ($currentModelLabel) diputus.")
    }

    private fun disconnectInternal() {
        streamJob?.cancel()
        eventDrainJob?.cancel()
        streamJob = null
        eventDrainJob = null
        pendingPhysicalHandle = 0
        downloadedHandles.clear()
        lastCaptureCompletedMs = 0L
        runCatching {
            if (connection != null) {
                if (liveViewActive) {
                    when (activeBrand) {
                        PtpCameraBrand.CANON -> {
                            runCatching { setCanonDevicePropEx(PROP_CANON_EVF_OUTPUT_DEVICE, 0x01) }
                            runCatching { sendCommandAndReceive(OP_CANON_TERMINATE_VIEWFINDER, intArrayOf(), timeoutMs = 400) }
                        }
                        PtpCameraBrand.NIKON -> {
                            runCatching { sendCommandAndReceive(OP_NIKON_END_LIVEVIEW, intArrayOf(), timeoutMs = 400) }
                        }
                        PtpCameraBrand.GENERIC -> Unit
                    }
                }
                runCatching { sendCommandAndReceive(OP_CLOSE_SESSION, intArrayOf(), timeoutMs = 400) }
                usbInterface?.let { connection?.releaseInterface(it) }
                connection?.close()
            }
        }
        liveViewActive = false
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
        SONY_VENDOR_ID -> "Sony"
        CANON_VENDOR_ID -> "Canon"
        NIKON_VENDOR_ID -> "Nikon"
        FUJI_VENDOR_ID -> "Fujifilm"
        PANASONIC_VENDOR_ID -> "Panasonic"
        OLYMPUS_VENDOR_ID -> "Olympus"
        PENTAX_VENDOR_ID -> "Pentax"
        else -> "USB"
    }
}
