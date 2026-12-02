package pl.opalek.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPrice
import pl.opalek.android.domain.Season
import pl.opalek.android.domain.SeasonJournal
import java.io.StringWriter
import java.time.Instant
import java.time.LocalDate

class JournalCsvTest {
    @Test
    fun `backup preserves IDs, UTF-8, embedded quotes, commas and newlines`() {
        val season = Season(
            5, "Jesień, zima", 90, 12, true, Instant.parse("2026-10-20T06:00:00Z"), FuelPrice(120_000, 25_000),
        )
        val entry = Entry(17, 5, LocalDate.of(2026, 11, 29), 7, "Ładunek \"opał\",\nzapamiętać", FuelPrice(3_000))
        val data = listOf(SeasonJournal(season, listOf(entry)))
        val csv = StringWriter().also { JournalCsv.write(data, it) }.toString()
        assertEquals(data, JournalCsv.read(("\uFEFF" + csv).reader()))
    }

    @Test
    fun `empty backup survives a round trip`() {
        val csv = StringWriter().also { JournalCsv.write(emptyList(), it) }.toString()
        assertEquals(emptyList<SeasonJournal>(), JournalCsv.read(csv.reader()))
    }

    @Test
    fun `imports backups made before price fields were added`() {
        val csv = """
            typ,id,sezon_id,nazwa,zapas,dokupione,aktywny,utworzono,data,worki,notatka
            sezon,4,,2026/2027,90,0,1,2026-10-25T00:00:00Z,,,
            wpis,1,4,,,,,,2026-11-29,5,
        """.trimIndent()
        val journal = JournalCsv.read(csv.reader()).single()
        assertNull(journal.season.price)
        assertEquals(5, journal.entries.single().bags)
        assertNull(journal.entries.single().price)
    }

    @Test
    fun `rejects incomplete or negative price columns`() {
        val header = "typ,id,sezon_id,nazwa,zapas,dokupione,aktywny,utworzono,data,worki,notatka,cena_gr,masa_worka_g\n"
        val season = "sezon,4,,2026/2027,90,0,1,2026-10-25T00:00:00Z,,,,,\n"
        listOf(",25000", "-1,", "120000,0").forEach { price ->
            val entry = "wpis,1,4,,,,,,2026-11-29,5,,$price\n"
            assertThrows(InvalidBackup::class.java) { JournalCsv.read((header + season + entry).reader()) }
        }
    }

    @Test
    fun `backup with invalid entries or active seasons is rejected`() {
        val header = "typ,id,sezon_id,nazwa,zapas,dokupione,aktywny,utworzono,data,worki,notatka\n"
        val season = "sezon,4,,2026/2027,90,0,1,2026-10-25T00:00:00Z,,,\n"
        val invalid = listOf(
            "wpis,1,999,,,,,,2026-11-29,5,\n",
            "wpis,1,4,,,,,,2026-11-29,0,\n",
            "wpis,1,4,,,,,,2026-02-30,5,\n",
            "sezon,5,,2027/2028,50,0,1,2026-10-25T00:00:00Z,,,\n",
            "wpis,1,4,,,,,,2026-11-29,5,\"niedomknięty\n",
        )
        invalid.forEach { tail ->
            assertThrows(InvalidBackup::class.java) { JournalCsv.read((header + season + tail).reader()) }
        }
    }
}
