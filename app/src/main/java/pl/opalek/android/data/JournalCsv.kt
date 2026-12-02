package pl.opalek.android.data

import org.apache.commons.csv.CSVFormat
import org.apache.commons.csv.CSVPrinter
import org.apache.commons.csv.CSVRecord
import pl.opalek.android.domain.BOILER_HISTORY_LIMIT
import pl.opalek.android.domain.BoilerChange
import pl.opalek.android.domain.BoilerField
import pl.opalek.android.domain.BoilerRevision
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPrice
import pl.opalek.android.domain.FuelPurchase
import pl.opalek.android.domain.Season
import pl.opalek.android.domain.SeasonJournal
import java.io.IOException
import java.io.Reader
import java.io.Writer
import java.time.Instant
import java.time.LocalDate

data class JournalBackup(
    val journals: List<SeasonJournal>,
    val boiler: Map<BoilerField, String>? = null,
    val boilerHistory: List<BoilerRevision>? = emptyList(),
)

object JournalCsv {
    private val legacyHeader = listOf(
        "typ", "id", "sezon_id", "nazwa", "zapas", "dokupione", "aktywny",
        "utworzono", "data", "worki", "notatka",
    )
    private val priceHeader = legacyHeader + listOf("cena_gr", "masa_worka_g")
    private val purchaseHeader = priceHeader + listOf(
        "worki_w_stawce", "partia_id", "masa_zakupu_g", "zaplacono_gr", "w_zapasie_poczatkowym",
    )
    private val header = purchaseHeader + "poprzednia_wartosc"
    private val format = CSVFormat.RFC4180

    fun write(backup: JournalBackup, destination: Writer) {
        val printer = CSVPrinter(destination, format)
        printer.printRecord(header)
        backup.journals.forEach { (season, entries, purchases) ->
            printer.printRecord(
                "sezon", season.id, "", season.name, season.initialStock, season.purchases,
                if (season.active) "1" else "0", season.createdAt, "", "", "",
                season.price?.amountGrosze, season.price?.bagWeightGrams, season.price?.lotBags, "", "", "", "", "",
            )
            purchases.sortedBy { it.id }.forEach { purchase ->
                printer.printRecord(
                    "zakup", purchase.id, season.id, purchase.name, "", "", "", "", purchase.date, purchase.bags, "",
                    "", "", "", "", purchase.massGrams, purchase.paidGrosze, if (purchase.inOpeningStock) "1" else "0", "",
                )
            }
            entries.sortedBy { it.id }.forEach { entry ->
                printer.printRecord(
                    "wpis", entry.id, season.id, "", "", "", "", "", entry.date, entry.bags, entry.note,
                    entry.price?.amountGrosze, entry.price?.bagWeightGrams, entry.price?.lotBags, entry.purchaseId, "", "", "", "",
                )
            }
        }
        backup.boiler.orEmpty().toSortedMap().forEach { (field, value) ->
            printer.printRecord("kociol", "", "", field.name, "", "", "", "", "", "", value, "", "", "", "", "", "", "", "")
        }
        backup.boilerHistory.orEmpty().forEach { revision ->
            revision.changes.forEach { change ->
                printer.printRecord(
                    "zmiana_kotla", revision.id, "", change.field.name, "", "", "", revision.savedAt, "", "", change.after,
                    "", "", "", "", "", "", "", change.before,
                )
            }
        }
        printer.flush()
    }

