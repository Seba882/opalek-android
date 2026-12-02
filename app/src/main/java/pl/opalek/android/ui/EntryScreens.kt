@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package pl.opalek.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.opalek.android.R
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPurchase
import pl.opalek.android.domain.newestFirst
import pl.opalek.android.domain.SeasonJournal
import pl.opalek.android.domain.withIntervals
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun HistoryScreen(
    journals: List<SeasonJournal>,
    selectedId: Long?,
    onSeason: (Long) -> Unit,
    onEdit: (Entry) -> Unit,
    onDelete: (Long) -> Unit,
    onAddPurchase: (Long) -> Unit,
    onEditPurchase: (FuelPurchase) -> Unit,
    onDeletePurchase: (Long) -> Unit,
) {
    var showPurchases by rememberSaveable { mutableStateOf(false) }
    var deletePurchaseId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selected = journals.firstOrNull { it.season.id == selectedId }
        ?: journals.firstOrNull { it.season.active }
        ?: journals.firstOrNull()
    val history = remember(selected) { selected?.entries?.withIntervals()?.asReversed().orEmpty() }
    val purchases = remember(selected) { selected?.purchases?.newestFirst().orEmpty() }
    val purchaseById = remember(purchases) { purchases.associateBy { it.id } }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { SectionTitle("Historia sezonu") }
        if (selected != null) {
            item { SeasonPicker(journals, selected, onSeason) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!showPurchases, { showPurchases = false }, { Text("Zużycie") })
                    FilterChip(showPurchases, { showPurchases = true }, { Text("Zakupy") })
                }
            }
        }
        if (showPurchases && selected != null) {
            item {
                Button(
                    onClick = { onAddPurchase(selected.season.id) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    AppIcon(R.drawable.ic_plus)
                    Spacer(Modifier.width(8.dp))
                    Text("Dodaj zakup")
                }
            }
            if (purchases.isEmpty()) {
                item {
                    EmptyMessage("Brak zakupów", "Dodaj dostawę, żeby zapisać wydatek i uzupełnić zapas sezonu.")
                }
            }
            items(purchases, key = { "purchase-${it.id}" }) { purchase ->
                PurchaseCard(
                    purchase = purchase,
                    onEdit = { onEditPurchase(purchase) },
                    onDelete = { deletePurchaseId = purchase.id },
                )
            }
            return@LazyColumn
        }
        if (history.isEmpty()) {
            item { EmptyMessage("Brak wpisów", "Nowe wpisy dodane w tym sezonie pojawią się tutaj.") }
        }
        items(history, key = { it.entry.id }) { (entry, interval) ->
            val dismiss = rememberSwipeToDismissBoxState()
            val scope = rememberCoroutineScope()
            SwipeToDismissBox(
                state = dismiss,
                enableDismissFromStartToEnd = false,
                onDismiss = { direction ->
                    if (direction == SwipeToDismissBoxValue.EndToStart) {
                        scope.launch {
                            dismiss.snapTo(SwipeToDismissBoxValue.Settled)
                            onDelete(entry.id)
                        }
                    }
                },
                backgroundContent = {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(Modifier.padding(end = 20.dp), contentAlignment = Alignment.CenterEnd) {
                            AppIcon(R.drawable.ic_trash, tint = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                },
            ) {
                Surface(
                    onClick = { onEdit(entry) },
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().semantics {
                        customActions = listOf(CustomAccessibilityAction("Usuń wpis") {
                            onDelete(entry.id)
                            true
                        })
                    },
                ) {
                    EntryDetails(
                        entry, interval, showArrow = true, purchase = purchaseById[entry.purchaseId],
                    )
                }
            }
        }
    }

    val deleting = purchaseById[deletePurchaseId]
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deletePurchaseId = null },
            title = { Text("Usunąć zakup z ${deleting.date.polishDate()}?") },
            text = { Text("Dostawa zniknie z wydatków sezonu. Powiązane wpisy zużycia zachowają zapisany koszt.") },
            dismissButton = { TextButton(onClick = { deletePurchaseId = null }) { Text("Anuluj") } },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePurchase(deleting.id)
                    deletePurchaseId = null
                }) { Text("Usuń") }
            },
        )
    }
}

