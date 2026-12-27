package br.com.memorygallery.media

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class TrashItem(val key: String, val media: GalleryItem, val trashedAt: Long, val privateBackup: Boolean)

class TrashRepository(private val context: Context) {
    private val resolver = context.contentResolver
    private val directory = File(context.filesDir, "trash").apply { mkdirs() }
    private val index = AtomicFile(File(directory, "index.json"))
    private val retention = 30L * 86400000

    suspend fun list(): List<TrashItem> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT >= 30) {
            val args = Bundle().apply {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, "media_type IN (1, 3)")
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "date_expires DESC")
            }
            val result = mutableListOf<TrashItem>()
            resolver.query(MediaStore.Files.getContentUri("external"),
                mediaProjection + MediaStore.MediaColumns.DATE_EXPIRES, args, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    val media = readMedia(cursor)
                    val expires = cursor.getLong(mediaProjection.size) * 1000
                    result += TrashItem(media.uri.toString(), media,
                        if (expires > 0) expires - retention else 0, false)
                }
            }
            result
        } else {
            val records = readIndex()
            val expired = records.filter { System.currentTimeMillis() - it.trashedAt >= retention }
            expired.forEach { File(directory, it.key).delete() }
            val active = records - expired.toSet()
            if (expired.isNotEmpty()) writeIndex(active)
            active
        }
    }

    suspend fun trash(items: List<GalleryItem>, authorize: suspend (IntentSender) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (items.isEmpty()) return@withContext true
            if (Build.VERSION.SDK_INT >= 30) {
                val request = MediaStore.createTrashRequest(resolver, items.map { it.uri }, true)
                return@withContext withContext(Dispatchers.Main) { authorize(request.intentSender) }
            }
            var records = readIndex()
            var complete = true
            for (item in items) {
                val key = UUID.randomUUID().toString()
                val backup = File(directory, key)
                try {
                    val bytes = resolver.openInputStream(item.uri)?.use { input ->
                        backup.outputStream().use { input.copyTo(it) }
                    } ?: error("Leitura indisponível")
                    check(item.size <= 0 || bytes == item.size)
                    val record = TrashItem(key, item.copy(uri = Uri.fromFile(backup)), System.currentTimeMillis(), true)
                    writeIndex(records + record)
                    val removed = deleteWithConsent(item.uri, authorize)
                    if (removed) records = records + record
                    else {
                        writeIndex(records)
                        backup.delete()
                        complete = false
                    }
                } catch (_: Exception) {
                    // Keep a recorded backup if deletion may already have happened.
                    complete = false
                    records = readIndex()
                    if (records.none { it.key == key }) backup.delete()
                }
            }
            complete
        }

    suspend fun restore(items: List<TrashItem>, authorize: suspend (IntentSender) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= 30) {
                val request = MediaStore.createTrashRequest(resolver, items.map { it.media.uri }, false)
                return@withContext withContext(Dispatchers.Main) { authorize(request.intentSender) }
            }
            var records = readIndex()
            var complete = true
            for (item in items) {
                try {
                    restoreBackup(item)
                    val remaining = records.filterNot { it.key == item.key }
                    writeIndex(remaining)
                    records = remaining
                    File(directory, item.key).delete()
                } catch (_: Exception) { complete = false }
            }
            complete
        }

    suspend fun deleteForever(items: List<TrashItem>, authorize: suspend (IntentSender) -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= 30) {
                val request = MediaStore.createDeleteRequest(resolver, items.map { it.media.uri })
                return@withContext withContext(Dispatchers.Main) { authorize(request.intentSender) }
            }
            val keys = items.map { it.key }.toSet()
            val remaining = readIndex().filterNot { it.key in keys }
            writeIndex(remaining)
            items.forEach { File(directory, it.key).delete() }
            true
        }

    private suspend fun deleteWithConsent(uri: Uri, authorize: suspend (IntentSender) -> Boolean): Boolean {
        return try {
            resolver.delete(uri, null, null) > 0
        } catch (e: RecoverableSecurityException) {
            if (withContext(Dispatchers.Main) { authorize(e.userAction.actionIntent.intentSender) })
                resolver.delete(uri, null, null) > 0 else false
        }
    }

    private fun restoreBackup(item: TrashItem) {
        val media = item.media
        val collection = if (media.isVideo) MediaStore.Video.Media.getContentUri(media.volume)
            else MediaStore.Images.Media.getContentUri(media.volume)
        val mime = mimeForName(media.name, media.isVideo)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, media.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, media.relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            put(MediaStore.MediaColumns.DATE_TAKEN, media.dateMillis)
        }
        val output = resolver.insert(collection, values) ?: error("Falha ao restaurar")
        try {
            val bytes = File(directory, item.key).inputStream().use { input ->
                resolver.openOutputStream(output, "w")?.use { input.copyTo(it) } ?: error("Falha na escrita")
            }
            check(media.size <= 0 || bytes == media.size)
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            check(resolver.update(output, values, null, null) > 0)
        } catch (e: Exception) {
            resolver.delete(output, null, null)
            throw e
        }
    }

    private fun mimeForName(name: String, video: Boolean): String =
        android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.').lowercase())
            ?: if (video) "video/mp4" else "image/jpeg"

    private fun readIndex(): List<TrashItem> {
        val json = try { index.openRead().bufferedReader().use { JSONArray(it.readText()) } }
            catch (_: java.io.FileNotFoundException) { return emptyList() }
        return (0 until json.length()).map { i ->
            val o = json.getJSONObject(i)
            val key = o.getString("key")
            val media = GalleryItem(o.getLong("id"), Uri.fromFile(File(directory, key)), o.getString("name"),
                o.getBoolean("video"), o.getLong("date"), o.getLong("size"), o.getInt("width"),
                o.getInt("height"), o.getLong("duration"), o.getString("path"), o.getString("volume"))
            TrashItem(key, media, o.getLong("trashedAt"), true)
        }
    }

    private fun writeIndex(records: List<TrashItem>) {
        val json = JSONArray()
        records.forEach { record ->
            val m = record.media
            json.put(JSONObject().put("key", record.key).put("trashedAt", record.trashedAt)
                .put("id", m.id).put("name", m.name).put("video", m.isVideo).put("date", m.dateMillis)
                .put("size", m.size).put("width", m.width).put("height", m.height)
                .put("duration", m.durationMillis).put("path", m.relativePath).put("volume", m.volume))
        }
        val stream = index.startWrite()
        try {
            stream.write(json.toString().toByteArray(Charsets.UTF_8))
            index.finishWrite(stream)
        } catch (e: Exception) {
            index.failWrite(stream)
            throw e
        }
    }
}
