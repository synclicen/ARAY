package com.example.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure-Kotlin Sony Camera Remote API Wi-Fi client (ported from synclicen2/Aray2 using HttpURLConnection).
 * Default Sony A7 endpoint: http://192.168.122.1:8080/sony/camera
 */
class SonyWifiCameraClient {

    companion object {
        private const val TAG = "SonyWifiCam"
        private const val WIFI_TIP =
            "Hubungkan WiFi ponsel ke hotspot Sony A7 (DIRECT-...) melalui menu Send to Smartphone / Smart Remote Embedded."
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val requestId = AtomicInteger(1)
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _connectionState = MutableStateFlow<SonyConnectionState>(SonyConnectionState.Disconnected)
    val connectionState: StateFlow<SonyConnectionState> = _connectionState.asStateFlow()

    private val _liveViewFrame = MutableStateFlow<Bitmap?>(null)
    val liveViewFrame: StateFlow<Bitmap?> = _liveViewFrame.asStateFlow()

    private val _diagnosticLogs = MutableStateFlow<List<String>>(emptyList())
    val diagnosticLogs: StateFlow<List<String>> = _diagnosticLogs.asStateFlow()

    private var streamJob: Job? = null
    private var endpointUrl: String = "http://192.168.122.1:8080/sony/camera"

    private fun addLog(message: String) {
        Log.i(TAG, message)
        val entry = "[${timeFmt.format(Date())}] $message"
        _diagnosticLogs.value = (listOf(entry) + _diagnosticLogs.value).take(40)
    }

    fun isConnected(): Boolean = _connectionState.value is SonyConnectionState.Connected

    fun connect(host: String, port: Int) {
        val cleanHost = host.trim().ifEmpty { "192.168.122.1" }
        val cleanPort = port.coerceIn(1, 65535)
        endpointUrl = "http://$cleanHost:$cleanPort/sony/camera"

        scope.launch {
            disconnectInternal()
            _connectionState.value = SonyConnectionState.Connecting("Sony A7 (WiFi)", "Menghubungi $cleanHost:$cleanPort...")
            addLog("Menghubungi Sony A7 di $endpointUrl ...")
            runCatching {
                // Required by Sony A7 / A7 II before starting live view
                runCatching { callRpc("startRecMode", JSONArray()) }

                val apiResp = callRpc("getAvailableApiList", JSONArray())
                val availableApis = mutableSetOf<String>()
                val resultArr = apiResp.optJSONArray("result")
                if (resultArr != null && resultArr.length() > 0) {
                    val inner = resultArr.optJSONArray(0)
                    if (inner != null) {
                        for (i in 0 until inner.length()) {
                            availableApis.add(inner.optString(i))
                        }
                    }
                }
                addLog("API tersedia: ${availableApis.size} perintah Sony Remote.")

                if (availableApis.isEmpty() || availableApis.contains("setPostviewImageSize")) {
                    runCatching {
                        callRpc("setPostviewImageSize", JSONArray().put("Original"))
                        addLog("Ukuran foto WiFi diset ke Original.")
                    }
                }

                val exp = fetchExposureInfo()
                _connectionState.value = SonyConnectionState.Connected(
                    deviceName = "Sony A7 (WiFi)",
                    protocolVersion = 100,
                    isWifi = true,
                    iso = exp.first,
                    shutterSpeed = exp.second,
                    aperture = exp.third,
                    liveViewHint = "Memulai Live View WiFi..."
                )

                if (availableApis.isEmpty() || availableApis.contains("startLiveview")) {
                    val liveResp = callRpc("startLiveview", JSONArray())
                    val liveUrl = liveResp.optJSONArray("result")?.optString(0).orEmpty()
                    if (liveUrl.isNotBlank()) {
                        addLog("Live View WiFi aktif: $liveUrl")
                        startLiveviewStream(liveUrl)
                    } else {
                        addLog("URL Live View kosong dari kamera.")
                    }
                }
            }.onFailure { err ->
                val msg = "Tidak dapat terhubung ke Sony A7 di $cleanHost:$cleanPort."
                addLog("Gagal WiFi: ${err.message}")
                _connectionState.value = SonyConnectionState.Error(msg, WIFI_TIP)
            }
        }
    }

    private fun startLiveviewStream(liveUrl: String) {
        streamJob?.cancel()
        streamJob = scope.launch {
            var frameCount = 0
            var fpsWindowStart = SystemClock.elapsedRealtime()
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(liveUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 0 // continuous live view stream
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    addLog("Live View HTTP $code")
                    return@launch
                }
                val dis = DataInputStream(BufferedInputStream(conn.inputStream, 32 * 1024))
                val first = dis.read()
                val second = dis.read()
                if (first < 0 || second < 0) return@launch

                val onFrame: (Bitmap) -> Unit = { bmp ->
                    frameCount++
                    _liveViewFrame.value = bmp
                    val now = SystemClock.elapsedRealtime()
                    val cur = _connectionState.value
                    if (now - fpsWindowStart >= 1000L && cur is SonyConnectionState.Connected) {
                        val fps = (frameCount * 1000L / (now - fpsWindowStart)).toInt()
                        _connectionState.value = cur.copy(
                            fps = fps,
                            resolutionLabel = "${bmp.width}×${bmp.height}",
                            liveViewHint = ""
                        )
                        frameCount = 0
                        fpsWindowStart = now
                    }
                }

                val isSonyFrame = first == 0xFF && (second == 0x01 || second == 0x02 || second == 0x11)
                if (isSonyFrame) {
                    parseSonyLiveviewLoop(first, second, dis, onFrame)
                } else {
                    parseMjpegLoop(byteArrayOf(first.toByte(), second.toByte()), dis, onFrame)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: EOFException) {
                addLog("Aliran Live View dihentikan oleh kamera.")
            } catch (e: Exception) {
                addLog("Live View WiFi terputus: ${e.message}")
            } finally {
                conn?.disconnect()
            }
        }
    }

    private suspend fun parseSonyLiveviewLoop(
        initialFirst: Int,
        initialSecond: Int,
        dis: DataInputStream,
        onFrame: (Bitmap) -> Unit
    ) {
        val ctx = currentCoroutineContext()
        var first = initialFirst
        var second = initialSecond
        val payloadHeader = ByteArray(128)
        val commonRest = ByteArray(6)

        while (ctx.isActive) {
            if (first != 0xFF) {
                first = dis.read()
                if (first < 0) break
                second = dis.read()
                if (second < 0) break
                continue
            }
            val payloadType = second
            dis.readFully(commonRest)
            dis.readFully(payloadHeader)

            val isValidStartCode =
                (payloadHeader[0].toInt() and 0xFF) == 0x24 &&
                    (payloadHeader[1].toInt() and 0xFF) == 0x35 &&
                    (payloadHeader[2].toInt() and 0xFF) == 0x68 &&
                    (payloadHeader[3].toInt() and 0xFF) == 0x79
            val jpegSize =
                ((payloadHeader[4].toInt() and 0xFF) shl 16) or
                    ((payloadHeader[5].toInt() and 0xFF) shl 8) or
                    (payloadHeader[6].toInt() and 0xFF)
            val paddingSize = payloadHeader[7].toInt() and 0xFF

            if (!isValidStartCode || jpegSize <= 0 || jpegSize > 8 * 1024 * 1024) {
                first = dis.read()
                if (first < 0) break
                second = dis.read()
                if (second < 0) break
                continue
            }
            val data = ByteArray(jpegSize)
            dis.readFully(data)
            if (paddingSize > 0) {
                var remaining = paddingSize.toLong()
                while (remaining > 0) {
                    val skipped = dis.skip(remaining)
                    if (skipped <= 0) break
                    remaining -= skipped
                }
            }
            if (payloadType == 0x01) {
                BitmapFactory.decodeByteArray(data, 0, data.size)?.let(onFrame)
            }
            first = dis.read()
            if (first < 0) break
            second = dis.read()
            if (second < 0) break
        }
    }

    private suspend fun parseMjpegLoop(
        initialBytes: ByteArray,
        input: DataInputStream,
        onFrame: (Bitmap) -> Unit
    ) {
        val ctx = currentCoroutineContext()
        val buffer = ByteArrayOutputStream(64 * 1024)
        var prev = initialBytes[0].toInt() and 0xFF
        var curr = initialBytes[1].toInt() and 0xFF
        var inFrame = (prev == 0xFF && curr == 0xD8)
        if (inFrame) {
            buffer.write(prev)
            buffer.write(curr)
        }
        while (ctx.isActive) {
            prev = curr
            val next = input.read()
            if (next < 0) break
            curr = next
            if (!inFrame) {
                if (prev == 0xFF && curr == 0xD8) {
                    buffer.reset()
                    buffer.write(0xFF)
                    buffer.write(0xD8)
                    inFrame = true
                }
            } else {
                buffer.write(curr)
                if (prev == 0xFF && curr == 0xD9) {
                    val bytes = buffer.toByteArray()
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let(onFrame)
                    inFrame = false
                } else if (buffer.size() > 6 * 1024 * 1024) {
                    buffer.reset()
                    inFrame = false
                }
            }
        }
    }

    suspend fun capturePhoto(): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            addLog("Memicu rana Sony A7 (WiFi actTakePicture)...")
            val resp = callRpc("actTakePicture", JSONArray())
            val outer = resp.optJSONArray("result") ?: throw IllegalStateException("Respons foto kosong.")
            val urls = outer.optJSONArray(0) ?: throw IllegalStateException("URL foto tidak ditemukan.")
            val postviewUrl = urls.optString(0)
            if (postviewUrl.isBlank()) throw IllegalStateException("URL gambar kosong.")
            val conn = (URL(postviewUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 15000
            }
            try {
                if (conn.responseCode !in 200..299) throw IllegalStateException("HTTP ${conn.responseCode}")
                val bytes = conn.inputStream.readBytes()
                addLog("Foto WiFi diunduh (${bytes.size / 1024} KB).")
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } finally {
                conn.disconnect()
            }
        }.onFailure {
            addLog("Gagal capture WiFi: ${it.message}")
        }.getOrNull()
    }

