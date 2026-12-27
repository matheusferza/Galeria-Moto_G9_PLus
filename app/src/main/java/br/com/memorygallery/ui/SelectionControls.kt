package br.com.memorygallery.ui

import android.view.Gravity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

@Composable
internal fun SelectionHeader(count: Int, onCancel: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(if (count == 1) "1 selecionado" else "$count selecionados", Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        TextButton(onClick = onCancel) { Text("Cancelar") }
    }
}

@Composable
internal fun SelectionActions(favoriteLabel: String, onShare: () -> Unit, onFavorite: () -> Unit,
    onTrash: () -> Unit, onCopy: () -> Unit, onMove: () -> Unit) {
    var more by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
        Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
            SelectionButton("Compartilhar", Modifier.weight(1f), onShare) {
                Icon(Icons.Default.Share, null, Modifier.size(24.dp))
            }
            SelectionButton(favoriteLabel, Modifier.weight(1f), onFavorite) {
                Icon(Icons.Default.Favorite, null, Modifier.size(24.dp), tint = memoryGalleryIconColor("heart"))
            }
            SelectionButton("Excluir", Modifier.weight(1f), onTrash) {
                Icon(Icons.Default.Delete, null, Modifier.size(24.dp), tint = memoryGalleryIconColor("trash"))
            }
            Box(Modifier.weight(1f)) {
                SelectionButton("Mais", Modifier.fillMaxWidth(), { more = true }) {
                    Icon(Icons.Default.MoreVert, null, Modifier.size(24.dp))
                }
                DropdownMenu(expanded = more, onDismissRequest = { more = false }) {
                    DropdownMenuItem(text = { Text("Copiar para álbum") }, onClick = { more = false; onCopy() })
                    DropdownMenuItem(text = { Text("Mover para álbum") }, onClick = { more = false; onMove() })
                }
            }
        }
    }
}

@Composable
private fun SelectionButton(label: String, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(modifier.fillMaxHeight().clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        icon()
        Spacer(Modifier.height(4.dp))
        Text(label, Modifier.padding(horizontal = 2.dp), style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun GalleryBottomDialog(onDismiss: () -> Unit, dismissible: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false,
        dismissOnBackPress = dismissible, dismissOnClickOutside = dismissible)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setGravity(Gravity.BOTTOM) }
        Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp) {
            Column(Modifier.fillMaxWidth().padding(20.dp), content = content)
        }
    }
}
