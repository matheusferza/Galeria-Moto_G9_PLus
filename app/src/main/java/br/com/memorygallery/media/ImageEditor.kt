package br.com.memorygallery.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.sqrt

object ImageEditor {
    fun decode(context: Context, uri: Uri, maxEdge: Int, maxPixels: Long): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val width = info.size.width
            val height = info.size.height
            val scale = min(1.0, min(maxEdge.toDouble() / maxOf(width, height),
                sqrt(maxPixels.toDouble() / (width.toDouble() * height))))
            if (scale < 1.0) decoder.setTargetSize(maxOf(1, (width * scale).toInt()), maxOf(1, (height * scale).toInt()))
        }
    }

    fun render(source: Bitmap, edits: ImageEdits, crop: Boolean): Bitmap {
        val rotated = if (edits.rotation % 360 == 0) source else Bitmap.createBitmap(
            source, 0, 0, source.width, source.height,
            Matrix().apply { postRotate(edits.rotation.toFloat()) }, true)
        val bounds = if (crop) edits.crop else CropBounds()
        val pixels = bounds.toPixels(rotated.width, rotated.height)
        val output = Bitmap.createBitmap(pixels.right - pixels.left, pixels.bottom - pixels.top,
            Bitmap.Config.ARGB_8888)
        output.setHasAlpha(rotated.hasAlpha())
        val factor = (1f + edits.contrast / 100f).coerceIn(0f, 2f)
        val shift = 128f * (1f - factor) + edits.brightness * 1.28f
        val matrix = ColorMatrix(floatArrayOf(
            factor, 0f, 0f, 0f, shift,
            0f, factor, 0f, 0f, shift,
            0f, 0f, factor, 0f, shift,
            0f, 0f, 0f, 1f, 0f))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(matrix)
        }
        Canvas(output).drawBitmap(rotated, android.graphics.Rect(pixels.left, pixels.top, pixels.right, pixels.bottom),
            android.graphics.Rect(0, 0, output.width, output.height), paint)
        if (rotated !== source) rotated.recycle()
        return output
    }

    suspend fun saveCopy(context: Context, item: GalleryItem, edits: ImageEdits): Uri = withContext(Dispatchers.IO) {
        val source = decode(context, item.uri, 4096, 12_000_000)
        val result = try { render(source, edits, crop = true) } finally { source.recycle() }
        val png = result.hasAlpha()
        val extension = if (png) "png" else "jpg"
        val mime = if (png) "image/png" else "image/jpeg"
        val resolver = context.contentResolver
        val volume = item.volume.takeIf { it in MediaStore.getExternalVolumeNames(context) }
            ?: MediaStore.VOLUME_EXTERNAL_PRIMARY
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "${item.name.substringBeforeLast('.')}_MemoryGallery_${System.currentTimeMillis()}.$extension")
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Memory Gallery/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            if (item.dateMillis > 0) put(MediaStore.MediaColumns.DATE_TAKEN, item.dateMillis)
        }
        var output: Uri? = null
        try {
            output = resolver.insert(MediaStore.Images.Media.getContentUri(volume), values) ?: error("Falha ao criar cópia")
            resolver.openOutputStream(output, "w")?.use {
                check(result.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it))
            } ?: error("Falha ao gravar cópia")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            check(resolver.update(output, values, null, null) > 0)
            output
        } catch (e: Exception) {
            output?.let { resolver.delete(it, null, null) }
            throw e
        } finally { result.recycle() }
    }
}