    private fun fetchExposureInfo(): Triple<String, String, String> {
        return runCatching {
            val resp = callRpc("getEvent", JSONArray().put(false))
            val result = resp.optJSONArray("result") ?: return@runCatching Triple("", "", "")
            var iso = ""
            var shutter = ""
            var aperture = ""
            for (i in 0 until result.length()) {
                val obj = result.optJSONObject(i) ?: continue
                when (obj.optString("type")) {
                    "isoSpeedRate" -> iso = obj.optString("currentIsoSpeedRate", iso)
                    "shutterSpeed" -> shutter = obj.optString("currentShutterSpeed", shutter)
                    "fNumber" -> {
                        val f = obj.optString("currentFNumber")
                        if (f.isNotBlank()) aperture = "f/$f"
                    }
                }
            }
            Triple(iso, shutter, aperture)
        }.getOrDefault(Triple("", "", ""))
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        disconnectInternal()
        addLog("Koneksi WiFi Sony A7 diputus.")
    }

    private fun disconnectInternal() {
        streamJob?.cancel()
        streamJob = null
        runCatching { callRpc("stopLiveview", JSONArray()) }
        _liveViewFrame.value = null
        if (_connectionState.value !is SonyConnectionState.Error) {
            _connectionState.value = SonyConnectionState.Disconnected
        }
    }

    private fun callRpc(method: String, params: JSONArray, version: String = "1.0"): JSONObject {
        val payload = JSONObject()
            .put("method", method)
            .put("params", params)
            .put("id", requestId.getAndIncrement())
            .put("version", version)
            .toString()
            .toByteArray(Charsets.UTF_8)

        val conn = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4000
            readTimeout = 12000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        return try {
            conn.outputStream.use { it.write(payload) }
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("HTTP ${conn.responseCode} saat memanggil $method")
            }
            val json = JSONObject(raw)
            val err = json.optJSONArray("error")
            if (err != null && err.length() >= 2) {
                throw IllegalStateException("Sony API Error ${err.optInt(0)}: ${err.optString(1)}")
            }
            json
        } finally {
            conn.disconnect()
        }
    }
}
