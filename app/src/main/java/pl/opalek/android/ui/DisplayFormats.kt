package pl.opalek.android.ui

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val polish = Locale.forLanguageTag("pl-PL")
private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu", polish)

fun LocalDate?.polishDate(): String = this?.format(dateFormat) ?: "—"

fun polishInteger(value: Long): String = NumberFormat.getIntegerInstance(polish).format(value)

fun polishDecimal(value: Double?, digits: Int): String =
    value?.let {
        NumberFormat.getNumberInstance(polish).apply {
            minimumFractionDigits = digits
            maximumFractionDigits = digits
            roundingMode = RoundingMode.HALF_UP
        }.format(BigDecimal.valueOf(it))
    } ?: "—"

internal fun tonnesLabel(value: BigDecimal): String {
    val amount = NumberFormat.getNumberInstance(polish).apply { maximumFractionDigits = 6 }.format(value)
    return "$amount t"
}

fun polishMoney(value: BigDecimal?): String =
    value?.let { NumberFormat.getCurrencyInstance(polish).format(it) } ?: "—"

fun polishPercent(value: Double?): String =
    value?.let { "${polishDecimal(it * 100, 1)}%" } ?: "—"

fun bagsLabel(bags: Long): String {
    val unit = when {
        bags == 1L -> "worek"
        bags % 10 in 2..4 && bags % 100 !in 12..14 -> "worki"
        else -> "worków"
    }
    return "${polishInteger(bags)} $unit"
}

fun dayLabel(days: Long): String = "${polishInteger(days)} ${if (days == 1L) "dzień" else "dni"}"
