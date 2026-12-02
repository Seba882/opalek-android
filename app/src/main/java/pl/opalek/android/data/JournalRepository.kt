package pl.opalek.android.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import pl.opalek.android.domain.BOILER_HISTORY_LIMIT
import pl.opalek.android.domain.BoilerField
import pl.opalek.android.domain.BoilerProfile
import pl.opalek.android.domain.BoilerRevision
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPurchase
import pl.opalek.android.domain.HistoricalData
import pl.opalek.android.domain.Season
import pl.opalek.android.domain.SeasonJournal
import pl.opalek.android.domain.boilerChanges
import pl.opalek.android.domain.normalizedBoilerFields
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

data class JournalSnapshot(
    val journals: List<SeasonJournal>,
    val initialized: Boolean,
    val lastBags: Int,
) {
    val active: SeasonJournal? get() = journals.firstOrNull { it.season.active }
}

@Singleton
class JournalRepository @Inject constructor(private val database: JournalDatabase) {
    private val dao = database.journalDao()

    val boiler = database.invalidationTracker.createFlow(
        "boiler_parameters", "boiler_revisions", "boiler_changes",
    ).map { database.withTransaction { readBoiler() } }

    val snapshot = combine(dao.observeJournals(), dao.observePreferences()) { journals, preferences ->
        JournalSnapshot(journals.map(JournalRows::toJournal), preferences != null, preferences?.lastBags ?: 1)
    }

    suspend fun initialize(withHistory: Boolean) = database.withTransaction {
        if (dao.preferences() != null) return@withTransaction
        if (withHistory) {
            HistoricalData.journals().forEach { journal ->
                dao.addSeason(journal.season.toRow())
                journal.entries.forEach { dao.addEntry(it.toRow()) }
            }
        }
        dao.savePreferences(JournalPreferences())
    }

    suspend fun saveSeason(season: Season, applyPriceToUnpriced: Boolean) = database.withTransaction {
        require(season.name.isNotBlank() && season.initialStock >= 0 && season.purchases >= 0)
        if (season.id == 0L) {
            val id = dao.addSeason(season.copy(active = false).toRow())
            dao.activate(id)
        } else {
            val current = checkNotNull(dao.season(season.id))
            dao.updateSeason(season.copy(active = current.active).toRow())
            val price = season.price
            if (applyPriceToUnpriced && price != null) {
                dao.priceUnpricedEntries(season.id, price.amountGrosze, price.bagWeightGrams)
            }
        }
    }

    suspend fun activate(id: Long) = database.withTransaction {
        checkNotNull(dao.season(id))
        dao.activate(id)
    }

    suspend fun deleteSeason(id: Long) = database.withTransaction {
        val season = dao.season(id) ?: return@withTransaction
        dao.deleteSeason(id)
        if (season.active) dao.newestSeasonId()?.let { dao.activate(it) }
    }

    suspend fun savePurchase(purchase: FuelPurchase) = database.withTransaction {
        if (purchase.id == 0L) {
            dao.addPurchase(purchase.toRow())
        } else {
            check(dao.purchase(purchase.id)?.seasonId == purchase.seasonId)
            check(dao.updatePurchase(purchase.toRow()) == 1)
        }
    }

    suspend fun deletePurchase(id: Long) {
        dao.deletePurchase(id)
    }

    suspend fun saveBoiler(fields: Map<BoilerField, String>) = database.withTransaction {
        saveBoilerChange(fields.normalizedBoilerFields())
    }

    suspend fun saveEntry(entry: Entry): Entry = database.withTransaction {
        require(entry.bags >= 1)
        val existing = if (entry.id == 0L) null else checkNotNull(dao.entry(entry.id))
        val purchase = entry.purchaseId?.let { id ->
            checkNotNull(dao.purchase(id)).toPurchase().also { require(it.seasonId == entry.seasonId) }
        }
        val updated = if (purchase != null) {
            val price = if (existing?.purchaseId == purchase.id) existing.price else purchase.price
            entry.copy(price = price)
        } else {
            entry
        }
        if (existing == null) {
            val id = dao.addEntry(updated.toRow())
            dao.savePreferences(JournalPreferences(lastBags = updated.bags))
            updated.copy(id = id)
        } else {
            check(dao.updateEntry(updated.toRow()) == 1)
            updated
        }
    }

    suspend fun deleteEntry(id: Long): Entry? = database.withTransaction {
        val existing = dao.entry(id) ?: return@withTransaction null
        dao.deleteEntry(id)
        existing.toEntry()
    }

    suspend fun restoreEntry(entry: Entry) = database.withTransaction {
        if (dao.season(entry.seasonId) != null) {
            val purchaseId = entry.purchaseId?.takeIf { dao.purchase(it)?.seasonId == entry.seasonId }
            dao.addEntry(entry.copy(purchaseId = purchaseId).toRow())
        }
    }

    suspend fun backup(): JournalBackup = database.withTransaction {
        val boiler = readBoiler()
        JournalBackup(dao.journals().map(JournalRows::toJournal), boiler.fields, boiler.history)
    }

    suspend fun activeJournal(): SeasonJournal? = dao.activeJournal()?.toJournal()

    suspend fun replaceAll(backup: JournalBackup) = database.withTransaction {
        dao.clearSeasons()
        backup.journals.forEach { journal ->
            dao.addSeason(journal.season.toRow())
            journal.purchases.forEach { dao.addPurchase(it.toRow()) }
            journal.entries.forEach { dao.addEntry(it.toRow()) }
        }
        backup.boiler?.normalizedBoilerFields()?.let { fields ->
            val history = backup.boilerHistory
            if (history == null) {
                saveBoilerChange(fields)
            } else {
                replaceBoiler(fields)
                dao.clearBoilerHistory()
                history.sortedByDescending { it.id }.take(BOILER_HISTORY_LIMIT).forEach { insertBoilerRevision(it) }
            }
        }
        dao.savePreferences(JournalPreferences())
    }

    private suspend fun readBoiler(): BoilerProfile =
        BoilerProfile(
            dao.boiler().toProfile(),
            dao.boilerHistory(BOILER_HISTORY_LIMIT).map(BoilerRevisionRows::toRevision),
        )

    private suspend fun saveBoilerChange(fields: Map<BoilerField, String>) {
        val changes = boilerChanges(dao.boiler().toProfile(), fields)
        if (changes.isEmpty()) return

        replaceBoiler(fields)
        insertBoilerRevision(BoilerRevision(0, Instant.now(), changes))
        dao.pruneBoilerHistory(BOILER_HISTORY_LIMIT)
    }

    private suspend fun insertBoilerRevision(revision: BoilerRevision) {
        val id = dao.insertBoilerRevision(BoilerRevisionRow(revision.id, revision.savedAt.toEpochMilli()))
        dao.insertBoilerChanges(revision.changes.map { BoilerChangeRow(id, it.field.name, it.before, it.after) })
    }

    private suspend fun replaceBoiler(fields: Map<BoilerField, String>) {
        dao.clearBoiler()
        dao.insertBoiler(fields.map { (field, value) -> BoilerParameterRow(field.name, value) })
    }
}
