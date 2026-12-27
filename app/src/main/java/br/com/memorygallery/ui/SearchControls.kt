@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package br.com.memorygallery.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import br.com.memorygallery.media.pickerDateToLocalRange

@Composable
internal fun SearchControls(query: String, onQuery: (String) -> Unit, day: Pair<Long, Long>?,
    onDay: (Pair<Long, Long>?) -> Unit, onBack: () -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Voltar") }
            Text("Buscar", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
            singleLine = true, leadingIcon = { Icon(Icons.Default.Search, null) },
            label = { Text("Nome ou álbum") })
        Row(verticalAlignment = Alignment.CenterVertically) {
            val label = day?.let {
                Instant.ofEpochMilli(it.first).atZone(ZoneId.systemDefault()).format(
                    DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale("pt", "BR")))
            } ?: "Filtrar por data"
            TextButton(onClick = { picking = true }) {
                Icon(Icons.Default.DateRange, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(label)
            }
            if (day != null) TextButton(onClick = { onDay(null) }) { Text("Limpar data") }
        }
    }
    if (picking) {
        val initial = day?.let {
            Instant.ofEpochMilli(it.first).atZone(ZoneId.systemDefault()).toLocalDate()
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        onDay(pickerDateToLocalRange(utc, ZoneId.systemDefault()))
                    }
                    picking = false
                }) { Text("Aplicar") }
            }, dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancelar") } }) {
            DatePicker(state = state)
        }
    }
}
