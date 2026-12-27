package com.example.data.license

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.example.data.model.GeneratedLicenseResult
import com.example.data.model.LicenseStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Serializable
data class StoredLicenseData(
    val machineId: String,
    val activationCode: String,
    val licenseType: String,
    val activatedAt: String,
    val expiresAt: String,
    val signature: String
)

/**
 * Offline device-bound license verification ported from ARAY's license.ts.
 */
class LicenseManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("aray_license_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        // Matches original ARAY offline license algorithm so existing codes verify identically.
        private const val LICENSE_SECRET = "ARAY-2026-HUMAS-UIN-ANTASARI-BANJARMASIN"
        private const val ADMIN_KEY_REF = "fajribowo2026"
        private const val KEY_LICENSE_DATA = "aray_license_data"
        private const val KEY_EVENT_SESSION = "aray_event_session_started_at"
        private const val EVENT_GRACE_PERIOD_MS = 72L * 3600L * 1000L
    }

    @SuppressLint("HardwareIds")
    fun getMachineId(): String {
        val androidId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        val dm = context.resources.displayMetrics
        val raw = listOf(
            Build.BRAND,
            Build.MODEL,
            Build.DEVICE,
            androidId,
            "${dm.widthPixels}x${dm.heightPixels}",
            Locale.getDefault().toLanguageTag()
        ).joinToString("|")
        return sha256Hex(raw)
    }

    fun getDisplayMachineId(machineId: String): String {
        val short = machineId.take(12).uppercase(Locale.US)
        if (short.length < 12) return short
        return "${short.substring(0, 4)}-${short.substring(4, 8)}-${short.substring(8, 12)}"
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha256Hex(secret: String, input: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun generateExpectedCode(machineId: String, licenseType: String, expiresAtMillis: Long): String {
        val expiryHex = expiresAtMillis.toString(16)
        val input = "$machineId:$licenseType:$expiryHex:$LICENSE_SECRET"
        val code = sha256Hex(input).take(16).uppercase(Locale.US)
        return "${code.substring(0, 4)}-${code.substring(4, 8)}-${code.substring(8, 12)}-${code.substring(12, 16)}"
    }

    private fun endOfDayMillis(daysAhead: Int): Long {
        val zdt = ZonedDateTime.now(ZoneId.systemDefault())
            .plusDays(daysAhead.toLong())
            .withHour(23)
            .withMinute(59)
            .withSecond(59)
            .withNano(0)
        return zdt.toInstant().toEpochMilli()
    }

    fun verifyActivationCode(machineId: String, activationCode: String): Pair<String, Long>? {
        val normalized = activationCode.replace("-", "").replace(" ", "").uppercase(Locale.US)
        if (normalized.length != 16) return null
        val formatted = "${normalized.substring(0, 4)}-${normalized.substring(4, 8)}-${normalized.substring(8, 12)}-${normalized.substring(12, 16)}"

        for (dayOffset in 0..45) {
            val expMs = endOfDayMillis(dayOffset)
            val expected = generateExpectedCode(machineId, "monthly", expMs)
            if (formatted == expected) {
                return "monthly" to expMs
            }
        }
        return null
    }

    private fun sign(machineId: String, code: String, type: String, activatedAt: String, expiresAt: String): String {
        val payload = """{"machineId":"$machineId","activationCode":"$code","licenseType":"$type","activatedAt":"$activatedAt","expiresAt":"$expiresAt"}"""
        return hmacSha256Hex(LICENSE_SECRET, payload)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
        return diff == 0
    }

    private fun readStored(): StoredLicenseData? {
        val raw = prefs.getString(KEY_LICENSE_DATA, null) ?: return null
        return runCatching {
            val data = json.decodeFromString<StoredLicenseData>(raw)
            val expected = sign(data.machineId, data.activationCode, data.licenseType, data.activatedAt, data.expiresAt)
            if (constantTimeEquals(expected, data.signature)) data else null
        }.getOrNull()
    }

    fun startEventSession() {
        val existing = prefs.getString(KEY_EVENT_SESSION, null)
        if (existing == null) {
            prefs.edit().putString(KEY_EVENT_SESSION, Instant.now().toString()).apply()
        }
    }

    private fun isEventGraceActive(): Pair<Boolean, Int> {
        val startedIso = prefs.getString(KEY_EVENT_SESSION, null) ?: return false to 0
        return runCatching {
            val elapsed = System.currentTimeMillis() - Instant.parse(startedIso).toEpochMilli()
            if (elapsed in 0 until EVENT_GRACE_PERIOD_MS) {
                val hoursLeft = Math.ceil((EVENT_GRACE_PERIOD_MS - elapsed) / 3600000.0).toInt()
                true to hoursLeft
            } else {
                prefs.edit().remove(KEY_EVENT_SESSION).apply()
                false to 0
            }
        }.getOrDefault(false to 0)
    }

    fun checkStatus(): LicenseStatus {
        val machineId = getMachineId()
        val displayId = getDisplayMachineId(machineId)
        val stored = readStored() ?: return LicenseStatus(
            isValid = false,
            isExpired = true,
            machineId = machineId,
            displayMachineId = displayId
        )

        val expMs = runCatching { Instant.parse(stored.expiresAt).toEpochMilli() }.getOrDefault(0L)
        val nowMs = System.currentTimeMillis()
        val expired = expMs <= nowMs
        val daysRemaining = if (expMs > nowMs) Math.ceil((expMs - nowMs) / 86_400_000.0).toInt() else 0
        val (graceActive, graceHours) = if (expired) isEventGraceActive() else false to 0

        return LicenseStatus(
            isValid = (!expired || graceActive) && stored.machineId == machineId,
            isGracePeriod = graceActive,
            isExpired = expired && !graceActive,
            daysRemaining = daysRemaining,
            graceHoursRemaining = graceHours,
            licenseType = stored.licenseType,
            expiresAt = stored.expiresAt,
            machineId = machineId,
            displayMachineId = displayId
        )
    }

    fun activate(activationCode: String): Result<LicenseStatus> {
        val machineId = getMachineId()
        val verified = verifyActivationCode(machineId, activationCode)
            ?: return Result.failure(IllegalArgumentException("Kode aktivasi tidak valid untuk perangkat ini."))
        val (licenseType, expMs) = verified
        if (expMs <= System.currentTimeMillis()) {
            return Result.failure(IllegalArgumentException("Kode aktivasi sudah kadaluarsa. Hubungi pengembang untuk kode baru."))
        }
        val normalized = activationCode.replace("-", "").replace(" ", "").uppercase(Locale.US)
        val formatted = "${normalized.substring(0, 4)}-${normalized.substring(4, 8)}-${normalized.substring(8, 12)}-${normalized.substring(12, 16)}"
        val nowIso = Instant.now().toString()
        val expIso = Instant.ofEpochMilli(expMs).toString()
        val sig = sign(machineId, formatted, licenseType, nowIso, expIso)
        val stored = StoredLicenseData(machineId, formatted, licenseType, nowIso, expIso, sig)
        prefs.edit().putString(KEY_LICENSE_DATA, json.encodeToString(stored)).apply()
        return Result.success(checkStatus())
    }

    fun generateCode(targetMachineId: String, adminKey: String): Result<GeneratedLicenseResult> {
        if (adminKey != ADMIN_KEY_REF) {
            return Result.failure(IllegalArgumentException("Admin key tidak valid. Akses ditolak."))
        }
        if (!Regex("^[a-f0-9]{64}$", RegexOption.IGNORE_CASE).matches(targetMachineId)) {
            return Result.failure(IllegalArgumentException("Machine ID tidak valid. Harus 64 karakter hex. Diterima: ${targetMachineId.length} karakter."))
        }
        val normalizedId = targetMachineId.lowercase(Locale.US)
        val expMs = endOfDayMillis(30)
        val code = generateExpectedCode(normalizedId, "monthly", expMs)
        return Result.success(
            GeneratedLicenseResult(
                machineId = normalizedId,
                displayMachineId = getDisplayMachineId(normalizedId),
                activationCode = code,
                expiresAt = Instant.ofEpochMilli(expMs).toString(),
                daysRemaining = 30
            )
        )
    }
}
