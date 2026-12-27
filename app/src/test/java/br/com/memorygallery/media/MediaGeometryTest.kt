package br.com.memorygallery.media

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaGeometryTest {
    @Test fun fullCropPreservesDimensions() {
        assertEquals(PixelBounds(0, 0, 4032, 3024), CropBounds().toPixels(4032, 3024))
    }

    @Test fun cropRoundsOutwardAndStaysInsideImage() {
        assertEquals(PixelBounds(10, 20, 81, 91), CropBounds(.1f, .2f, .805f, .905f).toPixels(100, 100))
        assertEquals(PixelBounds(9, 9, 10, 10), CropBounds(1f, 1f, 1f, 1f).toPixels(10, 10))
    }

    @Test fun datePickerUsesLocalCalendarDayAcrossDst() {
        val utc = LocalDate.of(2025, 3, 9).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val (start, end) = pickerDateToLocalRange(utc, ZoneId.of("America/New_York"))
        assertEquals(23 * 60 * 60 * 1000L, end - start)
    }
}