@Composable
private fun SeasonPicker(journals: List<SeasonJournal>, selected: SeasonJournal, onSelect: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text("Sezon ${selected.season.name}", modifier = Modifier.weight(1f))
            AppIcon(R.drawable.ic_chevron)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            journals.forEach { journal ->
                DropdownMenuItem(
                    text = { Text(journal.season.name + if (journal.season.active) " · aktywny" else "") },
                    onClick = {
                        onSelect(journal.season.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
internal fun EntryRowContent(entry: Entry, interval: Long?) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) { EntryDetails(entry, interval, showArrow = false) }
}

@Composable
private fun EntryDetails(
    entry: Entry,
    interval: Long?,
    showArrow: Boolean,
    purchase: FuelPurchase? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(entry.date.polishDate(), style = MaterialTheme.typography.titleMedium)
            if (interval != null) {
                Text(
                    "+${dayLabel(interval)} od poprzedniego wpisu",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showArrow) {
                val cost = entry.cost
                Text(
                    if (cost == null) "Bez ceny" else "Koszt: ${polishMoney(cost)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (purchase != null) {
                Text("Partia z ${purchase.date.polishDate()}" + (purchase.name?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (entry.note != null) {
                Text(entry.note, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            bagsLabel(entry.bags.toLong()),
            style = MaterialTheme.typography.labelLarge,
        )
        if (showArrow) AppIcon(R.drawable.ic_forward)
    }
}

@Composable
fun EntryEditor(
    journal: SeasonJournal,
    entry: Entry?,
    initialBags: Int,
    onDismiss: () -> Unit,
    onSave: (Entry, (Boolean) -> Unit) -> Unit,
) {
    val today = currentDate()
    var bags by rememberSaveable(journal.season.id, entry?.id) { mutableIntStateOf(entry?.bags ?: initialBags) }
    var epochDay by rememberSaveable(journal.season.id, entry?.id) {
        mutableStateOf((entry?.date ?: today).toEpochDay())
    }
    var note by rememberSaveable(journal.season.id, entry?.id) { mutableStateOf(entry?.note.orEmpty()) }
    var editingPrice by rememberSaveable(entry?.id) { mutableStateOf(false) }
    var chosenPurchaseId by rememberSaveable(journal.season.id, entry?.id) { mutableStateOf(entry?.purchaseId) }
    var priceInput by rememberFuelPriceInput(entry?.id, entry?.price?.takeIf { it.lotBags == null })
    val purchases = remember(journal.purchases) { journal.purchases.newestFirst() }
    val purchase = purchases.firstOrNull { it.id == chosenPurchaseId }
    val price = when {
        purchase != null && entry?.purchaseId == purchase.id -> entry.price
        purchase != null -> purchase.price
        editingPrice -> priceInput.price
        entry == null || entry.purchaseId != null -> journal.season.price
        else -> entry.price
    }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(epochDay)
    val yesterday = today.minusDays(1)
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))

    ModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }, sheetState = sheet) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(if (entry != null) "Edytuj wpis" else "Wsypałem worki")
            Text("Liczba worków", style = MaterialTheme.typography.titleMedium)
            repeat(2) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(4) { index ->
                        val count = row * 4 + index + 1
                        FilterChip(
                            selected = bags == count, onClick = { bags = count },
                            label = {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(count.toString())
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                .semantics { contentDescription = bagsLabel(count.toLong()) },
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { bags-- }, enabled = bags > 1) {
                    AppIcon(R.drawable.ic_minus, "Odejmij jeden worek")
                }
                Text(
                    bagsLabel(bags.toLong()), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                IconButton(onClick = { bags++ }, enabled = bags < Int.MAX_VALUE) {
                    AppIcon(R.drawable.ic_plus, "Dodaj jeden worek")
                }
            }
            if (purchases.isNotEmpty()) {
                PurchasePicker(purchases, purchase) { id ->
                    chosenPurchaseId = id
                    editingPrice = false
                }
            }
            if (price != null) {
                Text("Koszt wpisu: ${polishMoney(price.costFor(bags))}", style = MaterialTheme.typography.titleMedium)
            }
            Text("Data · ${date.polishDate()}", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(date == today, { epochDay = today.toEpochDay() }, { Text("Dziś") },
                    modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(date == yesterday, { epochDay = yesterday.toEpochDay() }, { Text("Wczoraj") },
                    modifier = Modifier.heightIn(min = 48.dp))
                FilterChip(date != today && date != yesterday, { pickingDate = true }, { Text("Inna data…") },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
            if (date.isAfter(today)) Warning("Wybrana data jest w przyszłości.")
            if (journal.entries.any { it.date == date && it.id != entry?.id }) {
                Warning("W tym dniu jest już wpis dla tego sezonu.")
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Notatka (opcjonalnie)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            if (entry != null && purchase == null) {
                if (editingPrice) {
                    FuelPriceFields(priceInput) { priceInput = it }
                } else {
                    TextButton(onClick = { editingPrice = true }) {
                        Text(if (entry.price == null) "Ustaw cenę wpisu" else "Zmień cenę wpisu")
                    }
                }
            }
            Button(
                onClick = {
                    saving = true
                    val updated = Entry(
                        id = entry?.id ?: 0,
                        seasonId = journal.season.id,
                        date = date,
                        bags = bags,
                        note = note.trim().ifEmpty { null },
                        price = price,
                        purchaseId = purchase?.id,
                    )
                    onSave(updated) { success ->
                        saving = false
                        if (success) onDismiss()
                    }
                },
                enabled = !saving && bags > 0 && (!editingPrice || priceInput.valid),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(if (saving) "Zapisywanie…" else "Zapisz") }
        }
    }

    if (pickingDate) {
        JournalDatePicker(date, "Data wpisu", onDismiss = { pickingDate = false }) {
            epochDay = it.toEpochDay()
            pickingDate = false
        }
    }
}

@Composable
internal fun JournalDatePicker(
    date: LocalDate,
    title: String,
    onDismiss: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        yearRange = minOf(1900, date.year)..maxOf(2100, date.year),
    )
    val value = picker.selectedDateMillis?.let {
        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
    }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(enabled = value != null, onClick = { value?.let(onSelect) }) { Text("Wybierz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    ) {
        DatePicker(
            state = picker,
            title = { Text(title, modifier = Modifier.padding(start = 24.dp, top = 16.dp)) },
            headline = {
                Text(value.polishDate(), modifier = Modifier.padding(start = 24.dp),
                    style = MaterialTheme.typography.headlineMedium)
            },
        )
    }
}

@Composable
private fun Warning(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(R.drawable.ic_warning, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(8.dp))
        Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
}
