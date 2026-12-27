package br.com.memorygallery.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import androidx.paging.map
import br.com.memorygallery.data.FavoriteEntity
import br.com.memorygallery.data.FavoritesDatabase
import br.com.memorygallery.media.GalleryItem
import br.com.memorygallery.media.MediaRepository
import br.com.memorygallery.media.MediaFilter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaRepository(application)
    private val favoritesDao = FavoritesDatabase.get(application).favorites()
    val favoriteUris = favoritesDao.uris().map { it.toSet() }
    val favorites = Pager(PagingConfig(pageSize = 80, enablePlaceholders = false)) { favoritesDao.paging() }
        .flow.map { page -> page.map { it.toMedia() } }.cachedIn(viewModelScope)

    fun toggleFavorite(item: GalleryItem) {
        viewModelScope.launch { favoritesDao.toggle(FavoriteEntity.from(item)) }
    }

    fun addFavorites(items: List<GalleryItem>) {
        viewModelScope.launch { favoritesDao.insert(items.map(FavoriteEntity::from)) }
    }

    fun removeFavorites(items: List<GalleryItem>) {
        viewModelScope.launch { favoritesDao.remove(items.map { it.uri.toString() }) }
    }
    val items = Pager(PagingConfig(pageSize = 80, initialLoadSize = 160,
        prefetchDistance = 24, enablePlaceholders = false)) { repository.pagingSource() }
        .flow.cachedIn(viewModelScope)

    fun filtered(filter: MediaFilter) = Pager(PagingConfig(pageSize = 80, initialLoadSize = 160,
        prefetchDistance = 24, enablePlaceholders = false)) { repository.pagingSource(filter) }.flow
}
