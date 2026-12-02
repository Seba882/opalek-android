package pl.opalek.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.opalek.android.domain.FuelPrice
import java.math.BigDecimal

internal enum class FuelPriceUnit(val label: String) {
    NONE("Bez ceny"),
    BAG("Za worek"),
    TONNE("Za tonę"),
}

internal data class FuelPriceInput(
    val unit: FuelPriceUnit,
    val amountText: String,
    val weightText: String,
) {
    val amountGrosze: Long? get() = scaledInteger(amountText, 2)
    val bagWeightGrams: Int? get() = scaledInteger(weightText, 3)?.takeIf { it in 1..Int.MAX_VALUE.toLong() }?.toInt()

    val price: FuelPrice?
        get() {
            val amount = amountGrosze ?: return null
            return when (unit) {
                FuelPriceUnit.NONE -> null
                FuelPriceUnit.BAG -> FuelPrice(amount)
                FuelPriceUnit.TONNE -> bagWeightGrams?.let { FuelPrice(amount, it) }
            }
        }

    val valid: Boolean get() = unit == FuelPriceUnit.NONE || price != null

    companion object {
        fun from(price: FuelPrice?): FuelPriceInput {
            val unit = when {
                price == null -> FuelPriceUnit.NONE
                price.bagWeightGrams == null -> FuelPriceUnit.BAG
                else -> FuelPriceUnit.TONNE
            }
            return FuelPriceInput(
                unit,
                price?.let { inputDecimal(it.amountGrosze, 2) }.orEmpty(),
                price?.bagWeightGrams?.let { inputDecimal(it.toLong(), 3) }.orEmpty(),
            )
        }

        val Saver = listSaver<FuelPriceInput, String>(
            save = { listOf(it.unit.name, it.amountText, it.weightText) },
            restore = { FuelPriceInput(FuelPriceUnit.valueOf(it[0]), it[1], it[2]) },
        )
    }
}

internal fun inputDecimal(value: Long, scale: Int): String =
    BigDecimal.valueOf(value, scale).stripTrailingZeros().toPlainString().replace('.', ',')

internal fun scaledInteger(raw: String, scale: Int): Long? {
    val text = raw.trim().replace(',', '.')
    if (text.isEmpty() || text.length > 24 || text.any { it !in '0'..'9' && it != '.' }) return null
    val value = text.toBigDecimalOrNull() ?: return null
    if (value.scale() > scale) return null
    return try {
        value.movePointRight(scale).longValueExact()
    } catch (_: ArithmeticException) {
        null
    }
}

@Composable
internal fun rememberFuelPriceInput(id: Long?, price: FuelPrice?): MutableState<FuelPriceInput> =
    rememberSaveable(id, stateSaver = FuelPriceInput.Saver) { mutableStateOf(FuelPriceInput.from(price)) }

@Composable
internal fun FuelPriceFields(input: FuelPriceInput, onInput: (FuelPriceInput) -> Unit) {
    val tonne = input.unit == FuelPriceUnit.TONNE
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Cena opału", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FuelPriceUnit.entries.forEach { unit ->
                FilterChip(
                    selected = input.unit == unit,
                    onClick = {
                        if (input.unit != unit) onInput(input.copy(unit = unit, amountText = ""))
                    },
                    label = { Text(unit.label) },
                )
            }
        }
        if (input.unit != FuelPriceUnit.NONE) {
            val invalid = input.amountText.isNotBlank() && input.amountGrosze == null
            OutlinedTextField(
                value = input.amountText,
                onValueChange = { onInput(input.copy(amountText = it)) },
                label = { Text(if (tonne) "Cena za tonę (zł)" else "Cena za worek (zł)") },
                isError = invalid,
                supportingText = if (invalid) ({ Text("Wpisz kwotę z dokładnością do dwóch miejsc po przecinku.") }) else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (tonne) {
            val invalid = input.weightText.isNotBlank() && input.bagWeightGrams == null
            OutlinedTextField(
                value = input.weightText,
                onValueChange = { onInput(input.copy(weightText = it)) },
                label = { Text("Masa jednego worka (kg)") },
                isError = invalid,
                supportingText = if (invalid) ({ Text("Wpisz dodatnią masę z dokładnością do trzech miejsc po przecinku.") }) else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
