@file:OptIn(ExperimentalMaterial3Api::class)

package br.com.memorygallery.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.memorygallery.media.GalleryItem
import br.com.memorygallery.media.SuggestionCategory
import br.com.memorygallery.media.SuggestionsData

@Composable
fun SuggestionsPage(
    data: SuggestionsData?,
    isLoading: Boolean,
    selectedKeys: Set<String>,
    onSelect: (GalleryItem) -> Unit,
    onOpenItems: (List<GalleryItem>, Int) -> Unit,
    onRefresh: () -> Unit
) {
    var activeCategory by remember { mutableStateOf<String?>(null) } // null = "Todas"

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Sugestões",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Seleções inteligentes off-line da sua galeria",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRefresh, enabled = !isLoading) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Atualizar sugestões",
                    tint = memoryGalleryIconColor("spark")
                )
            }
        }

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (data == null || data.categories.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "Nenhuma sugestão encontrada no momento.",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Tire mais fotos ou adicione mídias para ver recordações e altas resoluções.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onRefresh) {
                        Text("Atualizar")
                    }
                }
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = activeCategory == null,
                        onClick = { activeCategory = null },
                        label = { Text("Todas") }
                    )
                }
                items(data.categories) { cat ->
                    FilterChip(
                        selected = activeCategory == cat.id,
                        onClick = { activeCategory = cat.id },
                        label = { Text(cat.title) },
                        leadingIcon = {
                            val tone = memoryGalleryIconColor(cat.glyph)
                            GalleryGlyph(cat.glyph, tone, Modifier.size(18.dp))
                        }
                    )
                }
            }

            val currentCategory = data.categories.firstOrNull { it.id == activeCategory }

            if (currentCategory != null) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    gridItemsIndexed(currentCategory.items, key = { _, item -> item.id }) { index, item ->
                        Thumbnail(
                            item = item,
                            selected = item.uri.toString() in selectedKeys,
                            selectionMode = selectedKeys.isNotEmpty(),
                            onClick = {
                                if (selectedKeys.isEmpty()) {
                                    onOpenItems(currentCategory.items, index)
                                } else {
                                    onSelect(item)
                                }
                            },
                            onLongClick = { onSelect(item) }
                        )
                    }
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    data.categories.forEach { cat ->
                        CategoryCarouselSection(
                            category = cat,
                            selectedKeys = selectedKeys,
                            onSelect = onSelect,
                            onOpenItems = onOpenItems,
                            onViewAll = { activeCategory = cat.id }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCarouselSection(
    category: SuggestionCategory,
    selectedKeys: Set<String>,
    onSelect: (GalleryItem) -> Unit,
    onOpenItems: (List<GalleryItem>, Int) -> Unit,
    onViewAll: () -> Unit
) {
    val tone = memoryGalleryIconColor(category.glyph)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(36.dp)
                    .background(tone.copy(alpha = .12f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                GalleryGlyph(category.glyph, tone, Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    category.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    category.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onViewAll) {
                Text("Ver todas (${category.items.size})")
            }
        }

        Spacer(Modifier.height(8.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(category.items, key = { _, item -> item.id }) { index, item ->
                Box(
                    Modifier
                        .size(130.dp)
                        .clip(RoundedCornerShape(12.dp))
                ) {
                    Thumbnail(
                        item = item,
                        selected = item.uri.toString() in selectedKeys,
                        selectionMode = selectedKeys.isNotEmpty(),
                        onClick = {
                            if (selectedKeys.isEmpty()) {
                                onOpenItems(category.items, index)
                            } else {
                                onSelect(item)
                            }
                        },
                        onLongClick = { onSelect(item) }
                    )
                }
            }
        }
    }
}
