package pl.opalek.android.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class FuelPriceTest {
    @Test
    fun `bag price multiplies by bags in PLN`() {
        assertEquals(BigDecimal("50.00"), FuelPrice(1_250).costFor(4))
    }

    @Test
    fun `tonne price converts grams and rounds the entire entry to grosze`() {
        assertEquals(BigDecimal("90.00"), FuelPrice(119_999, 25_000).costFor(3))
        assertEquals(BigDecimal("0.01"), FuelPrice(100, 5_000).costFor(1))
        assertEquals(BigDecimal("0.01"), FuelPrice(100, 5_000).costFor(2))
    }

    @Test
    fun `season total sums booked amounts and counts unpriced entries`() {
        val season = Season(id = 1, name = "2026/2027", initialStock = 90, purchases = 12, price = FuelPrice(9_900))
        val date = LocalDate.of(2026, 12, 2)
        val entries = listOf(
            Entry(1, 1, date, 4, price = FuelPrice(1_250)),
            Entry(2, 1, date.plusDays(3), 2, price = FuelPrice(150_000, 25_000)),
            Entry(3, 1, date.plusDays(6), 6),
        )
        val stats = SeasonJournal(season, entries).statistics()
        assertEquals(BigDecimal("125.00"), stats.recordedCost)
        assertEquals(1, stats.entriesWithoutPrice)
        assertEquals(24L, stats.used)
        assertEquals(stats.recordedCost, SeasonJournal(season.copy(price = FuelPrice(50)), entries).statistics().recordedCost)
    }

    @Test
    fun `a free entry counts as priced while a missing price stays unknown`() {
        val season = Season(id = 1, name = "2026/2027", initialStock = 10, price = FuelPrice(100))
        val entry = Entry(1, 1, LocalDate.of(2026, 12, 2), 1)
        val unknown = SeasonJournal(season, listOf(entry)).statistics()
        val free = SeasonJournal(season, listOf(entry.copy(price = FuelPrice(0)))).statistics()
        assertNull(unknown.recordedCost)
        assertEquals(1, unknown.entriesWithoutPrice)
        assertEquals(BigDecimal("0.00"), free.recordedCost)
        assertEquals(0, free.entriesWithoutPrice)
    }
}