    @Throws(InvalidBackup::class)
    fun read(source: Reader): JournalBackup {
        val reader = source.buffered()
        reader.mark(1)
        if (reader.read() != 0xFEFF) reader.reset()
        try {
            format.parse(reader).use { parser ->
                val records = parser.iterator()
                val columns = if (records.hasNext()) records.next().toList() else emptyList()
                if (columns !in listOf(header, purchaseHeader, priceHeader, legacyHeader)) {
                    throw InvalidBackup("Brak nagłówka kopii CSV Opałka.")
                }
                val hasHistory = columns == header
                val hasPurchases = hasHistory || columns == purchaseHeader
                val hasPrice = columns != legacyHeader
                val seasons = linkedMapOf<Long, Season>()
                val entries = linkedMapOf<Long, Entry>()
                val purchases = linkedMapOf<Long, FuelPurchase>()
                val boiler = mutableMapOf<BoilerField, String>()
                val revisions = mutableMapOf<Long, BoilerRevision>()
                for (record in records) {
                    try {
                        require(record.size() == columns.size)
                        if (record[0] == "kociol" && hasPurchases) {
                            val field = BoilerField.valueOf(record[3])
                            require(boiler.put(field, record[10]) == null)
                            continue
                        }
                        val id = record[1].toLong().also { require(it > 0) }
                        if (record[0] == "zmiana_kotla" && hasHistory) {
                            val savedAt = Instant.parse(record[7])
                            savedAt.toEpochMilli()
                            val change = BoilerChange(
                                BoilerField.valueOf(record[3]),
                                record[18].ifEmpty { null },
                                record[10].ifEmpty { null },
                            )
                            val revision = revisions[id]
                            require(revision == null || (revision.savedAt == savedAt && revision.changes.none { it.field == change.field }))
                            revisions[id] = BoilerRevision(id, savedAt, revision?.changes.orEmpty() + change)
                            continue
                        }
                        val price = if (hasPrice) record.readPrice(hasPurchases) else null
                        when (record[0]) {
                            "sezon" -> {
                                require(!seasons.containsKey(id) && price?.lotBags == null)
                                seasons[id] = Season(
                                    id, record[3].trim().also { require(it.isNotEmpty()) },
                                    record[4].toInt().also { require(it >= 0) },
                                    record[5].toInt().also { require(it >= 0) },
                                    record.flag(6), Instant.parse(record[7]), price,
                                )
                            }
                            "wpis" -> {
                                require(!entries.containsKey(id))
                                val purchaseId = if (hasPurchases) record[14].ifEmpty { null }?.toLong() else null
                                require(purchaseId == null || price?.lotBags != null)
                                entries[id] = Entry(
                                    id, record[2].toLong(), LocalDate.parse(record[8]),
                                    record[9].toInt().also { require(it > 0) },
                                    record[10].ifEmpty { null }, price, purchaseId,
                                )
                            }
                            "zakup" -> {
                                require(hasPurchases && !purchases.containsKey(id))
                                purchases[id] = FuelPurchase(
                                    id, record[2].toLong(), LocalDate.parse(record[8]), record[3].ifEmpty { null },
                                    record[15].toLong(), record[9].toInt(), record[16].toLong(), record.flag(17),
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
                val entriesBySeason = entries.values.groupBy { it.seasonId }
                val purchasesBySeason = purchases.values.groupBy { it.seasonId }
                if (!seasons.keys.containsAll(entriesBySeason.keys + purchasesBySeason.keys)) {
                    throw InvalidBackup("Kopia CSV zawiera wpis lub zakup przypisany do brakującego sezonu.")
                }
                if (entries.values.any { entry ->
                        entry.purchaseId != null && purchases[entry.purchaseId]?.seasonId != entry.seasonId
                    }
                ) {
                    throw InvalidBackup("Kopia CSV zawiera wpis przypisany do brakującej dostawy.")
                }
                val journals = seasons.values.map {
                    SeasonJournal(it, entriesBySeason[it.id].orEmpty(), purchasesBySeason[it.id].orEmpty())
                }
                val history = if (hasHistory) {
                    revisions.values.sortedByDescending { it.id }.take(BOILER_HISTORY_LIMIT)
                } else null
                return JournalBackup(journals, if (hasPurchases) boiler else null, history)
            }
        } catch (error: IOException) {
            throw InvalidBackup("Nie udało się odczytać pliku CSV.", error)
        } catch (error: java.io.UncheckedIOException) {
            throw InvalidBackup("Kopia CSV ma nieprawidłowy format.", error)
        }
    }

    private fun CSVRecord.flag(index: Int): Boolean {
        val value = this[index]
        require(value == "0" || value == "1")
        return value == "1"
    }

    private fun CSVRecord.readPrice(hasPurchases: Boolean): FuelPrice? {
        val amount = this[11].ifEmpty { null }?.toLong()
        val weight = this[12].ifEmpty { null }?.toInt()
        val lotBags = if (hasPurchases) this[13].ifEmpty { null }?.toInt() else null
        require(amount != null || (weight == null && lotBags == null))
        return amount?.let { FuelPrice(it, weight, lotBags) }
    }
}

class InvalidBackup(message: String, cause: Throwable? = null) : Exception(message, cause)
