package br.com.memorygallery.media

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GalleryItem(
    val id: Long, val uri: Uri, val name: String, val isVideo: Boolean,
    val dateMillis: Long, val size: Long, val width: Int, val height: Int,
    val durationMillis: Long, val relativePath: String, val volume: String
)

data class MediaFilter(val videosOnly: Boolean = false, val sinceMillis: Long = 0,
    val album: AlbumKey? = null, val query: String = "", val dayStart: Long = 0, val dayEnd: Long = 0)
data class AlbumKey(val volume: String, val path: String)
data class GalleryAlbum(val key: AlbumKey, val name: String, val count: Int, val cover: GalleryItem?)

class MediaRepository(private val context: Context) {
    fun pagingSource(filter: MediaFilter = MediaFilter()): PagingSource<Int, GalleryItem> =
        MediaPagingSource(context, filter)
}

internal val mediaProjection = arrayOf(FileColumns._ID, FileColumns.DISPLAY_NAME, FileColumns.MEDIA_TYPE,
    FileColumns.DATE_TAKEN, FileColumns.DATE_MODIFIED, FileColumns.SIZE, FileColumns.WIDTH,
    FileColumns.HEIGHT, FileColumns.DURATION, FileColumns.RELATIVE_PATH, FileColumns.VOLUME_NAME)

internal fun readMedia(cursor: android.database.Cursor): GalleryItem {
    val id = cursor.getLong(0)
    val date = cursor.getLong(3).takeIf { it > 0 } ?: (cursor.getLong(4) * 1000)
    val video = cursor.getInt(2) == FileColumns.MEDIA_TYPE_VIDEO
    val volume = cursor.getString(10) ?: "external_primary"
    val collection = if (video) MediaStore.Video.Media.getContentUri(volume) else MediaStore.Images.Media.getContentUri(volume)
    return GalleryItem(id, ContentUris.withAppendedId(collection, id),
        cursor.getString(1) ?: "Mídia", video,
        date, cursor.getLong(5), cursor.getInt(6), cursor.getInt(7), cursor.getLong(8),
        cursor.getString(9) ?: "", volume)
}

private class MediaPagingSource(private val context: Context, private val filter: MediaFilter) : PagingSource<Int, GalleryItem>() {
    private val resolver = context.contentResolver
    private val collection = MediaStore.Files.getContentUri("external")
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { invalidate() }
    }

    init {
        resolver.registerContentObserver(collection, true, observer)
        registerInvalidatedCallback { resolver.unregisterContentObserver(observer) }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, GalleryItem> = withContext(Dispatchers.IO) {
        val offset = params.key ?: 0
        try {
            val conditions = mutableListOf("${FileColumns.MEDIA_TYPE} IN (?, ?)")
            val values = mutableListOf(FileColumns.MEDIA_TYPE_IMAGE.toString(), FileColumns.MEDIA_TYPE_VIDEO.toString())
            if (filter.videosOnly) {
                conditions += "${FileColumns.MEDIA_TYPE} = ?"
                values += FileColumns.MEDIA_TYPE_VIDEO.toString()
            }
            if (filter.sinceMillis > 0) {
                conditions += "(${FileColumns.DATE_TAKEN} >= ? OR (${FileColumns.DATE_TAKEN} IS NULL AND ${FileColumns.DATE_MODIFIED} >= ?))"
                values += filter.sinceMillis.toString()
                values += (filter.sinceMillis / 1000).toString()
            }
            if (filter.query.isNotBlank()) {
                conditions += "(${FileColumns.DISPLAY_NAME} LIKE ? OR ${FileColumns.RELATIVE_PATH} LIKE ?)"
                val pattern = "%${filter.query}%"
                values += pattern
                values += pattern
            }
            if (filter.dayStart > 0 && filter.dayEnd > filter.dayStart) {
                conditions += "((${FileColumns.DATE_TAKEN} >= ? AND ${FileColumns.DATE_TAKEN} < ?) OR " +
                    "((${FileColumns.DATE_TAKEN} IS NULL OR ${FileColumns.DATE_TAKEN} <= 0) AND " +
                    "${FileColumns.DATE_MODIFIED} >= ? AND ${FileColumns.DATE_MODIFIED} < ?))"
                values += filter.dayStart.toString()
                values += filter.dayEnd.toString()
                values += (filter.dayStart / 1000).toString()
                values += (filter.dayEnd / 1000).toString()
            }
            filter.album?.let {
                conditions += "${FileColumns.VOLUME_NAME} = ? AND ${FileColumns.RELATIVE_PATH} = ?"
                values += it.volume
                values += it.path
            }
            val args = Bundle().apply {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION,
                    conditions.joinToString(" AND "))
                putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                    values.toTypedArray())
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                    "${FileColumns.DATE_TAKEN} DESC, ${FileColumns._ID} DESC")
                putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, params.loadSize)
                putInt(android.content.ContentResolver.QUERY_ARG_OFFSET, offset)
            }
            val result = mutableListOf<GalleryItem>()
            resolver.query(collection, mediaProjection, args, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    result += readMedia(cursor)
                }
            }
            LoadResult.Page(result, if (offset == 0) null else (offset - params.loadSize).coerceAtLeast(0),
                if (result.size < params.loadSize) null else offset + result.size)
        } catch (e: SecurityException) {
            LoadResult.Error(e)
        } catch (e: android.database.sqlite.SQLiteException) {
            LoadResult.Error(e)
        } catch (e: IllegalArgumentException) {
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, GalleryItem>): Int? {
        val page = state.anchorPosition?.let { state.closestPageToPosition(it) } ?: return null
        return page.prevKey?.let { it + state.config.pageSize } ?: 0
    }
}
