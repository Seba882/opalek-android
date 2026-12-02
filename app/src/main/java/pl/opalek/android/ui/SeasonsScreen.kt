package pl.opalek.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.opalek.android.R
import pl.opalek.android.domain.Season
import pl.opalek.android.domain.SeasonJournal
import pl.opalek.android.domain.suggestedSeasonName

@Composable
fun SeasonsScreen(
    journals: List<SeasonJournal>,
    onCreate: () -> Unit,
    onEdit: (Long) -> Unit,
    onActivate: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var deleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Button(
                onClick = onCreate,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { AppIcon(R.drawable.ic_plus); Text("Nowy sezon", modifier = Modifier.padding(start = 8.dp)) }
        }
        if (journals.isEmpty()) item {
            EmptyMessage("Brak sezonów", "Dodaj pierwszy sezon, aby zacząć zapisywać zużycie opału.")
        }
        items(journals, key = { it.season.id }) { journal ->
            val season = journal.season
            Surface(
                color = if (season.active) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(season.name, style = MaterialTheme.typography.titleLarge)
                            if (season.active) Text("Aktywny sezon", style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(onClick = { deleteId = season.id }) {
                            AppIcon(R.drawable.ic_trash, "Usuń sezon ${season.name}")
                        }
                    }
                    Text("Zapas ${bagsLabel(season.initialStock.toLong())} · Dokupione ${polishInteger(season.purchases.toLong())}")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { onEdit(season.id) }) { Text("Edytuj") }
                        if (!season.active) {
                            TextButton(onClick = { onActivate(season.id) }) { Text("Ustaw aktywny") }
                        }
                    }
                }
            }
        }
    }
    val deleting = journals.firstOrNull { it.season.id == deleteId }
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text("Usunąć sezon ${deleting.season.name}?") },
            text = { Text("Z sezonem zostaną usunięte wszystkie jego wpisy. Tej operacji nie można cofnąć.") },
            dismissButton = { TextButton(onClick = { deleteId = null }) { Text("Anuluj") } },
            confirmButton = {
                TextButton(onClick = { onDelete(deleting.season.id); deleteId = null }) { Text("Usuń") }
            },
        )
    }
}

@Composable
fun SeasonEditor(
    season: Season?,
    unpricedEntries: Int,
    onDismiss: () -> Unit,
    onSave: (Season, Boolean, (Boolean) -> Unit) -> Unit,
) {
    val today = currentDate()
    var name by rememberSaveable(season?.id) { mutableStateOf(season?.name ?: suggestedSeasonName(today)) }
    var stock by rememberSaveable(season?.id) { mutableStateOf(season?.initialStock?.toString().orEmpty()) }
    var purchases by rememberSaveable(season?.id) { mutableStateOf((season?.purchases ?: 0).toString()) }
    var saving by remember { mutableStateOf(false) }
    var priceInput by rememberFuelPriceInput(season?.id, season?.price)
    var applyPrice by rememberSaveable(season?.id) { mutableStateOf(false) }
    val price = priceInput.price
    val canBackfill = price != null && unpricedEntries > 0
    val stockCount = stock.toIntOrNull()
    val purchaseCount = if (purchases.isEmpty()) 0 else purchases.toIntOrNull()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (season == null) "Nowy sezon" else "Edytuj sezon") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Nazwa sezonu") }, singleLine = true)
                OutlinedTextField(
                    stock, { stock = it.filter(Char::isDigit) }, label = { Text("Zapas początkowy (worki)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                    isError = stock.isNotEmpty() && stockCount == null,
                )
                if (season != null) {
                    OutlinedTextField(
                        purchases, { purchases = it.filter(Char::isDigit) },
                        label = { Text("Dokupione worki (poza wpisami)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                        isError = purchaseCount == null,
                    )
                } else {
                    Text("Nowy sezon stanie się aktywny.")
                }
                FuelPriceFields(priceInput) { priceInput = it }
                if (canBackfill) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(value = applyPrice, role = Role.Checkbox, onValueChange = { applyPrice = it }),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = applyPrice, onCheckedChange = null)
                        Text("Uzupełnij cenę w starszych wpisach ($unpricedEntries)")
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Anuluj") } },
        confirmButton = {
            TextButton(
                enabled = !saving && name.isNotBlank() && stockCount != null && purchaseCount != null && priceInput.valid,
                onClick = {
                    if (stockCount != null && purchaseCount != null && priceInput.valid) {
                        saving = true
                        val updated = season?.copy(
                            name = name.trim(), initialStock = stockCount, purchases = purchaseCount, price = price,
                        ) ?: Season(name = name.trim(), initialStock = stockCount, price = price)
                        onSave(updated, canBackfill && applyPrice) { success ->
                            saving = false
                            if (success) onDismiss()
                        }
                    }
                },
            ) { Text("Zapisz") }
        },
    )
}
