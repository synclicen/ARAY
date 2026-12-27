package com.example.data.storage

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.data.model.AraySettings
import com.example.data.model.StorageInfo
import com.example.data.model.UsbCameraInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class LocalStorageManager(private val context: Context) {

    private val safSubFolderCache = ConcurrentHashMap<String, Uri>()

    fun hasSufficientFreeSpace(storagePath: String, minBytes: Long = 50L * 1024 * 1024): Boolean {
        return runCatching {
            val dir = getRootDir(storagePath)
            val stat = StatFs(dir.absolutePath)
            stat.availableBlocksLong * stat.blockSizeLong >= minBytes
        }.getOrDefault(true)
    }

    fun cleanupTempFiles(storagePath: String): Int {
        return runCatching {
            val root = File(getRootDir(storagePath), "Events")
            if (!root.exists()) return@runCatching 0
            var removed = 0
            root.walkTopDown().forEach { file ->
                if (file.isFile && (file.name.endsWith(".tmp") || (file.length() == 0L && (file.extension.equals("jpg", true) || file.extension.equals("mp4", true))))) {
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        removed++
                    }
                }
            }
            removed
        }.getOrDefault(0)
    }

    fun invalidateSafFolderCache(treeUriString: String? = null) {
        if (treeUriString == null) {
            safSubFolderCache.clear()
        } else {
            val prefix = "$treeUriString|"
            safSubFolderCache.keys.removeAll { it.startsWith(prefix) }
        }
    }

    private fun writeBytesAtomically(destFile: File, writeBlock: (FileOutputStream) -> Unit) {
        destFile.parentFile?.mkdirs()
        val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
        try {
            FileOutputStream(tmpFile).use { out ->
                writeBlock(out)
                out.flush()
                runCatching { out.fd.sync() }
            }
            if (!tmpFile.exists() || tmpFile.length() == 0L) {
                throw IllegalStateException("Temp file is empty: ${tmpFile.name}")
            }
            if (destFile.exists() && !destFile.delete()) {
                // On some filesystems renameTo overwrites even if delete isn't needed
            }
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            if (!destFile.exists() || destFile.length() == 0L) {
                throw IllegalStateException("Saved file is empty after commit: ${destFile.name}")
            }
        } catch (e: Exception) {
            runCatching { tmpFile.delete() }
            throw e
        }
    }

    fun getRootDir(storagePath: String): File {
        val dir = if (storagePath.isNotBlank()) File(storagePath) else {
            File(context.getExternalFilesDir(null) ?: context.filesDir, "ARAY")
        }
        listOf("Events", "Templates", "Backgrounds", "Exports").forEach { sub ->
            File(dir, sub).mkdirs()
        }
        return dir
    }

    fun buildEventFolderName(eventName: String, fallbackCode: String): String {
        val cleaned = eventName.trim()
            .replace(Regex("""[^A-Za-z0-9\s_-]"""), "")
            .replace(Regex("""[\s_-]+"""), "_")
            .trim('_')
            .take(48)
        return cleaned.ifBlank { fallbackCode }
    }

    fun ensureEventFolders(
        storagePath: String,
        eventCode: String,
        eventName: String? = null,
        existingEventPath: String? = null
    ): File {
        val candidateDir = if (!existingEventPath.isNullOrBlank()) {
            File(existingEventPath)
        } else {
            null
        }
        val eventDir = if (candidateDir != null && (candidateDir.mkdirs() || candidateDir.exists()) && candidateDir.canWrite()) {
            candidateDir
        } else {
            val eventsRoot = File(getRootDir(storagePath), "Events")
            val baseName = if (!eventName.isNullOrBlank()) buildEventFolderName(eventName, eventCode) else eventCode
            val candidate = File(eventsRoot, baseName)
            if (candidate.exists() && eventName != null && candidate.absolutePath != existingEventPath) {
                File(eventsRoot, "${baseName}_${eventCode.takeLast(4)}")
            } else {
                candidate
            }
        }
        listOf(
            "Photos/Original",
            "Photos/Edited",
            "Photos/Prints",
            "Photos/Thumbnails",
            "Videos/Original",
            "Videos/Edited",
            "GIF",
            "Boomerang",
            "360",
            "Metadata"
        ).forEach { File(eventDir, it).mkdirs() }
        return eventDir
    }

    fun writeEventMetadata(
        eventDir: File,
        code: String,
        name: String,
        client: String?,
        venue: String?,
        eventDate: String?,
        operator: String?,
        status: String,
        createdAt: String,
        localFolderLabel: String? = null,
        driveFolderLabel: String? = null
    ) {
        runCatching {
            val metaDir = File(eventDir, "Metadata").apply { mkdirs() }
            val json = org.json.JSONObject().apply {
                put("code", code)
                put("name", name)
                put("client", client ?: "")
                put("venue", venue ?: "")
                put("eventDate", eventDate ?: "")
                put("operator", operator ?: "")
                put("status", status)
                put("folderName", eventDir.name)
                put("localFolderLabel", localFolderLabel ?: "")
                put("driveFolderLabel", driveFolderLabel ?: "")
                put("createdAt", createdAt)
            }
            val destFile = File(metaDir, "event.json")
            writeBytesAtomically(destFile) { out ->
                out.write(json.toString(2).toByteArray(Charsets.UTF_8))
            }
        }
    }

    private fun resolveOrCreateSafSubFolder(treeUriString: String, subFolderName: String): DocumentFile {
        val cacheKey = "$treeUriString|$subFolderName"
        safSubFolderCache[cacheKey]?.let { cachedUri ->
            val cached = runCatching { DocumentFile.fromTreeUri(context, cachedUri) ?: DocumentFile.fromSingleUri(context, cachedUri) }.getOrNull()
            if (cached != null && cached.exists() && cached.isDirectory && cached.canWrite()) {
                return cached
            }
            safSubFolderCache.remove(cacheKey)
        }
        val treeUri = Uri.parse(treeUriString)
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IllegalStateException("Cannot access selected backup folder.")
        val targetDir = rootDoc.findFile(subFolderName)?.takeIf { it.isDirectory }
            ?: rootDoc.createDirectory(subFolderName)
            ?: throw IllegalStateException("Could not create event folder in backup storage.")
        safSubFolderCache[cacheKey] = targetDir.uri
        return targetDir
    }

    suspend fun ensureSafEventFolder(treeUriString: String, eventFolderName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                resolveOrCreateSafSubFolder(treeUriString, eventFolderName).uri.toString()
            }
        }

    fun extractEventFolderNameFromPath(path: String): String {
        val normalized = path.replace('\\', '/')
        val marker = "/Events/"
        val idx = normalized.indexOf(marker)
        if (idx >= 0) {
            val after = normalized.substring(idx + marker.length)
            val folder = after.substringBefore('/').trim()
            if (folder.isNotBlank()) return folder
        }
        return "ARAY_Backup"
    }

    fun getStorageInfo(storagePath: String): StorageInfo {
        val dir = getRootDir(storagePath)
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            val total = stat.blockCountLong * stat.blockSizeLong
            val free = stat.availableBlocksLong * stat.blockSizeLong
            val used = (total - free).coerceAtLeast(0L)
            val usedPct = if (total > 0L) (used.toFloat() / total.toFloat()) * 100f else 0f
            val freeGb = free / (1024.0 * 1024.0 * 1024.0)
            StorageInfo(
                path = dir.absolutePath,
                totalBytes = total,
                usedBytes = used,
                freeBytes = free,
                usedPercent = usedPct,
                warning = freeGb < 10.0 && freeGb >= 2.0,
                critical = freeGb < 2.0
            )
        }.getOrDefault(StorageInfo(path = dir.absolutePath))
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(8192)
            var read = input.read(buf)
            while (read > 0) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun saveBitmapWithThumbnail(
        bitmap: Bitmap,
        destFile: File,
        thumbFile: File,
        jpegQuality: Int
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        require(!bitmap.isRecycled) { "Cannot save a recycled bitmap." }
        destFile.parentFile?.mkdirs()
        thumbFile.parentFile?.mkdirs()
        writeBytesAtomically(destFile) { out ->
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(50, 100), out)
            if (!ok) {
                throw IllegalStateException("Failed to compress image to ${destFile.name}")
            }
        }
        val maxThumb = 480
        val scale = (maxThumb.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)).coerceAtMost(1f)
        val thumbW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val thumbH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val thumb = Bitmap.createScaledBitmap(bitmap, thumbW, thumbH, true)
        runCatching {
            writeBytesAtomically(thumbFile) { out ->
                thumb.compress(Bitmap.CompressFormat.JPEG, 78, out)
            }
        }
        if (thumb !== bitmap) thumb.recycle()
        val checksum = computeSha256(destFile)
        destFile.absolutePath to checksum
    }

    /**
     * Copies a saved photo into Android's public MediaStore folder (Pictures/ARAY/{eventFolderName}/...)
     * with zero extra storage permissions on Android 10+ (API 29+), making captures immediately visible
     * in the device Gallery and File Manager.
     */
    suspend fun saveImageToPublicGallery(
        sourceFile: File,
        eventFolderName: String,
        subFolder: String? = null,
        displayName: String = sourceFile.name,
        replaceExisting: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                throw IllegalStateException("Source photo is missing or empty.")
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return@runCatching sourceFile.absolutePath
            }
            val safeFolder = buildEventFolderName(eventFolderName, "ARAY_Event")
            val relativePath = buildString {
                append(Environment.DIRECTORY_PICTURES)
                append("/ARAY/")
                append(safeFolder)
                if (!subFolder.isNullOrBlank()) {
                    append("/")
                    append(subFolder.trim('/'))
                }
            }
            val mime = when (sourceFile.extension.lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            val resolver = context.contentResolver
            if (replaceExisting) {
                runCatching {
                    val sel = "${MediaStore.Images.Media.DISPLAY_NAME}=? AND ${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
                    resolver.delete(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, sel, arrayOf(displayName, "$relativePath%"))
                }
            }
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore image entry.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                    out.flush()
                } ?: throw IllegalStateException("Could not open MediaStore image output stream.")
                val done = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            uri.toString()
        }
    }

    /**
     * Copies a recorded video into Android's public MediaStore folder (Movies/ARAY/{eventFolderName}/)
     * with zero extra storage permissions on Android 10+ (API 29+).
     */
    suspend fun saveVideoToPublicGallery(
        sourceFile: File,
        eventFolderName: String,
        displayName: String = sourceFile.name
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                throw IllegalStateException("Source video is missing or empty.")
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return@runCatching sourceFile.absolutePath
            }
            val safeFolder = buildEventFolderName(eventFolderName, "ARAY_Event")
            val relativePath = "${Environment.DIRECTORY_MOVIES}/ARAY/$safeFolder"
            val mime = when (sourceFile.extension.lowercase()) {
                "webm" -> "video/webm"
                else -> "video/mp4"
            }
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, mime)
                put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create MediaStore video entry.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out)
                    }
                    out.flush()
                } ?: throw IllegalStateException("Could not open MediaStore video output stream.")
                val done = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
            uri.toString()
        }
    }

    suspend fun backupFileToSafFolder(
        localFile: File,
        treeUriString: String,
        subFolderName: String,
        replaceExisting: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!localFile.exists() || localFile.length() == 0L) {
                throw IllegalStateException("Local file missing or empty: ${localFile.name}")
            }
            val targetDir = runCatching {
                resolveOrCreateSafSubFolder(treeUriString, subFolderName)
            }.getOrElse {
                invalidateSafFolderCache(treeUriString)
                val treeUri = Uri.parse(treeUriString)
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
                    ?: throw IllegalStateException("Cannot access selected backup folder.")
                rootDoc.findFile(subFolderName)?.takeIf { it.isDirectory }
                    ?: rootDoc.createDirectory(subFolderName)
                    ?: rootDoc
            }
            val mime = when (localFile.extension.lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                "mp4" -> "video/mp4"
                "webm" -> "video/webm"
                else -> "image/jpeg"
            }
            if (replaceExisting) {
                // Only scan existing folder on explicit overwrite (e.g. retake) to stay O(1) for 5K-file events
                runCatching { targetDir.findFile(localFile.name)?.delete() }
            }
            val docFile = targetDir.createFile(mime, localFile.name)
                ?: targetDir.createFile("application/octet-stream", localFile.name)
                ?: throw IllegalStateException("Failed to create file in backup folder.")
            var bytesWritten = 0L
            try {
                context.contentResolver.openOutputStream(docFile.uri)?.use { out ->
                    FileInputStream(localFile).use { input ->
                        bytesWritten = input.copyTo(out)
                    }
                    out.flush()
                } ?: throw IllegalStateException("Failed to write to backup folder.")
                if (bytesWritten == 0L) {
                    throw IllegalStateException("Written backup file is empty: ${localFile.name}")
                }
            } catch (e: Exception) {
                runCatching { docFile.delete() }
                throw e
            }
            docFile.uri.toString()
        }
    }

    fun scanUsbCameras(): List<UsbCameraInfo> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        return usbManager.deviceList.values.mapNotNull { dev ->
            var isVideo = false
            var isPtp = false
            for (i in 0 until dev.interfaceCount) {
                val intf = dev.getInterface(i)
                if (intf.interfaceClass == UsbConstants.USB_CLASS_VIDEO) isVideo = true
                if (intf.interfaceClass == UsbConstants.USB_CLASS_STILL_IMAGE) isPtp = true
            }
            if (!isVideo && !isPtp) {
                // Known camera vendors (Sony, Canon, Nikon, Fujifilm, Panasonic, Olympus, Pentax)
                if (dev.vendorId in setOf(0x054C, 0x04A9, 0x04B0, 0x04CB, 0x04DA, 0x07B4, 0x0A17)) {
                    isPtp = true
                }
            }
            if (!isVideo && !isPtp) null else {
                val vendorName = when (dev.vendorId) {
                    0x054C -> "Sony"
                    0x04A9 -> "Canon"
                    0x04B0 -> "Nikon"
                    0x04CB -> "Fujifilm"
                    0x04DA -> "Panasonic"
                    0x07B4 -> "Olympus"
                    0x0A17 -> "Pentax"
                    else -> dev.manufacturerName ?: "USB"
                }
                UsbCameraInfo(
                    id = dev.deviceName,
                    label = dev.productName ?: "$vendorName Camera (${dev.vendorId}:${dev.productId})",
                    vendorName = vendorName,
                    vendorId = dev.vendorId,
                    productId = dev.productId,
                    isPtp = isPtp
                )
            }
        }
    }

    fun shareFile(file: File, shareText: String = "Shared from ARAY Photo Booth") {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = when (file.extension.lowercase()) {
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "png" -> "image/png"
            else -> "image/jpeg"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share ARAY Memory").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun printBitmap(activity: Activity, bitmap: Bitmap, jobName: String, settings: AraySettings) {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val processed = if (!settings.printColor) toGrayscale(bitmap) else bitmap
        val mediaSize = when (settings.printPaperSize) {
            "4x6" -> PrintAttributes.MediaSize.NA_INDEX_4X6
            "5x7" -> PrintAttributes.MediaSize.NA_INDEX_5X8
            "A4" -> PrintAttributes.MediaSize.ISO_A4
            "A6" -> PrintAttributes.MediaSize.ISO_A6
            "Letter" -> PrintAttributes.MediaSize.NA_LETTER
            else -> PrintAttributes.MediaSize(
                "custom",
                "Custom",
                (settings.printCustomWidth * 1000 / 25.4).toInt().coerceAtLeast(1000),
                (settings.printCustomHeight * 1000 / 25.4).toInt().coerceAtLeast(1000)
            )
        }
        val orientedSize = if (settings.printOrientation == "landscape") {
            mediaSize.asLandscape()
        } else {
            mediaSize.asPortrait()
        }
        val colorMode = if (settings.printColor) PrintAttributes.COLOR_MODE_COLOR else PrintAttributes.COLOR_MODE_MONOCHROME
        val attrs = PrintAttributes.Builder()
            .setMediaSize(orientedSize)
            .setColorMode(colorMode)
            .build()

        printManager.print(jobName, BitmapPrintAdapter(jobName, processed, settings.printFit == "cover"), attrs)
    }

    fun createTestPrintBitmap(): Bitmap {
        val w = 1200
        val h = 1800
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#0F0B1A"))
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4AF37")
            style = Paint.Style.STROKE
            strokeWidth = 14f
        }
        canvas.drawRect(60f, 60f, w - 60f, h - 60f, border)
        val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7B61A8")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRect(96f, 96f, w - 96f, h - 96f, innerBorder)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D4AF37")
            textSize = 160f
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
        }
        canvas.drawText("ARAY", w / 2f, h * 0.42f, title)
        val sub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CDB8E4")
            textSize = 48f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Are you Ready? and....Yapping!", w / 2f, h * 0.48f, sub)
        val testLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EDEDF1")
            textSize = 42f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Test Print Page · Yap. Snap. Repeat.", w / 2f, h * 0.56f, testLabel)
        val swatches = listOf("#7B61A8", "#D4AF37", "#C0C0C8", "#5FCF80", "#E45A5A")
        val swatchW = 140f
        val startX = (w - (swatches.size * swatchW + (swatches.size - 1) * 24f)) / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        swatches.forEachIndexed { i, hex ->
            paint.color = Color.parseColor(hex)
            val left = startX + i * (swatchW + 24f)
            canvas.drawRoundRect(left, h * 0.64f, left + swatchW, h * 0.64f + 90f, 16f, 16f, paint)
        }
        return bmp
    }

    private fun toGrayscale(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    fun loadBitmap(path: String): Bitmap? = runCatching {
        BitmapFactory.decodeFile(path)
    }.getOrNull()

    fun saveCustomTemplatePng(sourceUri: Uri, id: String, maxWidth: Int = 1080): Triple<String, Int, Int>? {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() } ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val origW = bounds.outWidth
            val origH = bounds.outHeight
            if (origW <= 0 || origH <= 0) return null
            var sample = 1
            while (origW / sample > maxWidth * 2) sample *= 2
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }) ?: return null
            val scaled = if (decoded.width > maxWidth) {
                val h = (decoded.height.toFloat() * maxWidth / decoded.width).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, maxWidth, h, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else decoded
            val dir = File(context.filesDir, "custom_templates").apply { mkdirs() }
            val outFile = File(dir, "$id.png")
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            val w = scaled.width
            val h = scaled.height
            scaled.recycle()
            Triple(outFile.absolutePath, w, h)
        }.getOrNull()
    }
}

