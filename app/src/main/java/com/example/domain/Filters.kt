package com.example.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

data class CameraFilterDef(
    val id: String,
    val name: String,
    val matrix: FloatArray
)

object ArayFilters {
    private fun identity(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    val ALL: List<CameraFilterDef> = listOf(
        CameraFilterDef("original", "Original", identity()),
        CameraFilterDef(
            "purple-haze",
            "Purple Haze",
            floatArrayOf(
                1.08f, 0f, 0.25f, 0f, 14f,
                0f, 0.85f, 0.12f, 0f, -6f,
                0.22f, 0f, 1.32f, 0f, 22f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        CameraFilterDef(
            "vintage",
            "Vintage",
            floatArrayOf(
                0.92f, 0.35f, 0.1f, 0f, 12f,
                0.18f, 0.82f, 0.08f, 0f, 6f,
                0.08f, 0.22f, 0.62f, 0f, -4f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        CameraFilterDef(
            "noir",
            "Noir B&W",
            floatArrayOf(
                0.38f, 0.72f, 0.14f, 0f, -18f,
                0.38f, 0.72f, 0.14f, 0f, -18f,
                0.38f, 0.72f, 0.14f, 0f, -18f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        CameraFilterDef(
            "cool-blue",
            "Cool Blue",
            floatArrayOf(
                0.86f, 0f, 0.05f, 0f, -10f,
                0f, 1.0f, 0.12f, 0f, 0f,
                0.05f, 0.15f, 1.24f, 0f, 18f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        CameraFilterDef(
            "warm-sunset",
            "Warm Sunset",
            floatArrayOf(
                1.24f, 0.12f, 0f, 0f, 18f,
                0.08f, 1.02f, 0f, 0f, 4f,
                0f, 0f, 0.78f, 0f, -12f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        CameraFilterDef(
            "cinematic",
            "Cinematic",
            floatArrayOf(
                1.14f, 0f, 0f, 0f, -12f,
                0f, 1.10f, 0f, 0f, -10f,
                0f, 0f, 1.18f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        CameraFilterDef(
            "vintage-film",
            "Vintage Film",
            floatArrayOf(
                1.02f, 0.24f, 0.06f, 0f, 14f,
                0.12f, 0.92f, 0.05f, 0f, 10f,
                0.04f, 0.14f, 0.72f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            )
        ),
        CameraFilterDef(
            "neon-pulse",
            "Neon Pulse",
            floatArrayOf(
                1.30f, 0f, 0.30f, 0f, 8f,
                0f, 0.92f, 0.22f, 0f, -4f,
                0.28f, 0f, 1.38f, 0f, 20f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )

    fun findById(id: String): CameraFilterDef = ALL.firstOrNull { it.id == id } ?: ALL.first()

    fun applyToBitmap(src: Bitmap, filterId: String): Bitmap {
        if (filterId == "original") return src
        val def = findById(filterId)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(def.matrix))
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }
}
