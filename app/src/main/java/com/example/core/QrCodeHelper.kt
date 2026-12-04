package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class DocumentReadResult(
    val base64: String?,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val tooLargeForInline: Boolean
)

object QrCodeHelper {
    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build()
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bitmap.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    fun compressUriToBase64(context: Context, uri: Uri, maxDim: Int = 640, quality: Int = 68): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val scaled = scaleBitmap(original, maxDim)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val bytes = baos.toByteArray()
            if (bytes.size > 240_000) {
                val smallerBaos = ByteArrayOutputStream()
                scaleBitmap(original, 420).compress(Bitmap.CompressFormat.JPEG, 52, smallerBaos)
                Base64.encodeToString(smallerBaos.toByteArray(), Base64.NO_WRAP)
            } else {
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun readGifBytesToBase64(context: Context, uri: Uri, maxBytes: Int = 240_000): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (bytes.isEmpty() || bytes.size > maxBytes) return null
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun readDocumentForChat(
        context: Context,
        uri: Uri,
        maxInlineBytes: Long = 225_000L
    ): DocumentReadResult? {
        return try {
            var displayName = "Document"
            var reportedSize = -1L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        reportedSize = cursor.getLong(sizeIdx)
                    }
                }
            }
            val mimeType = context.contentResolver.getType(uri)
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                    displayName.substringAfterLast('.', "").lowercase()
                )
                ?: "application/octet-stream"

            val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val baos = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxInlineBytes) {
                        return DocumentReadResult(
                            base64 = null,
                            fileName = displayName,
                            mimeType = mimeType,
                            sizeBytes = if (reportedSize > 0L) reportedSize else total,
                            tooLargeForInline = true
                        )
                    }
                    baos.write(buf, 0, read)
                }
                baos.toByteArray()
            } ?: return null

            val actualSize = if (reportedSize > 0L) reportedSize else rawBytes.size.toLong()
            DocumentReadResult(
                base64 = Base64.encodeToString(rawBytes, Base64.NO_WRAP),
                fileName = displayName,
                mimeType = mimeType,
                sizeBytes = actualSize,
                tooLargeForInline = false
            )
        } catch (_: Exception) {
            null
        }
    }

    fun getCachedDocumentFile(context: Context, messageId: String, fileName: String): File {
        val docsDir = File(context.cacheDir, "docs").apply { mkdirs() }
        val sanitized = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "document.bin" }
        val prefix = messageId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(16).ifBlank { "doc" }
        return File(docsDir, "${prefix}_$sanitized")
    }

    suspend fun downloadOrCacheDocumentWithProgress(
        context: Context,
        messageId: String,
        fileName: String,
        mediaBase64: String?,
        mediaUrl: String?,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val targetFile = getCachedDocumentFile(context, messageId, fileName)
            if (targetFile.exists() && targetFile.length() > 0L) {
                onProgress(1f)
                return@runCatching targetFile
            }
            val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
            onProgress(0.05f)

            when {
                !mediaUrl.isNullOrBlank() -> {
                    val req = Request.Builder().url(mediaUrl).build()
                    downloadClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            error("Download failed (HTTP ${resp.code})")
                        }
                        val body = resp.body ?: error("Empty download response")
                        val total = body.contentLength()
                        var downloaded = 0L
                        body.byteStream().use { input ->
                            FileOutputStream(tempFile).use { out ->
                                val buf = ByteArray(8192)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read <= 0) break
                                    out.write(buf, 0, read)
                                    downloaded += read
                                    if (total > 0L) {
                                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0.05f, 0.98f))
                                    } else {
                                        onProgress(((downloaded % 200_000L).toFloat() / 200_000f).coerceIn(0.15f, 0.9f))
                                    }
                                }
                            }
                        }
                    }
                }
                !mediaBase64.isNullOrBlank() -> {
                    val bytes = Base64.decode(mediaBase64, Base64.NO_WRAP)
                    val total = bytes.size.coerceAtLeast(1)
                    val chunkSize = (total / 12).coerceIn(2048, 32768)
                    FileOutputStream(tempFile).use { out ->
                        var offset = 0
                        while (offset < bytes.size) {
                            val len = minOf(chunkSize, bytes.size - offset)
                            out.write(bytes, offset, len)
                            offset += len
                            onProgress((offset.toFloat() / total.toFloat()).coerceIn(0.08f, 0.98f))
                            delay(35L)
                        }
                    }
                }
                else -> {
                    error("This document has no attached file bytes.")
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(1f)
            targetFile
        }
    }

    fun openCachedDocument(context: Context, file: File, mimeType: String?): Boolean {
        return try {
            val resolvedMime = mimeType?.takeIf { it.isNotBlank() }
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
                ?: "*/*"
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open document"))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun formatFileSize(sizeBytes: Long): String {
        if (sizeBytes <= 0L) return "Document"
        return when {
            sizeBytes < 1024L -> "$sizeBytes B"
            sizeBytes < 1024L * 1024L -> "${(sizeBytes / 1024.0).let { "%.1f".format(it) }} KB"
            else -> "${(sizeBytes / (1024.0 * 1024.0)).let { "%.2f".format(it) }} MB"
        }
    }

    fun compressBitmapToBase64(bitmap: Bitmap, maxDim: Int = 512, quality: Int = 70): String? {
        return try {
            val scaled = scaleBitmap(bitmap, maxDim)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
        val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return if (ratio < 1f) Bitmap.createScaledBitmap(bitmap, w, h, true) else bitmap
    }
}