private class BitmapPrintAdapter(
    private val jobName: String,
    private val bitmap: Bitmap,
    private val cover: Boolean
) : android.print.PrintDocumentAdapter() {
    private var printAttrs: PrintAttributes? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes,
        cancellationSignal: android.os.CancellationSignal?,
        callback: LayoutResultCallback,
        extras: android.os.Bundle?
    ) {
        printAttrs = newAttributes
        if (cancellationSignal?.isCanceled == true) {
            callback.onLayoutCancelled()
            return
        }
        val info = android.print.PrintDocumentInfo.Builder("$jobName.pdf")
            .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_PHOTO)
            .setPageCount(1)
            .build()
        callback.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out android.print.PageRange>,
        destination: android.os.ParcelFileDescriptor,
        cancellationSignal: android.os.CancellationSignal?,
        callback: WriteResultCallback
    ) {
        val attrs = printAttrs ?: return callback.onWriteFailed("Missing print attributes")
        val doc = android.graphics.pdf.PdfDocument()
        try {
            val media = attrs.mediaSize ?: PrintAttributes.MediaSize.NA_INDEX_4X6
            val pageW = (media.widthMils * 72 / 1000).coerceAtLeast(200)
            val pageH = (media.heightMils * 72 / 1000).coerceAtLeast(200)
            val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val srcRatio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)
            val dstRatio = pageW.toFloat() / pageH.coerceAtLeast(1)
            val dstRect = android.graphics.RectF(0f, 0f, pageW.toFloat(), pageH.toFloat())
            val srcRect = if (cover) {
                if (srcRatio > dstRatio) {
                    val sw = (bitmap.height * dstRatio).toInt()
                    val sx = (bitmap.width - sw) / 2
                    android.graphics.Rect(sx, 0, sx + sw, bitmap.height)
                } else {
                    val sh = (bitmap.width / dstRatio).toInt()
                    val sy = (bitmap.height - sh) / 2
                    android.graphics.Rect(0, sy, bitmap.width, sy + sh)
                }
            } else {
                if (srcRatio > dstRatio) {
                    val dh = pageW / srcRatio
                    val top = (pageH - dh) / 2f
                    dstRect.set(0f, top, pageW.toFloat(), top + dh)
                } else {
                    val dw = pageH * srcRatio
                    val left = (pageW - dw) / 2f
                    dstRect.set(left, 0f, left + dw, pageH.toFloat())
                }
                android.graphics.Rect(0, 0, bitmap.width, bitmap.height)
            }
            canvas.drawBitmap(bitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
            doc.finishPage(page)
            FileOutputStream(destination.fileDescriptor).use { out ->
                doc.writeTo(out)
            }
            callback.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(e.message)
        } finally {
            doc.close()
        }
    }
}
