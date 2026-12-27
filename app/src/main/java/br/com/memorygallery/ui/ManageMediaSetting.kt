package br.com.memorygallery.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun ManageMediaSetting() {
    Column(Modifier.fillMaxWidth()) {
        Text("Gerenciamento de mídias", style = MaterialTheme.typography.titleMedium)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Text("O acesso especial está disponível a partir do Android 12. Neste aparelho, o Android pode pedir confirmação a cada operação.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            ManageMediaAccess()
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
@Composable
private fun ManageMediaAccess() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var granted by remember(context) { mutableStateOf(MediaStore.canManageMedia(context)) }
    var unavailable by remember { mutableStateOf(false) }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = MediaStore.canManageMedia(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    Text(if (granted) "Acesso especial concedido." else
        "Permita o acesso especial para reduzir as confirmações do Android ao mover mídias para a Lixeira ou excluí-las.",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    TextButton(onClick = { unavailable = !openManageMediaSettings(context) }) {
        Text(if (granted) "Gerenciar acesso especial" else "Abrir acesso especial")
    }
    if (unavailable) Text("As configurações de acesso especial não estão disponíveis neste aparelho.",
        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

@RequiresApi(Build.VERSION_CODES.S)
private fun openManageMediaSettings(context: Context): Boolean {
    val action = Settings.ACTION_REQUEST_MANAGE_MEDIA
    val specific = Intent(action, Uri.parse("package:${context.packageName}"))
    return try {
        context.startActivity(specific)
        true
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(action))
            true
        } catch (_: ActivityNotFoundException) { false }
        catch (_: SecurityException) { false }
    } catch (_: SecurityException) { false }
}
