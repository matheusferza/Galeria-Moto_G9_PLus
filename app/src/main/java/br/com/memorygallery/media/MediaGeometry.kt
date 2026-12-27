package br.com.memorygallery.media

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.ceil

data class CropBounds(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f)
data class ImageEdits(val rotation: Int = 0, val brightness: Float = 0f, val contrast: Float = 0f,
    val crop: CropBounds = CropBounds())
data class PixelBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

fun CropBounds.toPixels(width: Int, height: Int): PixelBounds {
    require(width > 0 && height > 0)
    val x = (left * width).toInt().coerceIn(0, width - 1)
    val y = (top * height).toInt().coerceIn(0, height - 1)
    return PixelBounds(x, y, ceil(right * width).toInt().coerceIn(x + 1, width),
        ceil(bottom * height).toInt().coerceIn(y + 1, height))
}

fun pickerDateToLocalRange(utcMillis: Long, zone: ZoneId): Pair<Long, Long> {
    val date = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
    return date.atStartOfDay(zone).toInstant().toEpochMilli() to
        date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
}
