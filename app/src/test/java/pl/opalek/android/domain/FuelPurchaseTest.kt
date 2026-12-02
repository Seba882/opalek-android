package pl.opalek.android.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class FuelPurchaseTest {
    private val first = FuelPurchase(
        1, 1, LocalDate.of(2025, 10, 9), "Dostawa A", 750_000, 30, 123_000, inOpeningStock = true,
    )
    private val second = FuelPurchase(
        2, 1, LocalDate.of(2025, 11, 16), "Dostawa B", 1_500_000, 80, 246_900,
    )

    @Test
    fun `delivery increases available bags while initial stock is counted once`() {
        val season = Season(id = 1, name = "2026/2027", initialStock = 30, purchases = 3)
        val entry = Entry(1, 1, second.date, 2, price = second.price, purchaseId = second.id)
        val stats = SeasonJournal(season, listOf(entry), listOf(first, second)).statistics()

        assertEquals(113L, stats.available)
        assertEquals(5L, stats.used)
        assertEquals(108L, stats.remaining)
        assertEquals(BigDecimal("61.73"), stats.recordedCost)
    }

    @Test
    fun `purchase totals include both parties even when one belongs to initial stock`() {
        val purchases = listOf(first, second)
        assertEquals(PurchaseTotals(110, BigDecimal("2.250000"), BigDecimal("3699.00")), purchases.totals())
        assertEquals(listOf(second, first), purchases.newestFirst())
    }

    @Test
    fun `proportional bag prices preserve exact expenses and snapshots`() {
        assertEquals(BigDecimal("41.00"), first.price.costFor(1))
        assertEquals(BigDecimal("30.86"), second.price.costFor(1))
        assertEquals(BigDecimal("61.73"), second.price.costFor(2))
        assertEquals(BigDecimal("2469.00"), second.price.costFor(80))
        val entry = Entry(1, 1, second.date, 2, price = second.price, purchaseId = second.id)
        val season = Season(id = 1, name = "2026/2027", initialStock = 30)
        val correctedPurchase = second.copy(paidGrosze = 253_500)
        assertEquals(
            BigDecimal("61.73"),
            SeasonJournal(season, listOf(entry), listOf(first, correctedPurchase)).statistics().recordedCost,
        )
    }
}
