package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.min

data class DrawStrokeData(
    val points: List<Pair<Float, Float>>, // normalized 0f..1f coordinates
    val colorInt: Int,
    val strokeWidthRatio: Float = 0.012f
)

data class TextOverlayData(
    val text: String,
    val colorInt: Int,
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.45f
)

data class StickerOverlayData(
    val emoji: String,
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.28f
)

object StatusMediaHelper {

    fun decodeUriBitmap(context: Context, uri: Uri, maxDim: Int = 1080): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            val longest = maxOf(bounds.outWidth, bounds.outHeight)
            while (longest / sample > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null
            scaleDown(decoded, maxDim)
        } catch (_: Exception) {
            null
        }
    }

    fun rotateBitmap(bitmap: Bitmap, degrees: Int): Bitmap {
        val norm = ((degrees % 360) + 360) % 360
        if (norm == 0) return bitmap
        val matrix = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun cropBitmapAspect(bitmap: Bitmap, ratioLabel: String): Bitmap {
        val targetRatio = when (ratioLabel) {
            "1:1" -> 1f
            "4:5" -> 4f / 5f
            "9:16" -> 9f / 16f
            else -> return bitmap
        }
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        val currentRatio = w / h
        val cropW: Int
        val cropH: Int
        if (currentRatio > targetRatio) {
            cropH = bitmap.height
            cropW = (cropH * targetRatio).toInt().coerceIn(1, bitmap.width)
        } else {
            cropW = bitmap.width
            cropH = (cropW / targetRatio).toInt().coerceIn(1, bitmap.height)
        }
        val x = ((bitmap.width - cropW) / 2).coerceAtLeast(0)
        val y = ((bitmap.height - cropH) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(bitmap, x, y, cropW, cropH)
    }

    fun renderEditedPhotoToBase64(
        baseBitmap: Bitmap,
        strokes: List<DrawStrokeData> = emptyList(),
        textOverlays: List<TextOverlayData> = emptyList(),
        stickers: List<StickerOverlayData> = emptyList(),
        maxDim: Int = 820
    ): String? {
        return try {
            val scaled = scaleDown(baseBitmap, maxDim)
            val result = scaled.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(result)
            val w = result.width.toFloat()
            val h = result.height.toFloat()

            // 1. Freehand draw strokes
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            for (s in strokes) {
                if (s.points.size < 2) continue
                strokePaint.color = s.colorInt
                strokePaint.strokeWidth = (min(w, h) * s.strokeWidthRatio).coerceAtLeast(4f)
                val path = android.graphics.Path()
                path.moveTo(s.points.first().first * w, s.points.first().second * h)
                for (i in 1 until s.points.size) {
                    path.lineTo(s.points[i].first * w, s.points[i].second * h)
                }
                canvas.drawPath(path, strokePaint)
            }

            // 2. Text overlays
            for (overlay in textOverlays) {
                if (overlay.text.isBlank()) continue
                val textSizePx = (min(w, h) * 0.068f).coerceIn(24f, 64f)
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = overlay.colorInt
                    textSize = textSizePx
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(145, 8, 11, 10)
                    style = Paint.Style.FILL
                }
                val cx = overlay.xRatio.coerceIn(0.1f, 0.9f) * w
                val cy = overlay.yRatio.coerceIn(0.1f, 0.9f) * h
                val measuredW = textPaint.measureText(overlay.text)
                val padX = textSizePx * 0.55f
                val padY = textSizePx * 0.45f
                val rect = RectF(
                    cx - measuredW / 2f - padX,
                    cy - textSizePx - padY * 0.35f,
                    cx + measuredW / 2f + padX,
                    cy + padY
                )
                canvas.drawRoundRect(rect, 22f, 22f, bgPaint)
                canvas.drawText(overlay.text, cx, cy, textPaint)
            }

            // 3. Emoji / Sticker overlays
            for (st in stickers) {
                if (st.emoji.isBlank()) continue
                val stickerSize = (min(w, h) * 0.14f).coerceIn(40f, 120f)
                val stPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = stickerSize
                    textAlign = Paint.Align.CENTER
                }
                val cx = st.xRatio.coerceIn(0.1f, 0.9f) * w
                val cy = st.yRatio.coerceIn(0.1f, 0.9f) * h
                canvas.drawText(st.emoji, cx, cy, stPaint)
            }

            // Compress carefully to stay safely under Firestore doc limits
            var quality = 76
            var current = result
            while (quality >= 42) {
                val baos = ByteArrayOutputStream()
                current.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                val bytes = baos.toByteArray()
                if (bytes.size <= 235_000) {
                    return Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
                quality -= 12
                if (quality < 50 && max(current.width, current.height) > 540) {
                    current = scaleDown(current, 520)
                }
            }
            val finalBaos = ByteArrayOutputStream()
            scaleDown(current, 440).compress(Bitmap.CompressFormat.JPEG, 52, finalBaos)
            Base64.encodeToString(finalBaos.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun extractVideoMetadata(context: Context, uri: Uri): Pair<String?, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 6000L
            val secs = (durationMs / 1000L).toInt().coerceIn(2, 60)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            val thumbB64 = frame?.let { QrCodeHelper.compressBitmapToBase64(it, maxDim = 480, quality = 65) }
            thumbB64 to secs
        } catch (_: Exception) {
            null to 8
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun readUriBytesCapped(context: Context, uri: Uri, maxBytes: Int = 3_500_000): ByteArray? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(chunk)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) return null
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun writeBytesToCacheVideo(context: Context, key: String, bytes: ByteArray): Uri {
        val file = File(context.cacheDir, "status_vid_${key.hashCode()}.mp4")
        if (!file.exists() || file.length() != bytes.size.toLong()) {
            file.writeBytes(bytes)
        }
        return Uri.fromFile(file)
    }

    fun formatRelativeStatusTime(createdAtMs: Long?): String {
        if (createdAtMs == null || createdAtMs <= 0L) return "Just now"
        val diff = (System.currentTimeMillis() - createdAtMs).coerceAtLeast(0L)
        val mins = diff / 60_000L
        val hours = diff / 3_600_000L
        return when {
            mins < 1L -> "Just now"
            mins < 60L -> "${mins}m ago"
            hours < 24L -> "${hours}h ago"
            else -> "23h ago"
        }
    }

    private fun max(a: Int, b: Int) = if (a > b) a else b

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val ratio = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return if (ratio < 1f) Bitmap.createScaledBitmap(bitmap, w, h, true) else bitmap
    }
}
