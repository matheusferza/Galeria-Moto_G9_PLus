@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class)

package br.com.memorygallery.ui

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import br.com.memorygallery.media.GalleryItem
import br.com.memorygallery.viewmodel.GalleryViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.decode.VideoFrameDecoder
import java.text.DateFormat
import java.util.Date
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.launch

private val Light = lightColorScheme(primary = Color(0xFF5146B8), background = Color(0xFFF9F8FF),
    surface = Color(0xFFF9F8FF), secondaryContainer = Color(0xFFE6E1FF), tertiary = Color(0xFF007B80))
private val Dark = darkColorScheme(primary = Color(0xFFC6BFFF), background = Color(0xFF14131A),
    surface = Color(0xFF14131A), tertiary = Color(0xFF65DAD3))

@Composable
fun MemoryGalleryApp(access: Boolean, accessVersion: Int, requestAccess: () -> Unit, openSettings: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("appearance", 0) }
    var theme by remember { mutableStateOf(prefs.getString("theme", "Sistema") ?: "Sistema") }
    val dark = when (theme) { "Escuro" -> true; "Claro" -> false; else -> isSystemInDarkTheme() }
    val activity = LocalActivity.current
    SideEffect {
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light) {
        Surface(Modifier.fillMaxSize()) {
            if (!access) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp),
                    verticalArrangement = Arrangement.Center) {
                    Text("Memory Gallery", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    Text("Permita o acesso às fotos e aos vídeos para ver sua galeria neste aparelho.")
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = requestAccess) { Text("Permitir acesso") }
                    TextButton(onClick = openSettings) { Text("Abrir configurações") }
                }
            } else {
                GalleryHome(accessVersion, requestAccess, openSettings, theme) {
                    theme = it
                    prefs.edit().putString("theme", it).apply()
                }
            }
        }
    }
}

private fun dayLabel(time: Long): String =
    if (time <= 0) "Data desconhecida" else DateFormat.getDateInstance(DateFormat.LONG).format(Date(time))

private data class GridEntry(val index: Int, val header: String? = null)

