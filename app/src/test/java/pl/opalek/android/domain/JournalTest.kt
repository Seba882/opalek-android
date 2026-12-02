package pl.opalek.android.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.opalek.android.ui.polishDate
import pl.opalek.android.ui.polishDecimal
import pl.opalek.android.ui.polishPercent
import java.time.LocalDate

class JournalTest {
    @Test
    fun `history matches all five Excel reference seasons`() {
        val references = listOf(
            Reference("2022/2023", 80, 72, 8, "90,0%", 135, "1,9", "0,53", "02.04.2023"),
            Reference("2023/2024", 123, 89, 34, "72,4%", 188, "2,1", "0,47", "23.04.2024"),
            Reference("2024/2025", 132, 92, 40, "69,7%", 175, "1,9", "0,53", "06.04.2025"),
            Reference("2025/2026", 102, 102, 0, "100,0%", 172, "1,7", "0,59", "16.04.2026"),
            Reference("2026/2027", 90, 25, 65, "27,8%", 35, "1,4", "0,71", "29.11.2026"),
        )

        val journals = HistoricalData.journals()
        assertEquals(listOf(12, 17, 18, 19, 4), journals.map { it.entries.size })
        assertEquals("2026/2027", journals.single { it.season.active }.season.name)
        assertEquals(references.map { it.name }, journals.map { it.season.name })

        journals.zip(references).forEach { (journal, expected) ->
            val stats = journal.statistics()
            assertEquals(expected.name, expected.available, stats.available)
            assertEquals(expected.name, expected.used, stats.used)
            assertEquals(expected.name, expected.remaining, stats.remaining)
            assertEquals(expected.name, expected.percent, polishPercent(stats.fractionUsed))
            assertEquals(expected.name, expected.days, stats.burningDays)
            assertEquals(expected.name, expected.daysPerBag, polishDecimal(stats.daysPerBag, 1))
            assertEquals(expected.name, expected.bagsPerDay, polishDecimal(stats.bagsPerDay, 2))
            assertEquals(expected.name, expected.lastEntry, stats.lastEntry.polishDate())
        }
        assertEquals("28.02.2027", journals.last().statistics().forecast.polishDate())
        assertEquals("16.04.2026", journals[3].statistics().forecast.polishDate())
        assertEquals(listOf(null, 10L, 12L, 13L), journals.last().entries.withIntervals().map { it.daysSincePrevious })
    }

    @Test
    fun `purchases without a date count towards both sides of stock`() {
        val stats = journal(stock = 10, purchases = 2).statistics()
        assertEquals(12L, stats.available)
        assertEquals(2L, stats.used)
        assertEquals(10L, stats.remaining)
        assertEquals(1.0 / 6.0, stats.fractionUsed!!, 0.0)
        assertNull(stats.lastEntry)
        assertEquals(0L, stats.burningDays)
        assertEquals(0.0, stats.daysPerBag!!, 0.0)
        assertNull(stats.bagsPerDay)
        assertNull(stats.forecast)
    }

    @Test
    fun `empty season avoids dividing by zero`() {
        val stats = journal(stock = 0).statistics()
        assertEquals(0L, stats.remaining)
        assertNull(stats.fractionUsed)
        assertNull(stats.lastEntry)
        assertEquals(0L, stats.burningDays)
        assertNull(stats.daysPerBag)
        assertNull(stats.bagsPerDay)
        assertNull(stats.forecast)
        assertFalse(stats.isLowStock(15))
    }

    @Test
    fun `one entry has zero burning days and zero days per bag`() {
        val date = LocalDate.of(2026, 10, 10)
        val stats = journal(stock = 10, entries = listOf(Entry(1, 1, date, 2))).statistics()
        assertEquals(date, stats.lastEntry)
        assertEquals(0L, stats.burningDays)
        assertEquals(0.0, stats.daysPerBag!!, 0.0)
        assertNull(stats.bagsPerDay)
        assertEquals(date, stats.forecast)
    }

    @Test
    fun `forecast rounds halves away from zero including an overspent season`() {
        val first = LocalDate.of(2026, 10, 10)
        val last = first.plusDays(3)
        val entries = listOf(Entry(1, 1, first, 1), Entry(2, 1, last, 1))
        assertEquals(last.plusDays(2), journal(stock = 3, entries = entries).statistics().forecast)
        assertEquals(last.minusDays(2), journal(stock = 1, entries = entries).statistics().forecast)
        assertEquals(-1L, journal(stock = 1, entries = entries).statistics().remaining)
        val noInitialStock = journal(stock = 0, entries = entries).statistics()
        assertNull(noInitialStock.fractionUsed)
        assertTrue(noInitialStock.isLowStock(15))
    }

    @Test
    fun `intervals order entries by date and resolve same-day ties by id`() {
        val first = LocalDate.of(2026, 10, 10)
        val last = first.plusDays(5)
        val entries = listOf(Entry(3, 1, last, 2), Entry(1, 1, last, 4), Entry(2, 1, first, 5))
        val intervals = entries.withIntervals()
        assertEquals(listOf(2L, 1L, 3L), intervals.map { it.entry.id })
        assertEquals(listOf(null, 5L, 0L), intervals.map { it.daysSincePrevious })
        assertEquals(last, journal(stock = 20, entries = entries).statistics().lastEntry)
    }

    @Test
    fun `low stock warning compares remaining stock with the threshold strictly`() {
        val date = LocalDate.of(2026, 10, 10)
        val stats = journal(stock = 88, purchases = 12, entries = listOf(Entry(1, 1, date, 73))).statistics()
        assertEquals(15L, stats.remaining)
        assertFalse(stats.isLowStock(15))
        assertTrue(stats.isLowStock(16))
    }

    @Test
    fun `season name uses September as the boundary`() {
        assertEquals("2025/2026", suggestedSeasonName(LocalDate.of(2026, 8, 31)))
        assertEquals("2026/2027", suggestedSeasonName(LocalDate.of(2026, 9, 1)))
        assertEquals("2026/2027", suggestedSeasonName(LocalDate.of(2027, 1, 1)))
    }

    private fun journal(stock: Int, purchases: Int = 0, entries: List<Entry> = emptyList()) =
        SeasonJournal(Season(id = 1, name = "2026/2027", initialStock = stock, purchases = purchases), entries)

    private data class Reference(
        val name: String,
        val available: Long,
        val used: Long,
        val remaining: Long,
        val percent: String,
        val days: Long,
        val daysPerBag: String,
        val bagsPerDay: String,
        val lastEntry: String,
    )
}
