package br.com.memorygallery.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import br.com.memorygallery.media.CropBounds
import br.com.memorygallery.media.GalleryItem
import br.com.memorygallery.media.ImageEditor
import br.com.memorygallery.media.ImageEdits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun EditorScreen(item: GalleryItem, onCancel: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var source by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    var loadError by remember(item.uri) { mutableStateOf(false) }
    var edits by remember(item.uri) { mutableStateOf(ImageEdits()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var discard by remember { mutableStateOf(false) }
    LaunchedEffect(item.uri) {
        try {
            source = withContext(Dispatchers.IO) { ImageEditor.decode(context, item.uri, 1400, 2_000_000) }
        } catch (_: Exception) { loadError = true }
    }
    val preview by produceState<Bitmap?>(null, source, edits.rotation, edits.brightness, edits.contrast) {
        val bitmap = source ?: return@produceState
        delay(70)
        value = withContext(Dispatchers.Default) { ImageEditor.render(bitmap, edits, crop = false) }
    }
    fun leave() {
        if (!saving) {
            if (edits != ImageEdits()) discard = true else onCancel()
        }
    }
    BackHandler(onBack = { leave() })
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { leave() }) { Icon(Icons.Default.ArrowBack, "Voltar") }
            Text("Editar imagem", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(enabled = source != null && !saving, onClick = {
                saving = true
                val changes = edits
                scope.launch {
                    try {
                        ImageEditor.saveCopy(context, item, changes)
                        onSaved()
                    } catch (_: OutOfMemoryError) {
                        error = "Memória insuficiente para salvar esta imagem."
                    } catch (_: Exception) {
                        error = "Não foi possível salvar a cópia."
                    } finally { saving = false }
                }
            }) { Text(if (saving) "Salvando…" else "Salvar cópia") }
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val bitmap = preview
            when {
                loadError -> Text("Não foi possível abrir esta imagem.")
                bitmap == null -> CircularProgressIndicator()
                else -> CropPreview(bitmap, edits.crop) { edits = edits.copy(crop = it) }
            }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 270.dp).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !saving, onClick = {
                    edits = edits.copy(rotation = (edits.rotation + 90) % 360, crop = CropBounds())
                }) { Text("Girar 90°") }
                TextButton(enabled = !saving, onClick = { edits = edits.copy(crop = CropBounds()) }) { Text("Redefinir corte") }
            }
            Text("Arraste as bordas ou os cantos para cortar.", style = MaterialTheme.typography.bodySmall)
            Text("Brilho · ${edits.brightness.roundToInt()}", style = MaterialTheme.typography.labelLarge)
            Slider(value = edits.brightness, onValueChange = { edits = edits.copy(brightness = it) },
                valueRange = -100f..100f, enabled = !saving)
            Text("Contraste · ${edits.contrast.roundToInt()}", style = MaterialTheme.typography.labelLarge)
            Slider(value = edits.contrast, onValueChange = { edits = edits.copy(contrast = it) },
                valueRange = -100f..100f, enabled = !saving)
            Text("A cópia é salva em Pictures/Memory Gallery, com limite de 12 megapixels.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Descartar alterações?") },
        confirmButton = { TextButton(onClick = onCancel) { Text("Descartar") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Continuar editando") } })
    error?.let { message ->
        AlertDialog(onDismissRequest = { error = null }, title = { Text("Falha ao salvar") }, text = { Text(message) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("Fechar") } })
    }
}

private fun fitted(size: IntSize, width: Int, height: Int): Rect {
    val scale = minOf(size.width.toFloat() / width, size.height.toFloat() / height)
    val w = width * scale
    val h = height * scale
    val x = (size.width - w) / 2
    val y = (size.height - h) / 2
    return Rect(x, y, x + w, y + h)
}

private fun cropRect(image: Rect, crop: CropBounds) = Rect(
    image.left + crop.left * image.width, image.top + crop.top * image.height,
    image.left + crop.right * image.width, image.top + crop.bottom * image.height)