@Composable
internal fun PhotoGrid(items: LazyPagingItems<GalleryItem>, gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    title: String, selected: Set<String>, onOpen: (Int) -> Unit, onSelect: (GalleryItem) -> Unit,
    requestAccess: () -> Unit, onBack: (() -> Unit)? = null, onSearch: (() -> Unit)? = null) {
    var columns by remember { mutableIntStateOf(3) }
    val compact by remember { derivedStateOf { gridState.firstVisibleItemIndex > 0 } }
    val snapshot = items.itemSnapshotList
    val entries = remember(snapshot) {
        buildList {
            val zone = ZoneId.systemDefault()
            val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.forLanguageTag("pt-BR"))
            var lastDay: LocalDate? = null
            var first = true
            snapshot.items.forEachIndexed { index, item ->
                val day = if (item.dateMillis > 0) Instant.ofEpochMilli(item.dateMillis).atZone(zone).toLocalDate() else null
                if (first || day != lastDay) {
                    add(GridEntry(index, day?.format(formatter) ?: "Data desconhecida"))
                    lastDay = day
                    first = false
                }
                add(GridEntry(index))
            }
        }
    }
    val latestEntries by rememberUpdatedState(entries)
    val latestItems by rememberUpdatedState(snapshot.items)
    val latestSelected by rememberUpdatedState(selected)
    val latestSelect by rememberUpdatedState(onSelect)
    val scope = rememberCoroutineScope()
    val selectionMode = selected.isNotEmpty()
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (!selectionMode && (compact || items.itemCount == 0)) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Voltar") }
            Text(title, Modifier.weight(1f), style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold)
            if (onSearch != null) IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "Buscar", tint = memoryGalleryIconColor("search")) }
        }
        when {
            items.loadState.refresh is LoadState.Loading && items.itemCount == 0 ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            items.loadState.refresh is LoadState.Error && items.itemCount == 0 ->
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Não foi possível acessar as mídias.")
                    TextButton(onClick = { items.retry() }) { Text("Tentar novamente") }
                    TextButton(onClick = requestAccess) { Text("Rever permissões") }
                }
            items.itemCount == 0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(if (title == "Favoritos") "Seus favoritos aparecerão aqui." else "Nenhuma foto ou vídeo encontrado.")
            }
            else -> LazyVerticalGrid(columns = GridCells.Fixed(columns), state = gridState,
                modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                    var accumulated = 1f
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        accumulated = 1f
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } >= 2) {
                                accumulated *= event.calculateZoom()
                                if (accumulated > 1.22f && columns > 2) {
                                    columns--; accumulated = 1f
                                } else if (accumulated < 0.82f && columns < 5) {
                                    columns++; accumulated = 1f
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }.pointerInput(selectionMode, gridState) {
                    if (selectionMode) {
                        val visited = mutableSetOf<String>()
                        fun selectAt(position: Offset) {
                            val hit = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                position.x >= info.offset.x && position.x < info.offset.x + info.size.width &&
                                    position.y >= info.offset.y && position.y < info.offset.y + info.size.height
                            } ?: return
                            val entry = latestEntries.getOrNull(hit.index - if (selectionMode) 0 else 1) ?: return
                            if (entry.header != null) return
                            val item = latestItems.getOrNull(entry.index) ?: return
                            val key = item.uri.toString()
                            if (visited.add(key) && key !in latestSelected) latestSelect(item)
                        }
                        detectDragGesturesAfterLongPress(
                            onDragStart = { visited.clear(); selectAt(it) },
                            onDragEnd = { visited.clear() },
                            onDragCancel = { visited.clear() }
                        ) { change, _ ->
                            change.consume()
                            selectAt(change.position)
                            val height = gridState.layoutInfo.viewportSize.height
                            val edge = 48.dp.toPx()
                            val delta = when {
                                change.position.y < edge -> -18.dp.toPx()
                                change.position.y > height - edge -> 18.dp.toPx()
                                else -> 0f
                            }
                            if (delta != 0f) scope.launch { gridState.scrollBy(delta) }
                        }
                    }
                }, horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!selectionMode) item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Voltar") }
                        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold)
                        if (onSearch != null) IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "Buscar", tint = memoryGalleryIconColor("search")) }
                    }
                }
                items(entries.size, key = { pos ->
                    val entry = entries[pos]
                    if (entry.header != null) "day:${entry.index}" else "media:${snapshot.items[entry.index].id}"
                }, span = { pos -> GridItemSpan(if (entries[pos].header != null) maxLineSpan else 1) }) { pos ->
                    val entry = entries[pos]
                    if (entry.header != null) {
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (selectionMode) {
                                val dayItems = entries.asSequence().drop(pos + 1).takeWhile { it.header == null }
                                    .mapNotNull { snapshot.items.getOrNull(it.index) }.toList()
                                val allSelected = dayItems.isNotEmpty() && dayItems.all { it.uri.toString() in selected }
                                SelectionCircle(allSelected, Modifier.clickable {
                                    dayItems.forEach { item -> if ((item.uri.toString() in selected) == allSelected) onSelect(item) }
                                })
                                Spacer(Modifier.width(16.dp))
                            }
                            Text(entry.header, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        val item = items[entry.index]
                        if (item != null) Thumbnail(item, item.uri.toString() in selected, selectionMode,
                            onClick = { if (selected.isEmpty()) onOpen(entry.index) else onSelect(item) },
                            onLongClick = { onSelect(item) })
                    }
                }
                if (items.loadState.append is LoadState.Error) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(onClick = { items.retry() }) { Text("Carregar mais") }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
internal fun Thumbnail(item: GalleryItem, selected: Boolean, selectionMode: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val context = LocalContext.current
    Box(Modifier.fillMaxWidth().aspectRatio(1f).background(MaterialTheme.colorScheme.secondaryContainer)
        .combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        val request = remember(item.uri) {
            ImageRequest.Builder(context).data(item.uri).apply {
                if (item.isVideo) decoderFactory(VideoFrameDecoder.Factory())
            }.build()
        }
        AsyncImage(request, contentDescription = item.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (item.isVideo) {
            Row(Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = .65f)).padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PlayArrow, "Vídeo", tint = Color.White, modifier = Modifier.size(16.dp))
                Text(formatDuration(item.durationMillis), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (selected) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = .24f)))
        }
        if (selectionMode) SelectionCircle(selected, Modifier.align(Alignment.TopStart).padding(8.dp))
    }
}

