@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class)

package br.com.memorygallery.ui

import android.content.IntentSender
import android.content.Intent
import android.content.ClipData
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import br.com.memorygallery.media.*
import br.com.memorygallery.viewmodel.GalleryViewModel
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlinx.coroutines.delay

private enum class Section(val label: String, val glyph: String) {
    IMAGES("Imagens", "images"), ALBUMS("Álbuns", "albums"),
    VIDEOS("Vídeos", "video"), FAVORITES("Favoritos", "heart"), RECENT("Recentes", "clock"),
    SUGGESTIONS("Sugestões", "spark"), LOCATIONS("Localizações", "pin"),
    SHARED("Álbuns compartilhados", "shared"), TRASH("Lixeira", "trash"), SETTINGS("Configurações", "settings"),
    SEARCH("Busca", "search")
}
private val primarySections = listOf(Section.IMAGES, Section.ALBUMS, Section.FAVORITES)
private enum class TrashAction { TRASH, RESTORE, DELETE }

@Composable
fun GalleryHome(accessVersion: Int, requestAccess: () -> Unit, openSettings: () -> Unit,
    theme: String, setTheme: (String) -> Unit) {
    val context = LocalContext.current
    val repository = remember { AlbumRepository(context.applicationContext) }
    val trashRepository = remember { TrashRepository(context.applicationContext) }
    val suggestionsRepository = remember { SuggestionsRepository(context.applicationContext) }
    val vm: GalleryViewModel = viewModel()
    val favoriteUris by vm.favoriteUris.collectAsState(initial = emptySet())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var section by remember { mutableStateOf(Section.IMAGES) }
    var album by remember { mutableStateOf<GalleryAlbum?>(null) }
    var viewing by remember { mutableStateOf<Int?>(null) }
    var viewingList by remember { mutableStateOf<List<GalleryItem>?>(null) }
    var editing by remember { mutableStateOf<GalleryItem?>(null) }
    var searchText by remember { mutableStateOf("") }
    var appliedQuery by remember { mutableStateOf("") }
    var searchDay by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    LaunchedEffect(searchText) { delay(300); appliedQuery = searchText.trim() }
    var menu by remember { mutableStateOf(false) }
    var create by remember { mutableStateOf(false) }
    var transfer by remember { mutableStateOf<Boolean?>(null) }
    var moveOperation by remember { mutableStateOf(false) }
    var destination by remember { mutableStateOf<AlbumKey?>(null) }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var albums by remember { mutableStateOf<List<GalleryAlbum>>(emptyList()) }
    var albumError by remember { mutableStateOf(false) }
    var trashItems by remember { mutableStateOf<List<TrashItem>>(emptyList()) }
    var trashError by remember { mutableStateOf(false) }
    val trashSelected = remember { mutableStateMapOf<String, TrashItem>() }
    var confirmAction by remember { mutableStateOf<TrashAction?>(null) }
    var runningAction by remember { mutableStateOf<TrashAction?>(null) }
    var operationCount by remember { mutableIntStateOf(0) }
    val selected = remember { mutableStateMapOf<String, GalleryItem>() }
    var suggestionsData by remember { mutableStateOf<SuggestionsData?>(null) }
    var suggestionsLoading by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<CancellableContinuation<Boolean>?>(null) }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        pending?.let { if (it.isActive) it.resume(result.resultCode == android.app.Activity.RESULT_OK) }
        pending = null
    }
    val authorize: suspend (IntentSender) -> Boolean = { sender ->
        suspendCancellableCoroutine { continuation ->
            pending = continuation
            continuation.invokeOnCancellation { pending = null }
            try { consent.launch(IntentSenderRequest.Builder(sender).build()) }
            catch (_: Exception) { pending = null; if (continuation.isActive) continuation.resume(false) }
        }
    }
    DisposableEffect(context, section, transfer) {
        val handler = Handler(Looper.getMainLooper())
        val refresh = Runnable { revision++ }
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                handler.removeCallbacks(refresh)
                handler.postDelayed(refresh, 700)
            }
        }
        val watching = section == Section.ALBUMS || section == Section.TRASH || section == Section.SUGGESTIONS || transfer != null
        if (watching) context.contentResolver.registerContentObserver(MediaStore.Files.getContentUri("external"), true, observer)
        onDispose {
            handler.removeCallbacks(refresh)
            if (watching) context.contentResolver.unregisterContentObserver(observer)
        }
    }
    LaunchedEffect(section, revision, accessVersion, transfer, favoriteUris) {
        if (section == Section.ALBUMS || transfer != null) {
            try { albums = repository.albums(); albumError = false }
            catch (_: Exception) { albumError = true }
        }
        if (section == Section.TRASH) {
            try { trashItems = trashRepository.list(); trashError = false }
            catch (_: Exception) { trashError = true }
        }
        if (section == Section.SUGGESTIONS) {
            suggestionsLoading = true
            try { suggestionsData = suggestionsRepository.loadSuggestions(favoriteUris) }
            catch (_: Exception) { suggestionsData = null }
            finally { suggestionsLoading = false }
        }
    }
    fun navigate(next: Section) {
        section = next; album = null; viewing = null; viewingList = null; selected.clear(); trashSelected.clear(); menu = false
        if (next == Section.SEARCH) { searchText = ""; appliedQuery = ""; searchDay = null }
    }
    fun executeTrash(action: TrashAction) {
        if (busy) return
        val media = selected.values.toList()
        val discarded = trashSelected.values.toList()
        runningAction = action
        operationCount = if (action == TrashAction.TRASH) media.size else discarded.size
        busy = true
        scope.launch {
            val message = try {
                val completed = when (action) {
                    TrashAction.TRASH -> trashRepository.trash(media, authorize)
                    TrashAction.RESTORE -> trashRepository.restore(discarded, authorize)
                    TrashAction.DELETE -> trashRepository.deleteForever(discarded, authorize)
                }
                if (completed) {
                    if (action == TrashAction.TRASH) vm.removeFavorites(media)
                    selected.clear(); trashSelected.clear()
                }
                revision++
                if (!completed && Build.VERSION.SDK_INT < 30) "Não foi possível concluir todos os itens." else null
            } catch (_: Exception) {
                revision++
                "Não foi possível concluir a operação."
            } finally { busy = false; runningAction = null }
            if (message != null) snackbar.showSnackbar(message)
        }
    }
    BackHandler(enabled = viewing != null || viewingList != null || selected.isNotEmpty() || trashSelected.isNotEmpty() || album != null ||
        section != Section.IMAGES) {
        when {
            viewing != null -> { viewing = null; viewingList = null }
            selected.isNotEmpty() -> selected.clear()
            trashSelected.isNotEmpty() -> trashSelected.clear()
            album != null -> album = null
            else -> navigate(Section.IMAGES)
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().then(if (viewing == null) Modifier.safeDrawingPadding() else Modifier)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val filter = remember(section, album?.key, appliedQuery, searchDay) {
                    MediaFilter(videosOnly = section == Section.VIDEOS,
                        sinceMillis = if (section == Section.RECENT) System.currentTimeMillis() - 7L * 86400000 else 0,
                        album = album?.key, query = if (section == Section.SEARCH) appliedQuery else "",
                        dayStart = if (section == Section.SEARCH) searchDay?.first ?: 0 else 0,
                        dayEnd = if (section == Section.SEARCH) searchDay?.second ?: 0 else 0)
                }
                val flow = remember(filter, section) {
                    when {
                        section == Section.FAVORITES -> vm.favorites
                        filter == MediaFilter() -> vm.items
                        else -> vm.filtered(filter)
                    }
                }
                val items = flow.collectAsLazyPagingItems()
                val gridState = key(filter, section) { rememberLazyGridState() }
                LaunchedEffect(accessVersion) { if (accessVersion > 1) items.refresh() }

                if (editing != null) {
                    EditorScreen(editing!!, onCancel = { editing = null }, onSaved = {
                        editing = null; viewing = null; viewingList = null; items.refresh()
                        scope.launch { snackbar.showSnackbar("Cópia salva na pasta Pictures/Memory Gallery.") }
                    })
                } else if (viewing != null) {
                    val currentList = viewingList
                    if (currentList != null) {
                        Viewer(currentList, viewing!!, onClose = { viewing = null; viewingList = null },
                            isFavorite = { it.uri.toString() in favoriteUris }, onFavorite = {
                                vm.toggleFavorite(it)
                                if (section == Section.FAVORITES) { viewing = null; viewingList = null }
                            }, onEdit = { editing = it })
                    } else {
                        Viewer(items, viewing!!, onClose = { viewing = null },
                            isFavorite = { it.uri.toString() in favoriteUris }, onFavorite = {
                                vm.toggleFavorite(it)
                                if (section == Section.FAVORITES) viewing = null
                            }, onEdit = { editing = it })
                    }
                } else {
                    val mediaPage = section == Section.IMAGES || section == Section.VIDEOS || section == Section.FAVORITES ||
                        section == Section.RECENT || section == Section.SEARCH || (section == Section.ALBUMS && album != null)
                    if (mediaPage) {
                        Column(Modifier.fillMaxSize()) {
                            if (selected.isNotEmpty()) SelectionHeader(selected.size) { selected.clear() }
                            if (section == Section.SEARCH && selected.isEmpty()) SearchControls(searchText, { searchText = it }, searchDay,
                                { searchDay = it }, onBack = { navigate(Section.IMAGES) })
                            if (section == Section.SEARCH && appliedQuery.isEmpty() && searchDay == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Pesquise pelo nome, álbum ou data.")
                                }
                            } else {
                                PhotoGrid(items, gridState, album?.name ?: if (section == Section.SEARCH) "Resultados" else section.label,
                                    selected.keys.toSet(), onOpen = { viewing = it }, onSelect = { item ->
                                        val key = item.uri.toString()
                                        if (key in selected) selected.remove(key) else selected[key] = item
                                    }, requestAccess = requestAccess,
                                    onBack = if (album != null) ({ album = null; selected.clear() }) else null,
                                    onSearch = if (section == Section.IMAGES) ({ navigate(Section.SEARCH) }) else null)
                            }
                        }
                    } else when (section) {
                        Section.ALBUMS -> AlbumGrid(albums, albumError, onCreate = { create = true },
                            onRetry = { revision++ }, onOpen = { album = it })
                        Section.SETTINGS -> SettingsPage(theme, setTheme, requestAccess, openSettings)
                        Section.TRASH -> TrashPage(trashItems, trashSelected.keys, trashError, onRetry = { revision++ }) { item ->
                            if (item.key in trashSelected) trashSelected.remove(item.key) else trashSelected[item.key] = item
                        }
                        Section.SUGGESTIONS -> SuggestionsPage(
                            data = suggestionsData,
                            isLoading = suggestionsLoading,
                            selectedKeys = selected.keys.toSet(),
                            onSelect = { item ->
                                val key = item.uri.toString()
                                if (key in selected) selected.remove(key) else selected[key] = item
                            },
                            onOpenItems = { list, index ->
                                viewingList = list
                                viewing = index
                            },
                            onRefresh = { revision++ }
                        )
                        else -> UnavailablePage(section.label)
                    }
                }
            }
            if (viewing == null) {
                if (selected.isNotEmpty()) {
                    SelectionActions(
                        favoriteLabel = if (section == Section.FAVORITES) "Desfavoritar" else "Favoritar",
                        onShare = { shareMedia(context, selected.values.toList()); selected.clear() },
                        onFavorite = {
                            val source = selected.values.toList()
                            if (section == Section.FAVORITES) vm.removeFavorites(source) else vm.addFavorites(source)
                            selected.clear()
                        },
                        onTrash = {
                            if (!busy) confirmAction = TrashAction.TRASH
                        },
                        onCopy = { moveOperation = false; transfer = false },
                        onMove = { moveOperation = true; transfer = true }
                    )
                } else if (trashSelected.isNotEmpty()) {
                    Surface(tonalElevation = 3.dp) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { trashSelected.clear() }) { Text("Cancelar") }
                            TextButton(enabled = !busy, onClick = { executeTrash(TrashAction.RESTORE) }) { Text("Restaurar") }
                            TextButton(enabled = !busy, onClick = { confirmAction = TrashAction.DELETE }) { Text("Excluir de vez") }
                        }
                    }
                } else if (album == null && section != Section.SEARCH) {
                    BottomNavigation(section, onSection = { navigate(it) }, onMenu = { menu = true })
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 16.dp, vertical = 8.dp))
    }
    confirmAction?.let { action ->
        val count = if (action == TrashAction.TRASH) selected.size else trashSelected.size
        val media = if (action == TrashAction.TRASH) selected.values.toList() else trashSelected.values.map { it.media }
        val itemText = when {
            media.all { !it.isVideo } -> if (count == 1) "1 imagem" else "$count imagens"
            media.all { it.isVideo } -> if (count == 1) "1 vídeo" else "$count vídeos"
            else -> "$count itens"
        }
        GalleryBottomDialog(onDismiss = { confirmAction = null }) {
            Text(when (action) {
                TrashAction.DELETE -> "Excluir $itemText definitivamente?"
                else -> "Mover $itemText para a Lixeira?"
            }, style = MaterialTheme.typography.bodyLarge)
            if (action == TrashAction.DELETE) {
                Spacer(Modifier.height(8.dp))
                Text("Esta ação não pode ser desfeita.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { confirmAction = null }) {
                    Text("Cancelar", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                }
                VerticalDivider(Modifier.height(24.dp), color = MaterialTheme.colorScheme.outlineVariant)
                TextButton(onClick = { confirmAction = null; executeTrash(action) }) {
                    Text(if (action == TrashAction.DELETE) "Excluir de vez" else "Mover para a Lixeira",
                        color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    if (busy && pending == null && runningAction != null) {
        GalleryBottomDialog(onDismiss = {}, dismissible = false) {
            Text(when (runningAction) {
                TrashAction.TRASH -> "Movendo para a Lixeira…"
                TrashAction.RESTORE -> "Restaurando…"
                else -> "Excluindo…"
            }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Text(if (pending != null) "Aguardando autorização do Android…" else "$operationCount item(ns) · Aguarde",
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (menu) {
        ModalBottomSheet(onDismissRequest = { menu = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Text("Mais opções", Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Section.entries.filter { it !in primarySections && it != Section.SEARCH }.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    row.forEach { option ->
                        Row(Modifier.weight(1f).padding(4.dp).clip(RoundedCornerShape(16.dp)).clickable { navigate(option) }
                            .padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            val tone = memoryGalleryIconColor(option.glyph)
                            Box(Modifier.size(40.dp).background(tone.copy(alpha = .12f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center) {
                                GalleryGlyph(option.glyph, tone, Modifier.size(24.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(option.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (transfer != null) {
        val move = transfer == true
        ModalBottomSheet(onDismissRequest = { transfer = null }) {
            Text(if (move) "Mover para álbum" else "Copiar para álbum", Modifier.padding(20.dp),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(onClick = { transfer = null; create = true }) { Text("Criar álbum") }
            if (albumError) Text("Não foi possível carregar os álbuns.", Modifier.padding(16.dp))
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 480.dp)) {
                items(albums.size) { index ->
                    val target = albums[index]
                    ListItem(headlineContent = { Text(target.name) }, supportingContent = { Text(volumeLabel(target.key.volume)) },
                        modifier = Modifier.clickable { destination = target.key; transfer = null })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (create) {
        CreateAlbumDialog(repository.volumes(), onDismiss = { create = false }, onCreate = { name, volume ->
            try {
                val key = repository.create(name, volume)
                revision++; create = false
                if (selected.isNotEmpty()) destination = key
                else { section = Section.ALBUMS; album = null }
            } catch (e: IllegalArgumentException) { scope.launch { snackbar.showSnackbar(e.message ?: "Nome inválido") } }
        })
    }
    val target = destination
    if (target != null) {
        AlertDialog(onDismissRequest = { if (!busy) destination = null },
            title = { Text(if (moveOperation) "Mover mídias?" else "Copiar mídias?") },
            text = { Text("Destino: ${albumName(target)}\n${selected.size} item(ns). O Android pode solicitar autorização.") },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    val source = selected.values.toList()
                    busy = true
                    scope.launch {
                        try {
                            val result = repository.transfer(source, target, moveOperation, authorize)
                            val message = if (result.cancelled) "Operação cancelada."
                                else "${result.succeeded} concluído(s), ${result.failed} pendente(s). Em transferências entre volumes, cópias podem permanecer se a exclusão for recusada."
                            selected.clear()
                            revision++
                            destination = null
                            busy = false
                            snackbar.showSnackbar(message)
                        } catch (e: Exception) {
                            busy = false; destination = null
                            snackbar.showSnackbar("Não foi possível concluir a operação.")
                        }
                    }
                }) { Text(if (busy) "Aguarde…" else "Confirmar") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { destination = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun BottomNavigation(section: Section, onSection: (Section) -> Unit, onMenu: () -> Unit) {
    Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
            (primarySections.map { Triple(it.label, it.glyph, it == section) } +
                Triple("Menu", "menu", section !in primarySections)).forEach { (label, glyph, active) ->
                val item = primarySections.firstOrNull { it.label == label }
                val tone = memoryGalleryIconColor(glyph)
                Column(Modifier.weight(1f).fillMaxHeight().clickable {
                    if (item == null) onMenu() else onSection(item)
                },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(width = 56.dp, height = 32.dp)
                        .background(tone.copy(alpha = if (active) .20f else .08f),
                            RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                        GalleryGlyph(glyph, tone, Modifier.size(24.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                        color = if (active) tone else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun AlbumGrid(albums: List<GalleryAlbum>, error: Boolean, onCreate: () -> Unit,
    onRetry: () -> Unit, onOpen: (GalleryAlbum) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("Álbuns", Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = onCreate) { Icon(Icons.Default.Add, "Criar álbum", tint = memoryGalleryIconColor("albums")) }
        }
        if (error) {
            TextButton(onClick = onRetry) { Text("Falha ao carregar. Tentar novamente") }
        } else if (albums.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Nenhum álbum encontrado.") }
        } else {
            LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                items(albums.size, key = { albums[it].key.volume + ":" + albums[it].key.path }) { index ->
                    val album = albums[index]
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onOpen(album) }) {
                        val cover = album.cover
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            if (cover == null) GalleryGlyph("albums", memoryGalleryIconColor("albums"), Modifier.size(40.dp))
                            else {
                                val context = LocalContext.current
                                val request = remember(cover.uri) {
                                    ImageRequest.Builder(context).data(cover.uri).apply {
                                        if (cover.isVideo) decoderFactory(VideoFrameDecoder.Factory())
                                    }.build()
                                }
                                AsyncImage(request, cover.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                        }
                        Text(album.name, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${album.count} item(ns) · ${volumeLabel(album.key.volume)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateAlbumDialog(volumes: List<String>, onDismiss: () -> Unit, onCreate: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var volume by remember { mutableStateOf(volumes.firstOrNull() ?: "external_primary") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Criar álbum") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Nome do álbum") }, singleLine = true)
                Spacer(Modifier.height(12.dp))
                Text("Armazenamento", style = MaterialTheme.typography.labelLarge)
                volumes.forEach { value ->
                    Row(Modifier.fillMaxWidth().clickable { volume = value }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = value == volume, onClick = { volume = value })
                        Text(volumeLabel(value), Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && volumes.isNotEmpty(),
            onClick = { onCreate(name, volume) }) { Text("Criar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
}

@Composable
private fun SettingsPage(theme: String, setTheme: (String) -> Unit, requestAccess: () -> Unit, openSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Configurações", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Tema", style = MaterialTheme.typography.titleMedium)
        Text("Escolha a aparência da galeria.", color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium)
        listOf("Sistema", "Claro", "Escuro").forEach { option ->
            Row(Modifier.fillMaxWidth().clickable { setTheme(option) }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(theme == option, onClick = { setTheme(option) })
                Text(if (option == "Sistema") "Padrão do sistema" else option, Modifier.padding(start = 8.dp))
            }
        }
        Text("Acesso às mídias", style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = requestAccess) { Text("Gerenciar acesso") }
        ManageMediaSetting()
        TextButton(onClick = openSettings) { Text("Configurações do aplicativo") }
    }
}

@Composable
private fun UnavailablePage(title: String) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Text("Esta opção estará disponível em uma próxima etapa.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun GalleryGlyph(name: String, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ scale(size.width / 24f, size.height / 24f, Offset.Zero) }) {
            val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun line(x: Float, y: Float, a: Float, b: Float) =
                drawLine(color, Offset(x, y), Offset(a, b), strokeWidth = 1.8f, cap = StrokeCap.Round)
            fun path(block: Path.() -> Unit) { drawPath(Path().apply(block), color, style = stroke) }
            when (name) {
                "images" -> {
                    drawRoundRect(color, Offset(3f, 4f), androidx.compose.ui.geometry.Size(18f, 16f),
                        androidx.compose.ui.geometry.CornerRadius(3f), style = stroke)
                    drawCircle(Color(0xFFFFB84D), 1.8f, Offset(15.5f, 8.5f))
                    path { moveTo(4f, 17f); lineTo(9f, 11f); lineTo(13f, 15f); lineTo(16f, 12f); lineTo(20f, 17f) }
                }
                "albums" -> path {
                    moveTo(3f, 7f); quadraticTo(3f, 5f, 5f, 5f); lineTo(10f, 5f); lineTo(12f, 8f)
                    lineTo(19f, 8f); quadraticTo(21f, 8f, 21f, 10f); lineTo(21f, 18f)
                    quadraticTo(21f, 20f, 19f, 20f); lineTo(5f, 20f); quadraticTo(3f, 20f, 3f, 18f); close()
                }
                "menu" -> { line(3f, 6f, 21f, 6f); line(3f, 12f, 21f, 12f); line(3f, 18f, 21f, 18f) }
                "video" -> path { moveTo(7f, 4f); lineTo(20f, 12f); lineTo(7f, 20f); close() }
                "heart" -> path { moveTo(12f, 20f); cubicTo(8f, 16f, 2f, 13f, 3f, 8f)
                    cubicTo(4f, 3f, 10f, 3f, 12f, 8f); cubicTo(15f, 3f, 21f, 3f, 21f, 9f)
                    cubicTo(21f, 13f, 16f, 17f, 12f, 20f); close() }
                "clock" -> { drawCircle(color, 9f, Offset(12f, 12f), style = stroke)
                    line(12f, 7f, 12f, 12f); line(12f, 12f, 16f, 14f) }
                "pin" -> { path { moveTo(12f, 21f); cubicTo(9f, 17f, 4f, 12f, 4f, 9f)
                    cubicTo(4f, 0f, 20f, 0f, 20f, 9f); cubicTo(20f, 12f, 15f, 17f, 12f, 21f); close() }
                    drawCircle(color, 2.5f, Offset(12f, 9f), style = stroke) }
                "trash" -> { line(4f, 7f, 20f, 7f); line(9f, 4f, 15f, 4f)
                    path { moveTo(6f, 8f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 8f) } }
                "spark" -> path { moveTo(12f, 2f); lineTo(15f, 9f); lineTo(22f, 12f); lineTo(15f, 15f)
                    lineTo(12f, 22f); lineTo(9f, 15f); lineTo(2f, 12f); lineTo(9f, 9f); close() }
                "shared" -> { drawCircle(color, 3f, Offset(8f, 8f), style = stroke)
                    drawCircle(color, 2.5f, Offset(17f, 9f), style = stroke)
                    path { moveTo(2f, 19f); quadraticTo(8f, 11f, 14f, 19f); moveTo(14f, 15f); quadraticTo(20f, 14f, 22f, 19f) } }
                else -> { drawCircle(color, 8f, Offset(12f, 12f), style = stroke)
                    drawCircle(color, 3f, Offset(12f, 12f), style = stroke)
                    for (i in 0..3) {
                        val x = if (i < 2) 12f else if (i == 2) 2f else 20f
                        val y = if (i == 0) 2f else if (i == 1) 20f else 12f
                        line(x, y, if (i == 2) 4f else if (i == 3) 22f else x, if (i == 0) 4f else if (i == 1) 22f else y)
                    } }
            }
        }
    }
}