@Composable
private fun CropPreview(bitmap: Bitmap, crop: CropBounds, onCrop: (CropBounds) -> Unit) {
    val latestCrop by rememberUpdatedState(crop)
    val update by rememberUpdatedState(onCrop)
    Box(Modifier.fillMaxSize()) {
        Image(remember(bitmap) { bitmap.asImageBitmap() }, "Prévia da edição", Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit)
        Canvas(Modifier.fillMaxSize().pointerInput(bitmap.width, bitmap.height) {
            var mode = ""
            detectDragGestures(onDragStart = { position ->
                val image = fitted(size, bitmap.width, bitmap.height)
                val rect = cropRect(image, latestCrop)
                val corners = listOf("tl" to rect.topLeft, "tr" to rect.topRight,
                    "bl" to rect.bottomLeft, "br" to rect.bottomRight)
                val nearest = corners.minByOrNull { (it.second - position).getDistance() }
                mode = if (nearest != null && (nearest.second - position).getDistance() < 56.dp.toPx()) nearest.first
                    else if (position.y in rect.top..rect.bottom && abs(position.x - rect.left) < 24.dp.toPx()) "l"
                    else if (position.y in rect.top..rect.bottom && abs(position.x - rect.right) < 24.dp.toPx()) "r"
                    else if (position.x in rect.left..rect.right && abs(position.y - rect.top) < 24.dp.toPx()) "t"
                    else if (position.x in rect.left..rect.right && abs(position.y - rect.bottom) < 24.dp.toPx()) "b"
                    else if (rect.contains(position)) "move" else ""
            }) { change, amount ->
                val image = fitted(size, bitmap.width, bitmap.height)
                if (mode.isNotEmpty() && image.width > 0 && image.height > 0) {
                    val dx = amount.x / image.width
                    val dy = amount.y / image.height
                    val c = latestCrop
                    val minSize = .08f
                    val next = when (mode) {
                        "tl" -> c.copy(left = (c.left + dx).coerceIn(0f, c.right - minSize),
                            top = (c.top + dy).coerceIn(0f, c.bottom - minSize))
                        "tr" -> c.copy(right = (c.right + dx).coerceIn(c.left + minSize, 1f),
                            top = (c.top + dy).coerceIn(0f, c.bottom - minSize))
                        "bl" -> c.copy(left = (c.left + dx).coerceIn(0f, c.right - minSize),
                            bottom = (c.bottom + dy).coerceIn(c.top + minSize, 1f))
                        "br" -> c.copy(right = (c.right + dx).coerceIn(c.left + minSize, 1f),
                            bottom = (c.bottom + dy).coerceIn(c.top + minSize, 1f))
                        "l" -> c.copy(left = (c.left + dx).coerceIn(0f, c.right - minSize))
                        "r" -> c.copy(right = (c.right + dx).coerceIn(c.left + minSize, 1f))
                        "t" -> c.copy(top = (c.top + dy).coerceIn(0f, c.bottom - minSize))
                        "b" -> c.copy(bottom = (c.bottom + dy).coerceIn(c.top + minSize, 1f))
                        else -> {
                            val x = dx.coerceIn(-c.left, 1f - c.right)
                            val y = dy.coerceIn(-c.top, 1f - c.bottom)
                            CropBounds(c.left + x, c.top + y, c.right + x, c.bottom + y)
                        }
                    }
                    update(next)
                    change.consume()
                }
            }
        }) {
            val image = fitted(IntSize(size.width.toInt(), size.height.toInt()), bitmap.width, bitmap.height)
            val rect = cropRect(image, crop)
            val shade = Color.Black.copy(alpha = .55f)
            fun shadeRect(l: Float, t: Float, r: Float, b: Float) {
                if (r > l && b > t) drawRect(shade, Offset(l, t), Size(r - l, b - t))
            }
            shadeRect(image.left, image.top, image.right, rect.top)
            shadeRect(image.left, rect.bottom, image.right, image.bottom)
            shadeRect(image.left, rect.top, rect.left, rect.bottom)
            shadeRect(rect.right, rect.top, image.right, rect.bottom)
            drawRect(Color.White, rect.topLeft, rect.size, style = Stroke(2.dp.toPx()))
            listOf(rect.topLeft, rect.topRight, rect.bottomLeft, rect.bottomRight).forEach {
                drawCircle(Color.White, 5.dp.toPx(), it)
            }
        }
    }
}