@Composable
private fun SelectionCircle(checked: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(28.dp).clip(RoundedCornerShape(50))
        .background(if (checked) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = .24f))
        .then(if (checked) Modifier else Modifier.border(2.dp, Color.White, RoundedCornerShape(50))),
        contentAlignment = Alignment.Center) {
        if (checked) Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
    }
}

private fun formatDuration(ms: Long): String = "%d:%02d".format(ms / 60000, (ms / 1000) % 60)

@Composable
internal fun Viewer(items: LazyPagingItems<GalleryItem>, initial: Int, onClose: () -> Unit,
    isFavorite: (GalleryItem) -> Boolean, onFavorite: (GalleryItem) -> Unit, onEdit: (GalleryItem) -> Unit) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    BackHandler(onBack = onClose)
    val pager = rememberPagerState(initialPage = initial.coerceIn(0, (items.itemCount - 1).coerceAtLeast(0))) { items.itemCount }
    var zoomed by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { zoomed = false }
    val current = if (pager.currentPage < items.itemCount) items.peek(pager.currentPage) else null
    Box(Modifier.fillMaxSize().background(Color.Black)
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var vertical = 0f
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    if (event.changes.size == 1 && !event.changes[0].isConsumed) {
                        vertical += event.changes[0].position.y - event.changes[0].previousPosition.y
                    } else if (event.changes.size > 1) vertical = 0f
                } while (event.changes.any { it.pressed })
                if (vertical < -80.dp.toPx()) details = true
            }
        }) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { page ->
            val item = if (page < items.itemCount) items[page] else null
            if (item != null) {
                if (item.isVideo) {
                    if (page == pager.currentPage) VideoPlayer(item, onRotate = {
                        activity.requestedOrientation = if (activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    })
                } else ZoomImage(item, onZoom = { if (page == pager.currentPage) zoomed = it })
            }
        }
        Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).background(Color.Black.copy(alpha = .45f))
            .displayCutoutPadding().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, "Voltar", tint = Color.White) }
            Text(current?.name ?: "", Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (current != null) {
                if (!current.isVideo) IconButton(onClick = { onEdit(current) }) {
                    Icon(Icons.Default.Edit, "Editar imagem", tint = Color(0xFFFFC36B))
                }
                val favorite = isFavorite(current)
                IconButton(onClick = { onFavorite(current) }) {
                    Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        if (favorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                        tint = if (favorite) Color(0xFFFF78A0) else Color(0xFFFFA9C1))
                }
            }
            IconButton(onClick = { details = true }) { Icon(Icons.Default.Info, "Detalhes", tint = Color(0xFF9DCEFF)) }
        }
    }
    if (details && current != null) {
        AlertDialog(onDismissRequest = { details = false }, title = { Text("Detalhes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(current.name)
                    Text("Data: ${dayLabel(current.dateMillis)}")
                    Text("Tamanho: ${android.text.format.Formatter.formatFileSize(activity, current.size)}")
                    Text("Resolução: ${current.width} × ${current.height}")
                    Text("Pasta: ${current.relativePath.ifEmpty { "Indisponível" }}")
                }
            }, confirmButton = { TextButton(onClick = { details = false }) { Text("Fechar") } })
    }
}

