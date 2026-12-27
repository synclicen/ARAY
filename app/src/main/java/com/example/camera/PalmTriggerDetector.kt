package com.example.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot

enum class PalmPhase {
    IDLE,
    LOADING,
    SEARCHING,
    DETECTED,
    CONFIRMED,
    COOLDOWN,
    ERROR
}

data class PalmUiState(
    val phase: PalmPhase = PalmPhase.IDLE,
    val extendedFingers: Int = 0,
    val holdProgress: Float = 0f,
    val message: String = "",
    val error: String? = null
)

/**
 * On-device MediaPipe HandLandmarker palm trigger ported from original ARAY v4.8.0 (palm-trigger.ts).
 *
 * Authentic photobooth flow:
 * 1. Guest shows an open palm (4+ fingers extended, or 3+ at very high sensitivity).
 * 2. Palm must stay visible for 500ms (debounce) to become CONFIRMED.
 * 3. Guest lowers/removes their hand from the frame -> onPalmTriggered fires to start countdown!
 * 4. 5-second cooldown prevents accidental re-triggers.
 *
 * Works smoothly with BOTH built-in CameraX frames AND Sony A7 USB/Wi-Fi Live View bitmaps.
 */
class PalmTriggerDetector(
    private val context: Context,
    private val onPalmTriggered: () -> Unit
) {
    companion object {
        private const val TAG = "PalmTrigger"
        private const val MODEL_ASSET_PATH = "hand_landmarker.task"
        private const val HAND_CONFIRM_SUSTAIN_MS = 500L
        private const val HAND_MISS_GRACE_DETECTED_MS = 260L
        private const val HAND_MISS_GRACE_CONFIRMED_MS = 180L
        private const val TRIGGER_COOLDOWN_MS = 5000L
        private const val MIN_ANALYSIS_INTERVAL_MS = 120L
        private const val MAX_INPUT_EDGE_PX = 320
    }

    private val _state = MutableStateFlow(PalmUiState())
    val state: StateFlow<PalmUiState> = _state.asStateFlow()

    @Volatile private var handLandmarker: HandLandmarker? = null
    @Volatile private var currentConfidence: Float = -1f
    @Volatile private var sensitivity: Float = 0.6f
    @Volatile private var isEnabled: Boolean = false
    @Volatile private var isReleased: Boolean = false

    private val isProcessing = AtomicBoolean(false)
    private val initLock = Any()

    private var lastAnalysisTimeMs: Long = 0L
    private var handVisibleSinceMs: Long = 0L
    private var lastHandSeenMs: Long = 0L
    private var isConfirmed: Boolean = false
    private var lastTriggerTimeMs: Long = 0L

    fun updateConfig(enabled: Boolean, sensitivityValue: Float) {
        val clamped = sensitivityValue.coerceIn(0.2f, 1.0f)
        val wasEnabled = isEnabled
        isEnabled = enabled
        sensitivity = clamped

        if (!enabled) {
            resetTrackingState(PalmPhase.IDLE, "")
            return
        }

        val targetConfidence = computeConfidence(clamped)
        if (!wasEnabled || handLandmarker == null || kotlin.math.abs(targetConfidence - currentConfidence) > 0.08f) {
            // Re-init on background call inside analyzeBitmap, or immediately show loading state
            if (handLandmarker == null) {
                _state.value = PalmUiState(
                    phase = PalmPhase.LOADING,
                    message = "Memuat deteksi tangan..."
                )
            } else if (_state.value.phase == PalmPhase.IDLE) {
                _state.value = PalmUiState(
                    phase = PalmPhase.SEARCHING,
                    message = "Angkat telapak tangan"
                )
            }
        }
    }

    /**
     * Reset tracking when returning from capture/review so the next guest gets a clean cycle.
     */
    fun resetCycle(keepCooldown: Boolean = false) {
        handVisibleSinceMs = 0L
        lastHandSeenMs = 0L
        isConfirmed = false
        if (!keepCooldown) {
            lastTriggerTimeMs = 0L
        }
        if (isEnabled && handLandmarker != null) {
            val now = SystemClock.elapsedRealtime()
            if (keepCooldown && lastTriggerTimeMs > 0L && now - lastTriggerTimeMs < TRIGGER_COOLDOWN_MS) {
                _state.value = PalmUiState(phase = PalmPhase.COOLDOWN, message = "Mulai!")
            } else {
                _state.value = PalmUiState(phase = PalmPhase.SEARCHING, message = "Angkat telapak tangan")
            }
        }
    }

    private fun resetTrackingState(phase: PalmPhase, message: String) {
        handVisibleSinceMs = 0L
        lastHandSeenMs = 0L
        isConfirmed = false
        _state.value = PalmUiState(phase = phase, message = message)
    }

    private fun computeConfidence(sens: Float): Float {
        // Higher sensitivity slider => lower confidence threshold => easier detection
        return (0.66f - sens * 0.36f).coerceIn(0.28f, 0.58f)
    }

    private fun requiredExtendedFingers(): Int {
        return if (sensitivity >= 0.85f) 3 else 4
    }

    private fun ensureInitialized(): HandLandmarker? {
        if (isReleased) return null
        val targetConfidence = computeConfidence(sensitivity)
        synchronized(initLock) {
            if (isReleased) return null
            val existing = handLandmarker
            if (existing != null && kotlin.math.abs(targetConfidence - currentConfidence) <= 0.08f) {
                return existing
            }
            // Safely close old detector before rebuilding with updated sensitivity
            if (existing != null) {
                runCatching { existing.close() }
                handLandmarker = null
            }
            _state.value = PalmUiState(
                phase = PalmPhase.LOADING,
                message = "Memuat deteksi tangan..."
            )
            return runCatching {
                val baseOptions = BaseOptions.builder()
                    .setDelegate(Delegate.CPU)
                    .setModelAssetPath(MODEL_ASSET_PATH)
                    .build()
                val options = HandLandmarker.HandLandmarkerOptions.builder()
                    .setBaseOptions(baseOptions)
                    .setRunningMode(RunningMode.IMAGE)
                    .setNumHands(1)
                    .setMinHandDetectionConfidence(targetConfidence)
                    .setMinHandPresenceConfidence(targetConfidence)
                    .setMinTrackingConfidence(targetConfidence)
                    .build()
                HandLandmarker.createFromOptions(context.applicationContext, options).also {
                    handLandmarker = it
                    currentConfidence = targetConfidence
                    _state.value = PalmUiState(
                        phase = PalmPhase.SEARCHING,
                        message = "Angkat telapak tangan"
                    )
                    Log.i(TAG, "MediaPipe HandLandmarker siap (confidence=$targetConfidence)")
                }
            }.onFailure { err ->
                Log.e(TAG, "Gagal memuat HandLandmarker: ${err.message}", err)
                _state.value = PalmUiState(
                    phase = PalmPhase.ERROR,
                    message = "Gagal memuat deteksi tangan",
                    error = err.message
                )
            }.getOrNull()
        }
    }

    /**
     * Analyzes a single frame on a background thread.
     * Caller owns [source]; this method NEVER recycles [source].
     */
    fun analyzeBitmap(source: Bitmap, rotationDegrees: Int = 0) {
        if (!isEnabled || isReleased || source.isRecycled) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastAnalysisTimeMs < MIN_ANALYSIS_INTERVAL_MS) return
        if (!isProcessing.compareAndSet(false, true)) return

        lastAnalysisTimeMs = now
        var working: Bitmap? = null
        var ownsWorking = false
        try {
            val detector = ensureInitialized() ?: return

            // Downscale & orient for fast, low-memory CPU inference
            val maxEdge = maxOf(source.width, source.height).coerceAtLeast(1)
            val scale = (MAX_INPUT_EDGE_PX.toFloat() / maxEdge).coerceAtMost(1f)
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                if (rotationDegrees != 0) postRotate(rotationDegrees.toFloat())
            }
            val transformed = if (scale < 1f || rotationDegrees != 0) {
                Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, false).also {
                    ownsWorking = true
                }
            } else {
                source
            }
            working = if (transformed.config != Bitmap.Config.ARGB_8888) {
                val converted = transformed.copy(Bitmap.Config.ARGB_8888, false)
                if (ownsWorking && transformed !== source) transformed.recycle()
                ownsWorking = true
                converted
            } else {
                transformed
            }

            val mpImage = BitmapImageBuilder(working).build()
            val result = detector.detect(mpImage)
            val hand = result.landmarks().firstOrNull()
            val extendedCount = if (hand != null && hand.size >= 21) countExtendedFingers(hand) else 0
            val isOpenPalm = extendedCount >= requiredExtendedFingers()

            handleDetectionResult(isOpenPalm, extendedCount, SystemClock.elapsedRealtime())
        } catch (e: Exception) {
            Log.w(TAG, "Frame analisis palm dilewati: ${e.message}")
        } finally {
            if (ownsWorking && working != null && working !== source && !working.isRecycled) {
                working.recycle()
            }
            isProcessing.set(false)
        }
    }

    private fun handleDetectionResult(openPalm: Boolean, extendedCount: Int, now: Long) {
        if (!isEnabled) return

        // Anti re-trigger cooldown
        if (lastTriggerTimeMs > 0L && now - lastTriggerTimeMs < TRIGGER_COOLDOWN_MS) {
            _state.value = PalmUiState(
                phase = PalmPhase.COOLDOWN,
                extendedFingers = extendedCount,
                holdProgress = 0f,
                message = "Mulai!"
            )
            return
        }

        if (openPalm) {
            lastHandSeenMs = now
            if (handVisibleSinceMs == 0L) {
                handVisibleSinceMs = now
                isConfirmed = false
                _state.value = PalmUiState(
                    phase = PalmPhase.DETECTED,
                    extendedFingers = extendedCount,
                    holdProgress = 0.05f,
                    message = "Tahan telapak tangan..."
                )
            } else {
                val heldMs = now - handVisibleSinceMs
                val progress = (heldMs.toFloat() / HAND_CONFIRM_SUSTAIN_MS).coerceIn(0f, 1f)
                if (!isConfirmed && heldMs >= HAND_CONFIRM_SUSTAIN_MS) {
                    isConfirmed = true
                    _state.value = PalmUiState(
                        phase = PalmPhase.CONFIRMED,
                        extendedFingers = extendedCount,
                        holdProgress = 1f,
                        message = "Siap ✓ · Turunkan tangan"
                    )
                    Log.i(TAG, "Telapak tangan terkonfirmasi ($extendedCount/5 jari)")
                } else if (isConfirmed) {
                    _state.value = PalmUiState(
                        phase = PalmPhase.CONFIRMED,
                        extendedFingers = extendedCount,
                        holdProgress = 1f,
                        message = "Siap ✓ · Turunkan tangan"
                    )
                } else {
                    _state.value = PalmUiState(
                        phase = PalmPhase.DETECTED,
                        extendedFingers = extendedCount,
                        holdProgress = progress,
                        message = "Tahan telapak tangan..."
                    )
                }
            }
        } else {
            val missedForMs = if (lastHandSeenMs > 0L) now - lastHandSeenMs else Long.MAX_VALUE
            if (isConfirmed) {
                if (missedForMs >= HAND_MISS_GRACE_CONFIRMED_MS) {
                    // Confirmed open palm left frame -> TRIGGER!
                    isConfirmed = false
                    handVisibleSinceMs = 0L
                    lastHandSeenMs = 0L
                    lastTriggerTimeMs = now
                    _state.value = PalmUiState(
                        phase = PalmPhase.COOLDOWN,
                        extendedFingers = 0,
                        holdProgress = 0f,
                        message = "Mulai!"
                    )
                    Log.i(TAG, "Telapak tangan diturunkan -> mulai countdown booth!")
                    onPalmTriggered()
                }
            } else if (handVisibleSinceMs > 0L) {
                if (missedForMs >= HAND_MISS_GRACE_DETECTED_MS) {
                    handVisibleSinceMs = 0L
                    lastHandSeenMs = 0L
                    _state.value = PalmUiState(
                        phase = PalmPhase.SEARCHING,
                        extendedFingers = extendedCount,
                        holdProgress = 0f,
                        message = "Angkat telapak tangan"
                    )
                }
            } else {
                _state.value = PalmUiState(
                    phase = PalmPhase.SEARCHING,
                    extendedFingers = extendedCount,
                    holdProgress = 0f,
                    message = "Angkat telapak tangan"
                )
            }
        }
    }

    /**
     * Port of original ARAY v3.3 getFingerStatus():
     * - Index/middle/ring/pinky extended if TIP is farther from wrist than PIP joint.
     * - Thumb extended if thumb TIP (4) is farther from pinky MCP (17) than thumb MCP (2).
     */
    private fun countExtendedFingers(landmarks: List<NormalizedLandmark>): Int {
        val wrist = landmarks[0]
        fun dist(a: NormalizedLandmark, b: NormalizedLandmark): Double =
            hypot((a.x() - b.x()).toDouble(), (a.y() - b.y()).toDouble())

        fun isExtended(pipIdx: Int, tipIdx: Int): Boolean =
            dist(landmarks[tipIdx], wrist) > dist(landmarks[pipIdx], wrist)

        var count = 0
        if (dist(landmarks[4], landmarks[17]) > dist(landmarks[2], landmarks[17])) count++
        if (isExtended(6, 8)) count++
        if (isExtended(10, 12)) count++
        if (isExtended(14, 16)) count++
        if (isExtended(18, 20)) count++
        return count
    }

    fun release() {
        isReleased = true
        isEnabled = false
        synchronized(initLock) {
            runCatching { handLandmarker?.close() }
            handLandmarker = null
        }
    }
}
