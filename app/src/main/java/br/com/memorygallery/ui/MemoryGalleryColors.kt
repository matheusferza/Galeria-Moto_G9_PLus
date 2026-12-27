package br.com.memorygallery.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Colors used for navigation and actions in both of Memory Gallery themes. */
@Composable
internal fun memoryGalleryIconColor(glyph: String): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val colors = when (glyph) {
        "images", "search" -> 0xFF007B80 to 0xFF65DAD3
        "albums" -> 0xFF985400 to 0xFFFFC36B
        "heart", "trash" -> 0xFFB52F59 to 0xFFFF88AB
        "menu", "settings" -> 0xFF6046B5 to 0xFFC8B5FF
        "video", "shared" -> 0xFF365AB5 to 0xFF9DBBFF
        "clock" -> 0xFF526477 to 0xFFB1C8DE
        "spark" -> 0xFF8A43B1 to 0xFFE2A7FF
        "pin" -> 0xFF17744F to 0xFF75DCAA
        else -> 0xFF6046B5 to 0xFFC8B5FF
    }
    return Color(if (dark) colors.second else colors.first)
}
