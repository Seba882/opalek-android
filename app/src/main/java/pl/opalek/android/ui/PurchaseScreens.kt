package pl.opalek.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import pl.opalek.android.domain.FuelPrice
import pl.opalek.android.domain.FuelPurchase
import java.time.LocalDate

@Composable
internal fun PurchaseCard(
    purchase: FuelPurchase,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val details: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(purchase.date.polishDate(), style = MaterialTheme.typography.titleMedium)
                purchase.name?.let { Text(it, color = colors.onSurfaceVariant) }
                Text("${tonnesLabel(purchase.tonnes)} · ${bagsLabel(purchase.bags.toLong())}")
                if (purchase.inOpeningStock) {
                    Text("Ujęty w zapasie początkowym", style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                }
                Text(polishMoney(purchase.paid), style = MaterialTheme.typography.titleMedium)
            }
            if (onDelete != null) IconButton(onClick = onDelete) {
                AppIcon(R.drawable.ic_trash, "Usuń zakup z ${purchase.date.polishDate()}")
            }
        }
    }
    if (onEdit == null) {
        Surface(color = colors.surfaceContainerLow, shape = shape, content = details)
    } else {
        Surface(onClick = onEdit, color = colors.surfaceContainerLow, shape = shape, content = details)
    }
}

@Composable
internal fun PurchasePicker(
    purchases: List<FuelPurchase>,
    selected: FuelPurchase?,
    onSelect: (Long?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                selected?.let { "Partia z ${it.date.polishDate()}" + (it.name?.let { name -> " · $name" } ?: "") }
                    ?: "Partia opału",
                modifier = Modifier.weight(1f),
            )
            AppIcon(R.drawable.ic_chevron)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Bez przypisanej partii") },
                onClick = {
                    expanded = false
                    onSelect(null)
                },
            )
            purchases.forEach { purchase ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text("${purchase.date.polishDate()} · ${purchase.name ?: "Zakup opału"}")
                            Text(
                                "${bagsLabel(purchase.bags.toLong())} · ${polishMoney(purchase.paid)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(purchase.id)
                    },
                )
            }
        }
    }
}

@Composable
internal fun PurchaseEditor(
    seasonId: Long,
    purchase: FuelPurchase?,
    onDismiss: () -> Unit,
    onSave: (FuelPurchase, (Boolean) -> Unit) -> Unit,
) {
    val today = currentDate()
    var epochDay by rememberSaveable(seasonId, purchase?.id) {
        mutableStateOf((purchase?.date ?: today).toEpochDay())
    }
    val date = LocalDate.ofEpochDay(epochDay)
    var name by rememberSaveable(seasonId, purchase?.id) { mutableStateOf(purchase?.name.orEmpty()) }
    var massText by rememberSaveable(seasonId, purchase?.id) {
        mutableStateOf(purchase?.let { inputDecimal(it.massGrams, 6) }.orEmpty())
    }
    var bagsText by rememberSaveable(seasonId, purchase?.id) { mutableStateOf(purchase?.bags?.toString().orEmpty()) }
    var paidText by rememberSaveable(seasonId, purchase?.id) {
        mutableStateOf(purchase?.let { inputDecimal(it.paidGrosze, 2) }.orEmpty())
    }
    var openingStock by rememberSaveable(seasonId, purchase?.id) {
        mutableStateOf(purchase?.inOpeningStock == true)
    }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val grams = scaledInteger(massText, 6)?.takeIf { it > 0 }
    val bags = bagsText.trim().toIntOrNull()?.takeIf { it > 0 }
    val paid = scaledInteger(paidText, 2)

    AlertDialog(
        title = { Text(if (purchase == null) "Dodaj zakup" else "Edytuj zakup") },
        onDismissRequest = { if (!saving) onDismiss() },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Data zakupu · ${date.polishDate()}")
                }
                OutlinedTextField(
                    name, { name = it }, label = { Text("Nazwa opału (opcjonalnie)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    massText, { massText = it }, label = { Text("Ilość (t)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = massText.isNotBlank() && grams == null,
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    bagsText, { bagsText = it }, label = { Text("Liczba worków") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = bagsText.isNotBlank() && bags == null,
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    paidText, { paidText = it }, label = { Text("Cena całej dostawy (zł)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = paidText.isNotBlank() && paid == null,
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                if (paid != null && bags != null) {
                    val pricePerBag = FuelPrice(paid, lotBags = bags).costFor(1)
                    Text("Cena worka w przybliżeniu ${polishMoney(pricePerBag)}")
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(openingStock, role = Role.Checkbox, onValueChange = { openingStock = it }),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = openingStock, onCheckedChange = null)
                    Text("Ujęty w zapasie początkowym")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Anuluj") } },
        confirmButton = {
            TextButton(
                enabled = !saving && grams != null && bags != null && paid != null,
                onClick = {
                    if (grams != null && bags != null && paid != null) {
                        saving = true
                        val updated = FuelPurchase(
                            purchase?.id ?: 0, seasonId, date, name.trim().ifEmpty { null },
                            grams, bags, paid, openingStock,
                        )
                        onSave(updated) { success ->
                            saving = false
                            if (success) onDismiss()
                        }
                    }
                },
            ) { Text("Zapisz") }
        },
    )
    if (pickingDate) {
        JournalDatePicker(date, "Data zakupu", onDismiss = { pickingDate = false }) {
            epochDay = it.toEpochDay()
            pickingDate = false
        }
    }
}
