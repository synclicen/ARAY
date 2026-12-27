package com.example.domain

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.example.data.db.CustomTemplateEntity
import com.example.data.model.DetectedSlot
import com.example.data.model.TemplateSlot
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

data class ArayTemplateDef(
    val id: String,
    val name: String,
    val description: String,
    val variant: String, // purple | gold | silver
    val shotCount: Int,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val slots: List<TemplateSlot>,
    val bgColorHex: String,
    val frameColorHex: String,
    val accentColorHex: String,
    val titleText: String? = null,
    val subtitleText: String? = null
)

object ArayTemplates {
    val BUILT_IN: List<ArayTemplateDef> = listOf(
        // 1 PHOTO
        ArayTemplateDef(
            id = "single-photo",
            name = "Single Photo",
            description = "One large photo with ARAY border",
            variant = "purple",
            shotCount = 1,
            canvasWidth = 1200,
            canvasHeight = 1800,
            slots = listOf(TemplateSlot(8f, 8f, 84f, 78f)),
            bgColorHex = "#1A1330",
            frameColorHex = "#7B61A8",
            accentColorHex = "#D4AF37",
            titleText = "ARAY",
            subtitleText = "Are you Ready? and....Yapping!"
        ),
        // 2 PHOTOS
        ArayTemplateDef(
            id = "duo-vertical",
            name = "Duo Vertical (2 photos)",
            description = "2 shots stacked vertically, purple frame",
            variant = "purple",
            shotCount = 2,
            canvasWidth = 600,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 8f, 90f, 38f),
                TemplateSlot(5f, 50f, 90f, 38f)
            ),
            bgColorHex = "#1A1330",
            frameColorHex = "#C0C0C8",
            accentColorHex = "#D4AF37",
            titleText = "ARAY",
            subtitleText = "Are you Ready? and....Yapping!"
        ),
        ArayTemplateDef(
            id = "duo-horizontal",
            name = "Duo Horizontal (2 photos)",
            description = "2 photos side by side, silver frame",
            variant = "silver",
            shotCount = 2,
            canvasWidth = 1800,
            canvasHeight = 900,
            slots = listOf(
                TemplateSlot(3f, 10f, 45f, 75f),
                TemplateSlot(52f, 10f, 45f, 75f)
            ),
            bgColorHex = "#241A40",
            frameColorHex = "#C0C0C8",
            accentColorHex = "#7B61A8",
            titleText = "ARAY"
        ),
        ArayTemplateDef(
            id = "duo-split",
            name = "Duo Split (2 photos)",
            description = "Top-bottom split with gold divider",
            variant = "gold",
            shotCount = 2,
            canvasWidth = 1200,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 5f, 90f, 42f),
                TemplateSlot(5f, 52f, 90f, 42f)
            ),
            bgColorHex = "#0F0B1A",
            frameColorHex = "#D4AF37",
            accentColorHex = "#D4AF37",
            titleText = "ARAY",
            subtitleText = "Yap. Snap. Repeat."
        ),
        // 3 PHOTOS
        ArayTemplateDef(
            id = "silver-triple",
            name = "Triple Horizontal (3 photos)",
            description = "3 shots horizontal, silver metallic frame",
            variant = "silver",
            shotCount = 3,
            canvasWidth = 1800,
            canvasHeight = 600,
            slots = listOf(
                TemplateSlot(3f, 10f, 30f, 75f),
                TemplateSlot(35f, 10f, 30f, 75f),
                TemplateSlot(67f, 10f, 30f, 75f)
            ),
            bgColorHex = "#241A40",
            frameColorHex = "#C0C0C8",
            accentColorHex = "#7B61A8",
            titleText = "ARAY"
        ),
        ArayTemplateDef(
            id = "triple-vertical",
            name = "Triple Vertical (3 photos)",
            description = "3 shots stacked vertically, purple frame",
            variant = "purple",
            shotCount = 3,
            canvasWidth = 600,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 6f, 90f, 26f),
                TemplateSlot(5f, 36f, 90f, 26f),
                TemplateSlot(5f, 66f, 90f, 26f)
            ),
            bgColorHex = "#1A1330",
            frameColorHex = "#7B61A8",
            accentColorHex = "#D4AF37",
            titleText = "ARAY",
            subtitleText = "Are you Ready? and....Yapping!"
        ),
        ArayTemplateDef(
            id = "triple-lifestyle",
            name = "Triple Lifestyle (3 photos)",
            description = "1 big + 2 small, lifestyle collage style",
            variant = "gold",
            shotCount = 3,
            canvasWidth = 1200,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 5f, 90f, 50f),
                TemplateSlot(5f, 58f, 43f, 35f),
                TemplateSlot(52f, 58f, 43f, 35f)
            ),
            bgColorHex = "#0F0B1A",
            frameColorHex = "#D4AF37",
            accentColorHex = "#7B61A8",
            titleText = "ARAY",
            subtitleText = "Yap. Snap. Repeat."
        ),
        // 4 PHOTOS
        ArayTemplateDef(
            id = "classic-strip-4",
            name = "Classic Strip (4 photos)",
            description = "Vertical photo strip — 4 shots stacked, purple frame",
            variant = "purple",
            shotCount = 4,
            canvasWidth = 600,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 8f, 90f, 20f),
                TemplateSlot(5f, 31f, 90f, 20f),
                TemplateSlot(5f, 54f, 90f, 20f),
                TemplateSlot(5f, 77f, 90f, 20f)
            ),
            bgColorHex = "#1A1330",
            frameColorHex = "#C0C0C8",
            accentColorHex = "#D4AF37",
            titleText = "ARAY",
            subtitleText = "Are you Ready? and....Yapping!"
        ),
        ArayTemplateDef(
            id = "gold-grid-4",
            name = "Gold Grid (2x2)",
            description = "2x2 grid — 4 shots, gold accents on dark purple",
            variant = "gold",
            shotCount = 4,
            canvasWidth = 1200,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 8f, 42f, 38f),
                TemplateSlot(53f, 8f, 42f, 38f),
                TemplateSlot(5f, 50f, 42f, 38f),
                TemplateSlot(53f, 50f, 42f, 38f)
            ),
            bgColorHex = "#0F0B1A",
            frameColorHex = "#D4AF37",
            accentColorHex = "#D4AF37",
            titleText = "ARAY",
            subtitleText = "Yap. Snap. Repeat."
        ),
        ArayTemplateDef(
            id = "four-horizontal",
            name = "Four Horizontal (4 photos)",
            description = "4 shots in a row, silver frame",
            variant = "silver",
            shotCount = 4,
            canvasWidth = 2400,
            canvasHeight = 600,
            slots = listOf(
                TemplateSlot(2f, 10f, 23f, 75f),
                TemplateSlot(26f, 10f, 23f, 75f),
                TemplateSlot(50f, 10f, 23f, 75f),
                TemplateSlot(74f, 10f, 23f, 75f)
            ),
            bgColorHex = "#241A40",
            frameColorHex = "#C0C0C8",
            accentColorHex = "#7B61A8",
            titleText = "ARAY"
        ),
        ArayTemplateDef(
            id = "four-collage",
            name = "Four Collage (4 photos)",
            description = "1 big + 3 small, magazine collage style",
            variant = "purple",
            shotCount = 4,
            canvasWidth = 1200,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 5f, 90f, 45f),
                TemplateSlot(5f, 53f, 28f, 38f),
                TemplateSlot(36f, 53f, 28f, 38f),
                TemplateSlot(67f, 53f, 28f, 38f)
            ),
            bgColorHex = "#1A1330",
            frameColorHex = "#7B61A8",
            accentColorHex = "#D4AF37",
            titleText = "ARAY",
            subtitleText = "Are you Ready? and....Yapping!"
        ),
        // 5 PHOTOS
        ArayTemplateDef(
            id = "five-strip",
            name = "Five Strip (5 photos)",
            description = "5 shots vertical strip, gold frame",
            variant = "gold",
            shotCount = 5,
            canvasWidth = 600,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 5f, 90f, 16f),
                TemplateSlot(5f, 23f, 90f, 16f),
                TemplateSlot(5f, 41f, 90f, 16f),
                TemplateSlot(5f, 59f, 90f, 16f),
                TemplateSlot(5f, 77f, 90f, 16f)
            ),
            bgColorHex = "#0F0B1A",
            frameColorHex = "#D4AF37",
            accentColorHex = "#7B61A8",
            titleText = "ARAY",
            subtitleText = "Yap. Snap. Repeat."
        ),
        ArayTemplateDef(
            id = "five-collage",
            name = "Five Collage (5 photos)",
            description = "1 big + 4 small, premium collage",
            variant = "silver",
            shotCount = 5,
            canvasWidth = 1200,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 5f, 90f, 40f),
                TemplateSlot(5f, 48f, 43f, 22f),
                TemplateSlot(52f, 48f, 43f, 22f),
                TemplateSlot(5f, 73f, 43f, 22f),
                TemplateSlot(52f, 73f, 43f, 22f)
            ),
            bgColorHex = "#241A40",
            frameColorHex = "#C0C0C8",
            accentColorHex = "#D4AF37",
            titleText = "ARAY"
        ),
        // 6 PHOTOS
        ArayTemplateDef(
            id = "six-grid",
            name = "Six Grid (2x3)",
            description = "2 columns x 3 rows grid, purple frame",
            variant = "purple",
            shotCount = 6,
            canvasWidth = 1200,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 5f, 42f, 27f),
                TemplateSlot(53f, 5f, 42f, 27f),
                TemplateSlot(5f, 35f, 42f, 27f),
                TemplateSlot(53f, 35f, 42f, 27f),
                TemplateSlot(5f, 65f, 42f, 27f),
                TemplateSlot(53f, 65f, 42f, 27f)
            ),
            bgColorHex = "#1A1330",
            frameColorHex = "#7B61A8",
            accentColorHex = "#D4AF37",
            titleText = "ARAY",
            subtitleText = "Are you Ready? and....Yapping!"
        ),
        ArayTemplateDef(
            id = "six-strip",
            name = "Six Strip (6 photos)",
            description = "6 shots vertical strip, silver frame",
            variant = "silver",
            shotCount = 6,
            canvasWidth = 600,
            canvasHeight = 1800,
            slots = listOf(
                TemplateSlot(5f, 4f, 90f, 14f),
                TemplateSlot(5f, 19f, 90f, 14f),
                TemplateSlot(5f, 34f, 90f, 14f),
                TemplateSlot(5f, 49f, 90f, 14f),
                TemplateSlot(5f, 64f, 90f, 14f),
                TemplateSlot(5f, 79f, 90f, 14f)
            ),
            bgColorHex = "#241A40",
            frameColorHex = "#C0C0C8",
            accentColorHex = "#7B61A8",
            titleText = "ARAY"
        )
    )

    fun findById(id: String): ArayTemplateDef? = BUILT_IN.firstOrNull { it.id == id }

    fun getAspectDims(aspectRatio: String): Pair<Int, Int> = when (aspectRatio) {
        "1:1" -> 1080 to 1080
        "4:3" -> 1440 to 1080
        "16:9" -> 1920 to 1080
        else -> 1080 to 1920
    }

    fun compositeBuiltIn(
        template: ArayTemplateDef,
        photos: List<Bitmap>,
        aspectRatio: String?,
        fitMode: String
    ): Bitmap {
        val (w, h) = if (aspectRatio != null) getAspectDims(aspectRatio) else template.canvasWidth to template.canvasHeight
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        canvas.drawColor(Color.parseColor(template.bgColorHex))

        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(template.frameColorHex)
            style = Paint.Style.STROKE
            strokeWidth = 8f
        }
        canvas.drawRect(20f, 20f, w - 20f, h - 20f, framePaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(template.accentColorHex)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRect(28f, 28f, w - 28f, h - 28f, accentPaint)

        val slotBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(template.frameColorHex)
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val blackBg = Paint().apply { color = Color.BLACK }

        for (i in template.slots.indices) {
            if (i >= photos.size) break
            val slot = template.slots[i]
            val sx = (slot.x / 100f) * w
            val sy = (slot.y / 100f) * h
            val sw = (slot.width / 100f) * w
            val sh = (slot.height / 100f) * h
            val dst = RectF(sx, sy, sx + sw, sy + sh)

            canvas.drawRect(dst, blackBg)
            drawPhotoInRect(canvas, photos[i], dst, fitMode == "fill")
            canvas.drawRect(dst, slotBorderPaint)
        }

        template.titleText?.let { title ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(template.accentColorHex)
                textSize = (w * 0.045f).coerceIn(32f, 64f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(title, w / 2f, h - 68f, p)
        }
        template.subtitleText?.let { sub ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(template.frameColorHex)
                textSize = (w * 0.019f).coerceIn(16f, 28f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            }
            canvas.drawText(sub, w / 2f, h - 32f, p)
        }

        return out
    }

    fun compositeCustom(
        custom: CustomTemplateEntity,
        photos: List<Bitmap>,
        fitMode: String
    ): Bitmap? {
        val frameBmp = BitmapFactory.decodeFile(custom.framePath) ?: return null
        val w = frameBmp.width.coerceAtLeast(1)
        val h = frameBmp.height.coerceAtLeast(1)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val minArea = maxOf(1000, (w * h * 0.005f).toInt())
        val detected = detectHolesFromAlpha(frameBmp, 128, minArea)
        val slots = if (detected.isNotEmpty()) {
            detected
        } else {
            val fallback = findById(custom.layoutId) ?: BUILT_IN.first()
            fallback.slots.map { s ->
                val sx = (s.x / 100f) * w
                val sy = (s.y / 100f) * h
                val sw = (s.width / 100f) * w
                val sh = (s.height / 100f) * h
                DetectedSlot(sx.toInt(), sy.toInt(), sw.toInt(), sh.toInt(), sx + sw / 2f, sy + sh / 2f, 0f, sw, sh)
            }
        }

        canvas.drawColor(Color.BLACK)
        for (i in slots.indices) {
            if (i >= photos.size) break
            val slot = slots[i]
            canvas.save()
            canvas.translate(slot.cx, slot.cy)
            if (slot.angleRad != 0f) {
                canvas.rotate(Math.toDegrees(slot.angleRad.toDouble()).toFloat())
            }
            val dst = RectF(-slot.rw / 2f, -slot.rh / 2f, slot.rw / 2f, slot.rh / 2f)
            drawPhotoInRect(canvas, photos[i], dst, fitMode == "fill")
            canvas.restore()
        }

        canvas.drawBitmap(frameBmp, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        frameBmp.recycle()
        return out
    }

    private fun drawPhotoInRect(canvas: Canvas, img: Bitmap, dst: RectF, cover: Boolean) {
        val imgRatio = img.width.toFloat() / img.height.coerceAtLeast(1)
        val slotRatio = dst.width() / dst.height().coerceAtLeast(1f)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        if (cover) {
            val src = if (imgRatio > slotRatio) {
                val sw = (img.height * slotRatio).toInt()
                val sx = (img.width - sw) / 2
                Rect(sx, 0, sx + sw, img.height)
            } else {
                val sh = (img.width / slotRatio).toInt()
                val sy = (img.height - sh) / 2
                Rect(0, sy, img.width, sy + sh)
            }
            canvas.drawBitmap(img, src, dst, paint)
        } else {
            val target = RectF(dst)
            if (imgRatio > slotRatio) {
                val drawH = dst.width() / imgRatio
                val top = dst.top + (dst.height() - drawH) / 2f
                target.set(dst.left, top, dst.right, top + drawH)
            } else {
                val drawW = dst.height() * imgRatio
                val left = dst.left + (dst.width() - drawW) / 2f
                target.set(left, dst.top, left + drawW, dst.bottom)
            }
            canvas.drawBitmap(img, null, target, paint)
        }
    }

    /**
     * Connected-component alpha hole detector with image-moment rotation angle.
     * Downscales internally when large so detection runs in milliseconds on mobile.
     */
    fun detectHolesFromAlpha(src: Bitmap, alphaThreshold: Int = 128, minArea: Int = 1000): List<DetectedSlot> {
        val maxDim = 360
        val scale = (maxDim.toFloat() / maxOf(src.width, src.height).coerceAtLeast(1)).coerceAtMost(1f)
        val w = (src.width * scale).toInt().coerceAtLeast(1)
        val h = (src.height * scale).toInt().coerceAtLeast(1)
        val bmp = if (scale < 1f) Bitmap.createScaledBitmap(src, w, h, false) else src
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        if (bmp !== src) bmp.recycle()

        val scaledMinArea = maxOf(100, (minArea * scale * scale).toInt())
        val labels = IntArray(w * h)
        val holes = mutableListOf<HoleStats>()
        val labelToIdx = HashMap<Int, Int>()
        var nextLabel = 1
        val stack = IntArray(w * h)

        for (seed in 0 until w * h) {
            if (Color.alpha(pixels[seed]) >= alphaThreshold || labels[seed] != 0) continue
            val lbl = nextLabel++
            var sp = 0
            stack[sp++] = seed
            labels[seed] = lbl
            val st = HoleStats(lbl, w, h, 0, 0)
            while (sp > 0) {
                val idx = stack[--sp]
                val x = idx % w
                val y = idx / w
                st.area++
                st.sumX += x.toDouble()
                st.sumY += y.toDouble()
                st.sumXX += (x.toDouble() * x)
                st.sumYY += (y.toDouble() * y)
                st.sumXY += (x.toDouble() * y)
                if (x < st.minX) st.minX = x
                if (y < st.minY) st.minY = y
                if (x > st.maxX) st.maxX = x
                if (y > st.maxY) st.maxY = y
                if (x > 0 && labels[idx - 1] == 0 && Color.alpha(pixels[idx - 1]) < alphaThreshold) {
                    labels[idx - 1] = lbl; stack[sp++] = idx - 1
                }
                if (x < w - 1 && labels[idx + 1] == 0 && Color.alpha(pixels[idx + 1]) < alphaThreshold) {
                    labels[idx + 1] = lbl; stack[sp++] = idx + 1
                }
                if (y > 0 && labels[idx - w] == 0 && Color.alpha(pixels[idx - w]) < alphaThreshold) {
                    labels[idx - w] = lbl; stack[sp++] = idx - w
                }
                if (y < h - 1 && labels[idx + w] == 0 && Color.alpha(pixels[idx + w]) < alphaThreshold) {
                    labels[idx + w] = lbl; stack[sp++] = idx + w
                }
            }
            if (st.area >= scaledMinArea) {
                labelToIdx[lbl] = holes.size
                holes.add(st)
            }
        }

        if (holes.isEmpty()) return emptyList()

        for (st in holes) {
            st.cx = st.sumX / st.area
            st.cy = st.sumY / st.area
            val mu20 = st.sumXX / st.area - st.cx * st.cx
            val mu02 = st.sumYY / st.area - st.cy * st.cy
            val mu11 = st.sumXY / st.area - st.cx * st.cy
            st.theta = 0.5 * atan2(2.0 * mu11, mu20 - mu02)
        }

        for (i in 0 until w * h) {
            val lbl = labels[i]
            if (lbl == 0) continue
            val hIdx = labelToIdx[lbl] ?: continue
            val st = holes[hIdx]
            val dx = (i % w) - st.cx
            val dy = (i / w) - st.cy
            val c = cos(-st.theta)
            val s = sin(-st.theta)
            val xr = dx * c + dy * s
            val yr = -dx * s + dy * c
            if (xr < st.minXR) st.minXR = xr
            if (xr > st.maxXR) st.maxXR = xr
            if (yr < st.minYR) st.minYR = yr
            if (yr > st.maxYR) st.maxYR = yr
        }

        val inv = 1f / scale
        val result = holes.map { st ->
            DetectedSlot(
                x = (st.minX * inv).toInt(),
                y = (st.minY * inv).toInt(),
                w = ((st.maxX - st.minX + 1) * inv).toInt(),
                h = ((st.maxY - st.minY + 1) * inv).toInt(),
                cx = (st.cx * inv).toFloat(),
                cy = (st.cy * inv).toFloat(),
                angleRad = st.theta.toFloat(),
                rw = ceil((st.maxXR - st.minXR + 1) * inv).toFloat(),
                rh = ceil((st.maxYR - st.minYR + 1) * inv).toFloat()
            )
        }.toMutableList()

        val avgH = result.map { it.h }.average().toFloat()
        val rowTol = maxOf(8f, avgH / 3f)
        result.sortWith(compareBy({ (it.y / rowTol).toInt() }, { it.x }))
        return result
    }

    private class HoleStats(
        val label: Int,
        var minX: Int,
        var minY: Int,
        var maxX: Int,
        var maxY: Int
    ) {
        var area = 0
        var sumX = 0.0
        var sumY = 0.0
        var sumXX = 0.0
        var sumYY = 0.0
        var sumXY = 0.0
        var cx = 0.0
        var cy = 0.0
        var theta = 0.0
        var minXR = Double.POSITIVE_INFINITY
        var maxXR = Double.NEGATIVE_INFINITY
        var minYR = Double.POSITIVE_INFINITY
        var maxYR = Double.NEGATIVE_INFINITY
    }
}
