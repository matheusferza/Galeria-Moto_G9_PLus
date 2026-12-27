package br.com.memorygallery.data

import android.content.Context
import android.net.Uri
import androidx.paging.PagingSource
import androidx.room.*
import br.com.memorygallery.media.GalleryItem
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val uri: String,
    val id: Long,
    val name: String,
    val isVideo: Boolean,
    val dateMillis: Long,
    val size: Long,
    val width: Int,
    val height: Int,
    val durationMillis: Long,
    val relativePath: String,
    val volume: String,
    val addedAt: Long
) {
    fun toMedia() = GalleryItem(id, Uri.parse(uri), name, isVideo, dateMillis, size,
        width, height, durationMillis, relativePath, volume)

    companion object {
        fun from(item: GalleryItem) = FavoriteEntity(item.uri.toString(), item.id, item.name,
            item.isVideo, item.dateMillis, item.size, item.width, item.height, item.durationMillis,
            item.relativePath, item.volume, System.currentTimeMillis())
    }
}

@Dao
interface FavoritesDao {
    @Query("SELECT * FROM favorites ORDER BY dateMillis DESC, id DESC")
    fun paging(): PagingSource<Int, FavoriteEntity>

    @Query("SELECT uri FROM favorites")
    fun uris(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE uri = :uri)")
    suspend fun contains(uri: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(items: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE uri IN (:uris)")
    suspend fun remove(uris: List<String>)

    @Transaction
    suspend fun toggle(item: FavoriteEntity) {
        if (contains(item.uri)) remove(listOf(item.uri)) else insert(listOf(item))
    }
}

@Database(entities = [FavoriteEntity::class], version = 1, exportSchema = false)
abstract class FavoritesDatabase : RoomDatabase() {
    abstract fun favorites(): FavoritesDao

    companion object {
        @Volatile private var instance: FavoritesDatabase? = null
        fun get(context: Context): FavoritesDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, FavoritesDatabase::class.java,
                "lume_favorites.db").build().also { instance = it }
        }
    }
}
