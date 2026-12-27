package br.com.memorygallery.media

import android.content.Context
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

data class SuggestionCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val glyph: String,
    val items: List<GalleryItem>
)

data class SuggestionsData(
    val categories: List<SuggestionCategory>
)

class SuggestionsRepository(private val context: Context) {
    suspend fun loadSuggestions(favoriteUris: Set<String> = emptySet()): SuggestionsData = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val collection = MediaStore.Files.getContentUri("external")
        val projection = mediaProjection

        val selection = "${FileColumns.MEDIA_TYPE} = ?"
        val selectionArgs = arrayOf(FileColumns.MEDIA_TYPE_IMAGE.toString())
        val sortOrder = "${FileColumns.DATE_TAKEN} DESC, ${FileColumns._ID} DESC"

        val allImages = mutableListOf<GalleryItem>()
        try {
            resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                while (cursor.moveToNext()) {
                    allImages += readMedia(cursor)
                }
            }
        } catch (_: Exception) {
            return@withContext SuggestionsData(emptyList())
        }

        val now = LocalDate.now()
        val todayMonth = now.monthValue
        val todayDay = now.dayOfMonth
        val zone = ZoneId.systemDefault()
        val oneYearAgoMillis = System.currentTimeMillis() - 365L * 86400000L

        val onThisDayItems = mutableListOf<GalleryItem>()
        val highResItems = mutableListOf<GalleryItem>()
        val throwbackItems = mutableListOf<GalleryItem>()
        val favoriteItems = mutableListOf<GalleryItem>()

        for (item in allImages) {
            if (item.uri.toString() in favoriteUris && favoriteItems.size < 40) {
                favoriteItems += item
            }

            if (item.dateMillis > 0) {
                val date = Instant.ofEpochMilli(item.dateMillis).atZone(zone).toLocalDate()
                if (date.year < now.year && date.monthValue == todayMonth && abs(date.dayOfMonth - todayDay) <= 3) {
                    if (onThisDayItems.size < 40) onThisDayItems += item
                }
            }

            val isHighRes = (item.width >= 3000 || item.height >= 3000) || (item.width.toLong() * item.height.toLong() >= 8_000_000L)
            if (isHighRes && highResItems.size < 40) {
                highResItems += item
            }

            if (item.dateMillis in 1L..<oneYearAgoMillis && throwbackItems.size < 40) {
                throwbackItems += item
            }
        }

        val categories = mutableListOf<SuggestionCategory>()

        if (onThisDayItems.isNotEmpty()) {
            categories += SuggestionCategory(
                id = "on_this_day",
                title = "Neste Dia",
                subtitle = "Relembre fotos tiradas nesta mesma época em anos passados",
                glyph = "clock",
                items = onThisDayItems
            )
        }

        if (highResItems.isNotEmpty()) {
            categories += SuggestionCategory(
                id = "high_res",
                title = "Alta Qualidade",
                subtitle = "Fotos em alta resolução com mais detalhes",
                glyph = "spark",
                items = highResItems
            )
        }

        if (throwbackItems.isNotEmpty()) {
            categories += SuggestionCategory(
                id = "throwback",
                title = "Do Fundo do Baú",
                subtitle = "Fotos com mais de 1 ano guardadas no seu dispositivo",
                glyph = "images",
                items = throwbackItems
            )
        }

        if (favoriteItems.isNotEmpty()) {
            categories += SuggestionCategory(
                id = "favorites",
                title = "Destaques & Favoritas",
                subtitle = "Suas fotos preferidas selecionadas por você",
                glyph = "heart",
                items = favoriteItems
            )
        }

        SuggestionsData(categories)
    }
}
