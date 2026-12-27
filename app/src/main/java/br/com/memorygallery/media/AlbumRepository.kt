package br.com.memorygallery.media

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class AlbumRepository(private val context: Context) {
    private val resolver = context.contentResolver
    private val preferences = context.getSharedPreferences("created_albums", Context.MODE_PRIVATE)

    fun volumes(): List<String> = MediaStore.getExternalVolumeNames(context)
        .sortedWith(compareBy<String> { it != "external_primary" }.thenBy { it })

    private fun created(): List<AlbumKey> {
        val json = JSONArray(preferences.getString("albums", "[]") ?: "[]")
        return (0 until json.length()).map { i ->
            val entry = json.getJSONObject(i)
            AlbumKey(entry.getString("volume"), entry.getString("path"))
        }
    }

    fun create(name: String, volume: String): AlbumKey {
        val clean = name.trim()
        require(clean.isNotEmpty() && clean.length <= 80 && clean != "." && clean != ".." &&
            clean.none { it == '/' || it == '\\' || it.isISOControl() }) { "Nome de álbum inválido." }
        require(volume in volumes()) { "Armazenamento indisponível." }
        val key = AlbumKey(volume, "${Environment.DIRECTORY_PICTURES}/$clean/")
        val all = (created() + key).distinct()
        val json = JSONArray()
        all.forEach { json.put(JSONObject().put("volume", it.volume).put("path", it.path)) }
        preferences.edit().putString("albums", json.toString()).apply()
        return key
    }

    suspend fun albums(): List<GalleryAlbum> = withContext(Dispatchers.IO) {
        val groups = linkedMapOf<AlbumKey, GalleryAlbum>()
        val uri = MediaStore.Files.getContentUri("external")
        resolver.query(uri, mediaProjection, "${MediaStore.Files.FileColumns.MEDIA_TYPE} IN (?, ?)",
            arrayOf("1", "3"), "${MediaStore.Files.FileColumns.DATE_TAKEN} DESC, ${MediaStore.Files.FileColumns._ID} DESC")
            ?.use { cursor ->
                while (cursor.moveToNext()) {
                    val media = readMedia(cursor)
                    val key = AlbumKey(media.volume, media.relativePath)
                    val existing = groups[key]
                    if (existing == null) groups[key] = GalleryAlbum(key, albumName(key), 1, media)
                    else groups[key] = existing.copy(count = existing.count + 1)
                }
            }
        created().filter { it.volume in volumes() }.forEach { key ->
            if (key !in groups) groups[key] = GalleryAlbum(key, albumName(key), 0, null)
        }
        groups.values.sortedBy { it.name.lowercase() }
    }

    suspend fun transfer(items: List<GalleryItem>, destination: AlbumKey, move: Boolean,
        authorize: suspend (IntentSender) -> Boolean): TransferResult = withContext(Dispatchers.IO) {
        if (destination.volume !in volumes()) return@withContext TransferResult(0, items.size, true)
        val candidates = if (move) items.filter { it.volume != destination.volume || it.relativePath != destination.path } else items
        val local = candidates.filter { it.volume == destination.volume }
        val crossVolume = candidates.filter { it.volume != destination.volume }
        if (move && local.isNotEmpty() && Build.VERSION.SDK_INT >= 30) {
            val approved = try {
                val request = MediaStore.createWriteRequest(resolver, local.map { it.uri })
                withContext(Dispatchers.Main) { authorize(request.intentSender) }
            } catch (_: Exception) { false }
            if (!approved) return@withContext TransferResult(0, candidates.size, true)
        }
        var success = 0
        for (item in if (move) local else candidates) {
            try {
                if (move) {
                    val values = ContentValues().apply { put(MediaStore.MediaColumns.RELATIVE_PATH, destination.path) }
                    try {
                        check(item.volume == destination.volume) { "Mover entre volumes requer copiar." }
                        check(resolver.update(item.uri, values, null, null) > 0)
                    } catch (e: RecoverableSecurityException) {
                        if (Build.VERSION.SDK_INT < 30 && withContext(Dispatchers.Main) {
                            authorize(e.userAction.actionIntent.intentSender)
                        }) check(resolver.update(item.uri, values, null, null) > 0) else throw e
                    }
                } else copy(item, destination)
                success++
            } catch (_: Exception) {
                // A failed item leaves its source untouched.
            }
        }
        if (move && crossVolume.isNotEmpty()) {
            val copied = mutableListOf<GalleryItem>()
            crossVolume.forEach { item ->
                try { copy(item, destination); copied += item } catch (_: Exception) { }
            }
            if (copied.isNotEmpty()) {
                if (Build.VERSION.SDK_INT >= 30) {
                    val deleted = try {
                        val request = MediaStore.createDeleteRequest(resolver, copied.map { it.uri })
                        withContext(Dispatchers.Main) { authorize(request.intentSender) }
                    } catch (_: Exception) { false }
                    if (deleted) success += copied.size
                } else {
                    for (item in copied) {
                        try {
                            try {
                                check(resolver.delete(item.uri, null, null) > 0)
                            } catch (e: RecoverableSecurityException) {
                                if (withContext(Dispatchers.Main) { authorize(e.userAction.actionIntent.intentSender) })
                                    check(resolver.delete(item.uri, null, null) > 0)
                                else throw e
                            }
                            success++
                        } catch (_: Exception) { }
                    }
                }
            }
        }
        TransferResult(success, candidates.size - success, false)
    }

    private fun copy(item: GalleryItem, destination: AlbumKey) {
        val collection = if (item.isVideo) MediaStore.Video.Media.getContentUri(destination.volume)
            else MediaStore.Images.Media.getContentUri(destination.volume)
        val mime = resolver.getType(item.uri) ?: if (item.isVideo) "video/mp4" else "image/jpeg"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, item.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, destination.path)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val output = resolver.insert(collection, values) ?: error("Falha ao criar cópia")
        try {
            resolver.openInputStream(item.uri)?.use { input ->
                val bytes = resolver.openOutputStream(output, "w")?.use { input.copyTo(it) } ?: error("Falha na saída")
                if (item.size > 0) check(bytes == item.size) { "Cópia incompleta" }
            } ?: error("Falha na leitura")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            check(resolver.update(output, values, null, null) > 0)
        } catch (e: Exception) {
            resolver.delete(output, null, null) // Only the newly inserted pending copy.
            throw e
        }
    }
}

data class TransferResult(val succeeded: Int, val failed: Int, val cancelled: Boolean)

fun albumName(key: AlbumKey): String = key.path.trimEnd('/').substringAfterLast('/').ifEmpty { "Raiz" }
fun volumeLabel(volume: String): String = if (volume == "external_primary") "Armazenamento interno" else "Cartão SD · $volume"
