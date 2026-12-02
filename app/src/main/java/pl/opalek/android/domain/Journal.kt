package pl.opalek.android.domain

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

data class Season(
    val id: Long = 0,
    val name: String,
    val initialStock: Int,
    val purchases: Int = 0,
    val active: Boolean = false,
    val createdAt: Instant = Instant.now(),
    val price: FuelPrice? = null,
)

data class Entry(
    val id: Long = 0,
    val seasonId: Long,
    val date: LocalDate,
    val bags: Int,
    val note: String? = null,
    val price: FuelPrice? = null,
    val purchaseId: Long? = null,
) {
    val cost: BigDecimal? get() = price?.costFor(bags)
}

data class SeasonJournal(
    val season: Season,
    val entries: List<Entry>,
    val purchases: List<FuelPurchase> = emptyList(),
)

data class SeasonStats(
    val used: Long,
    val available: Long,
    val remaining: Long,
    val fractionUsed: Double?,
    val lastEntry: LocalDate?,
    val burningDays: Long,
    val daysPerBag: Double?,
    val bagsPerDay: Double?,
    val forecast: LocalDate?,
    val recordedCost: BigDecimal?,
    val entriesWithoutPrice: Int,
) {
    fun isLowStock(thresholdPercent: Int): Boolean =
        remaining < available * (thresholdPercent / 100.0)
}

data class EntryInterval(val entry: Entry, val daysSincePrevious: Long?)

private val entryOrder = compareBy<Entry>({ it.date }, { it.id })

fun List<Entry>.withIntervals(): List<EntryInterval> {
    val sorted = sortedWith(entryOrder)
    return sorted.mapIndexed { index, entry ->
        val previous = sorted.getOrNull(index - 1)
        EntryInterval(entry, previous?.let { ChronoUnit.DAYS.between(it.date, entry.date) })
    }
}

fun SeasonJournal.statistics(): SeasonStats {
    val consumption = entries.filter { it.bags > 0 }
    val used = consumption.sumOf { it.bags.toLong() } + season.purchases
    val delivered = purchases.filterNot { it.inOpeningStock }.sumOf { it.bags.toLong() }
    val available = season.initialStock.toLong() + season.purchases + delivered
    val remaining = available - used
    val first = consumption.minOfOrNull { it.date }
    val last = consumption.maxOfOrNull { it.date }
    val days = if (first != null && last != null) ChronoUnit.DAYS.between(first, last) else 0
    val daysPerBag = if (used != 0L) days.toDouble() / used else null
    val forecast = if (last != null && daysPerBag != null) {
        val offset = remaining * daysPerBag
        // Excel ROUND rounds halves away from zero.
        val rounded = if (offset < 0) -(-offset).roundToLong() else offset.roundToLong()
        val epoch = last.toEpochDay()
        last.plusDays(rounded.coerceIn(LocalDate.MIN.toEpochDay() - epoch, LocalDate.MAX.toEpochDay() - epoch))
    } else {
        null
    }

    val costs = consumption.mapNotNull { it.cost }
    return SeasonStats(
        used = used,
        available = available,
        remaining = remaining,
        fractionUsed = if (available != 0L) used.toDouble() / available else null,
        lastEntry = last,
        burningDays = days,
        daysPerBag = daysPerBag,
        bagsPerDay = if (days != 0L) used.toDouble() / days else null,
        forecast = forecast,
        recordedCost = costs.takeIf { it.isNotEmpty() }?.sumOf { it },
        entriesWithoutPrice = consumption.size - costs.size,
    )
}

fun suggestedSeasonName(today: LocalDate): String {
    val start = if (today.monthValue >= 9) today.year else today.year - 1
    return "$start/${start + 1}"
}
