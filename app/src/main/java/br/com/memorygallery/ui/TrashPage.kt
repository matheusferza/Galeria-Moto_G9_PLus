package br.com.memorygallery.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.memorygallery.media.GalleryItem
import br.com.memorygallery.media.TrashItem

@Composable
internal fun TrashPage(items: List<TrashItem>, selected: Set<String>, error: Boolean,
    onRetry: () -> Unit, onSelect: (TrashItem) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text("Lixeira", Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Itens permanecem por até 30 dias.", Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            error -> TextButton(onClick = onRetry) { Text("Tentar novamente") }
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Lixeira vazia.") }
            else -> LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(items.size, key = { items[it].key }) { index ->
                    val item = items[index]
                    Thumbnail(item.media, item.key in selected, selected.isNotEmpty(), { onSelect(item) }, { onSelect(item) })
                }
            }
        }
    }
}

internal fun shareMedia(context: Context, items: List<GalleryItem>) {
    if (items.isEmpty()) return
    val uris = ArrayList(items.map { it.uri })
    val mime = when {
        items.all { it.isVideo } -> "video/*"
        items.none { it.isVideo } -> "image/*"
        else -> "*/*"
    }
    val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uris.first())
    } else Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        type = mime
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    }
    send.clipData = ClipData.newUri(context.contentResolver, "Mídia", uris.first()).apply {
        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
    }
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(Intent.createChooser(send, "Compartilhar mídia")) }
}
