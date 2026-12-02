package pl.opalek.android.data

import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVPrinter
import org.apache.commons.csv.CSVRecord
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPrice
import pl.opalek.android.domain.Season
import pl.opalek.android.domain.SeasonJournal
import java.io.IOException
import java.io.Reader
import java.io.Writer
import java.time.Instant
import java.time.LocalDate

object JournalCsv {
    private val legacyHeader = listOf(
        "typ", "id", "sezon_id", "nazwa", "zapas", "dokupione", "aktywny",
        "utworzono", "data", "worki", "notatka",
    )
    private val header = legacyHeader + listOf("cena_gr", "masa_worka_g")
    private val format = CSVFormat.RFC4180

    fun write(journals: List<SeasonJournal>, destination: Writer) {
        val printer = CSVPrinter(destination, format)
        printer.printRecord(header)
        journals.forEach { (season, entries) ->
            printer.printRecord(
                "sezon", season.id, "", season.name, season.initialStock, season.purchases,
                if (season.active) "1" else "0", season.createdAt, "", "", "",
                season.price?.amountGrosze, season.price?.bagWeightGrams,
            )
            entries.sortedBy { it.id }.forEach { entry ->
                printer.printRecord(
                    "wpis", entry.id, season.id, "", "", "", "", "", entry.date, entry.bags, entry.note,
                    entry.price?.amountGrosze, entry.price?.bagWeightGrams,
                )
            }
        }
        printer.flush()
    }

    @Throws(InvalidBackup::class)
    fun read(source: Reader): List<SeasonJournal> {
        val reader = source.buffered()
        reader.mark(1)
        if (reader.read() != 0xFEFF) reader.reset()
        try {
            format.parse(reader).use { parser ->
                val records = parser.iterator()
                val columns = if (records.hasNext()) records.next().toList() else emptyList()
                if (columns != header && columns != legacyHeader) {
                    throw InvalidBackup("Brak nagłówka kopii CSV Opałka.")
                }
                val hasPrice = columns == header
                val seasons = linkedMapOf<Long, Season>()
                val entries = linkedMapOf<Long, Entry>()
                for (record in records) {
                    try {
                        require(record.size() == columns.size)
                        val id = record[1].toLong().also { require(it > 0) }
                        val price = if (hasPrice) record.readPrice() else null
                        when (record[0]) {
                            "sezon" -> {
                                val active = record[6]
                                require(!seasons.containsKey(id) && active in listOf("0", "1"))
                                seasons[id] = Season(
                                    id, record[3].trim().also { require(it.isNotEmpty()) },
                                    record[4].toInt().also { require(it >= 0) },
                                    record[5].toInt().also { require(it >= 0) },
                                    active == "1", Instant.parse(record[7]), price,
                                )
                            }
                            "wpis" -> {
                                require(!entries.containsKey(id))
                                entries[id] = Entry(
                                    id, record[2].toLong(), LocalDate.parse(record[8]),
                                    record[9].toInt().also { require(it > 0) },
                                    record[10].ifEmpty { null }, price,
                                )
                            }
                            else -> error("Nieznany typ wiersza")
                        }
                    } catch (_: RuntimeException) {
                        throw InvalidBackup("Sprawdź rekord ${record.recordNumber} w pliku CSV.")
                    }
                }
                if (seasons.isNotEmpty() && seasons.values.count { it.active } != 1) {
                    throw InvalidBackup("Kopia CSV musi zawierać jeden aktywny sezon.")
                }
                val bySeason = entries.values.groupBy { it.seasonId }
                if (!seasons.keys.containsAll(bySeason.keys)) {
                    throw InvalidBackup("Kopia CSV zawiera wpis przypisany do brakującego sezonu.")
                }
                return seasons.values.map { SeasonJournal(it, bySeason[it.id].orEmpty()) }
            }
        } catch (error: IOException) {
            throw InvalidBackup("Nie udało się odczytać pliku CSV.", error)
        } catch (error: java.io.UncheckedIOException) {
            throw InvalidBackup("Kopia CSV ma nieprawidłowy format.", error)
        }
    }
    private fun CSVRecord.readPrice(): FuelPrice? {
        val amount = this[11].takeIf { it.isNotEmpty() }?.toLong()
        val weight = this[12].takeIf { it.isNotEmpty() }?.toInt()
        require(amount != null || weight == null)
        return amount?.let { FuelPrice(it, weight) }
    }
}

class InvalidBackup(message: String, cause: Throwable? = null) : Exception(message, cause)
