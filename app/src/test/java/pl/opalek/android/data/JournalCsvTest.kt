package pl.opalek.android.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import pl.opalek.android.domain.BoilerChange
import pl.opalek.android.domain.BoilerField
import pl.opalek.android.domain.BoilerRevision
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPrice
import pl.opalek.android.domain.FuelPurchase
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
        val data = JournalBackup(listOf(SeasonJournal(season, listOf(entry))), emptyMap())
        val csv = StringWriter().also { JournalCsv.write(data, it) }.toString()
        assertEquals(data, JournalCsv.read(("\uFEFF" + csv).reader()))
    }

    @Test
    fun `empty backup survives a round trip`() {
        val csv = StringWriter().also { JournalCsv.write(JournalBackup(emptyList(), emptyMap()), it) }.toString()
        assertEquals(JournalBackup(emptyList(), emptyMap()), JournalCsv.read(csv.reader()))
    }

    @Test
    fun `imports backups made before price fields were added`() {
        val csv = """
            typ,id,sezon_id,nazwa,zapas,dokupione,aktywny,utworzono,data,worki,notatka
            sezon,4,,2026/2027,90,0,1,2026-10-25T00:00:00Z,,,
            wpis,1,4,,,,,,2026-11-29,5,
        """.trimIndent()
        val backup = JournalCsv.read(csv.reader())
        assertNull(backup.boiler)
        val journal = backup.journals.single()
        assertNull(journal.season.price)
        assertEquals(5, journal.entries.single().bags)
        assertNull(journal.entries.single().price)
    }

    @Test
    fun `backup preserves purchases, priced entries and multiline boiler settings`() {
        val date = LocalDate.of(2025, 11, 16)
        val season = Season(5, "Sezon testowy", 32, active = true, price = FuelPrice(2_760))
        val purchase = FuelPurchase(17, 5, date, "Dostawa testowa", 1_250_000, 32, 183_040)
        val entry = Entry(11, 5, date.plusDays(1), 2, price = purchase.price, purchaseId = purchase.id)
        val data = JournalBackup(
            listOf(SeasonJournal(season, listOf(entry), listOf(purchase))),
            mapOf(BoilerField.BOILER to "Model testowy", BoilerField.SCHEDULE to "07:15–09:00\n20:00–21:00"),
        )
        val csv = StringWriter().also { JournalCsv.write(data, it) }.toString()
        assertEquals(data, JournalCsv.read(csv.reader()))

        val missingPurchase = csv.lineSequence().filterNot { it.startsWith("zakup,") }.joinToString("\n")
        assertThrows(InvalidBackup::class.java) { JournalCsv.read(missingPurchase.reader()) }
    }

    @Test
    fun `backup preserves dated boiler changes with previous new and cleared values`() {
        val first = BoilerRevision(
            1, Instant.parse("2025-11-01T06:15:00Z"),
            listOf(BoilerChange(BoilerField.NOTES, null, "Notatka, wstępna\nWiersz drugi")),
        )
        val second = BoilerRevision(
            2, Instant.parse("2025-11-01T07:45:00Z"),
            listOf(
                BoilerChange(BoilerField.BOILER, "Model A", "Model B"),
                BoilerChange(BoilerField.NOTES, "Notatka, wstępna\nWiersz drugi", null),
            ),
        )
        val data = JournalBackup(emptyList(), mapOf(BoilerField.BOILER to "Model B"), listOf(second, first))
        val csv = StringWriter().also { JournalCsv.write(data, it) }.toString()
        assertEquals(data, JournalCsv.read(csv.reader()))
    }

    @Test
    fun `restore keeps the ten latest boiler saves`() {
        val history = (1L..12L).map { id ->
            BoilerRevision(
                id, Instant.ofEpochSecond(id),
                listOf(BoilerChange(BoilerField.NOTES, "Wersja ${id - 1}", "Wersja $id")),
            )
        }
        val data = JournalBackup(emptyList(), mapOf(BoilerField.NOTES to "Wersja 12"), history)
        val csv = StringWriter().also { JournalCsv.write(data, it) }.toString()
        assertEquals((12L downTo 3L).toList(), JournalCsv.read(csv.reader()).boilerHistory?.map { it.id })
    }

    @Test
    fun `imports v3 copies with boiler settings and no history column`() {
        val header = "typ,id,sezon_id,nazwa,zapas,dokupione,aktywny,utworzono,data,worki,notatka," +
            "cena_gr,masa_worka_g,worki_w_stawce,partia_id,masa_zakupu_g,zaplacono_gr,w_zapasie_poczatkowym"
        val row = MutableList(18) { "" }
        row[0] = "kociol"
        row[3] = "BOILER"
        row[10] = "Model testowy"
        val backup = JournalCsv.read((header + "\n" + row.joinToString(",")).reader())
        assertEquals(mapOf(BoilerField.BOILER to "Model testowy"), backup.boiler)
        assertNull(backup.boilerHistory)
    }

    @Test
    fun `imports priced v2 backups without a boiler profile or dated purchases`() {
        val csv = """
            typ,id,sezon_id,nazwa,zapas,dokupione,aktywny,utworzono,data,worki,notatka,cena_gr,masa_worka_g
            sezon,4,,2026/2027,46,0,1,2026-10-25T00:00:00Z,,,,146000,22000
            wpis,1,4,,,,,,2026-11-29,2,,2760,
        """.trimIndent()
        val backup = JournalCsv.read(csv.reader())
        assertNull(backup.boiler)
        val journal = backup.journals.single()
        assertEquals(FuelPrice(146_000, 22_000), journal.season.price)
        assertEquals(FuelPrice(2_760), journal.entries.single().price)
        assertEquals(emptyList<FuelPurchase>(), journal.purchases)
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