@Composable
internal fun Viewer(items: List<GalleryItem>, initial: Int, onClose: () -> Unit,
    isFavorite: (GalleryItem) -> Boolean, onFavorite: (GalleryItem) -> Unit, onEdit: (GalleryItem) -> Unit) {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    BackHandler(onBack = onClose)
    val pager = rememberPagerState(initialPage = initial.coerceIn(0, (items.size - 1).coerceAtLeast(0))) { items.size }
    var zoomed by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { zoomed = false }
    val current = items.getOrNull(pager.currentPage)
    Box(Modifier.fillMaxSize().background(Color.Black)
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var vertical = 0f
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    if (event.changes.size == 1 && !event.changes[0].isConsumed) {
                        vertical += event.changes[0].position.y - event.changes[0].previousPosition.y
                    } else if (event.changes.size > 1) vertical = 0f
                } while (event.changes.any { it.pressed })
                if (vertical < -80.dp.toPx()) details = true
            }
        }) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { page ->
            val item = items.getOrNull(page)
            if (item != null) {
                if (item.isVideo) {
                    if (page == pager.currentPage) VideoPlayer(item, onRotate = {
                        activity.requestedOrientation = if (activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    })
                } else ZoomImage(item, onZoom = { if (page == pager.currentPage) zoomed = it })
            }
        }
        Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).background(Color.Black.copy(alpha = .45f))
            .displayCutoutPadding().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Default.ArrowBack, "Voltar", tint = Color.White) }
            Text(current?.name ?: "", Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (current != null) {
                if (!current.isVideo) IconButton(onClick = { onEdit(current) }) {
                    Icon(Icons.Default.Edit, "Editar imagem", tint = Color(0xFFFFC36B))
                }
                val favorite = isFavorite(current)
                IconButton(onClick = { onFavorite(current) }) {
                    Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        if (favorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                        tint = if (favorite) Color(0xFFFF78A0) else Color(0xFFFFA9C1))
                }
            }
            IconButton(onClick = { details = true }) { Icon(Icons.Default.Info, "Detalhes", tint = Color(0xFF9DCEFF)) }
        }
    }
    if (details && current != null) {
        AlertDialog(onDismissRequest = { details = false }, title = { Text("Detalhes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(current.name)
                    Text("Data: ${dayLabel(current.dateMillis)}")
                    Text("Tamanho: ${android.text.format.Formatter.formatFileSize(activity, current.size)}")
                    Text("Resolução: ${current.width} × ${current.height}")
                    Text("Pasta: ${current.relativePath.ifEmpty { "Indisponível" }}")
                }
            }, confirmButton = { TextButton(onClick = { details = false }) { Text("Fechar") } })
    }
}

@Composable
private fun ZoomImage(item: GalleryItem, onZoom: (Boolean) -> Unit) {
    val context = LocalContext.current
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }
    val request = remember(item.uri) { ImageRequest.Builder(context).data(item.uri).size(2560).build() }
    Box(Modifier.fillMaxSize()
        .pointerInput(item.id) {
            detectTapGestures(onDoubleTap = {
                scale = if (scale > 1f) 1f else 2f
                offset = Offset.Zero
                onZoom(scale > 1f)
            })
        }
        .pointerInput(item.id) {
            detectTransformGestures { _, pan, zoom, _ ->
                val next = (scale * zoom).coerceIn(1f, 5f)
                val maxX = size.width * (next - 1) / 2
                val maxY = size.height * (next - 1) / 2
                offset = if (next == 1f) Offset.Zero else Offset(
                    (offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY))
                scale = next
                onZoom(next > 1f)
            }
        }, contentAlignment = Alignment.Center) {
        AsyncImage(request, item.name, Modifier.fillMaxSize().graphicsLayer {
            scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
        }, contentScale = ContentScale.Fit)
    }
}
