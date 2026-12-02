package pl.opalek.android.domain

import java.math.BigDecimal
import java.time.LocalDate

data class FuelPurchase(
    val id: Long = 0,
    val seasonId: Long,
    val date: LocalDate,
    val name: String?,
    val massGrams: Long,
    val bags: Int,
    val paidGrosze: Long,
    val inOpeningStock: Boolean = false,
) {
    init {
        require(massGrams > 0 && bags > 0 && paidGrosze >= 0)
    }

    val tonnes: BigDecimal get() = BigDecimal.valueOf(massGrams, 6)
    val paid: BigDecimal get() = BigDecimal.valueOf(paidGrosze, 2)
    val price: FuelPrice get() = FuelPrice(paidGrosze, lotBags = bags)
}

data class PurchaseTotals(val bags: Long, val tonnes: BigDecimal, val paid: BigDecimal)

fun List<FuelPurchase>.totals(): PurchaseTotals = PurchaseTotals(
    bags = sumOf { it.bags.toLong() },
    tonnes = sumOf { it.tonnes },
    paid = sumOf { it.paid },
)

fun List<FuelPurchase>.newestFirst(): List<FuelPurchase> =
    sortedWith(compareByDescending<FuelPurchase> { it.date }.thenByDescending { it.id })
