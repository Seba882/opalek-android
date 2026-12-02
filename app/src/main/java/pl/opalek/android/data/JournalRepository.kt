package pl.opalek.android.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.combine
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.HistoricalData
import pl.opalek.android.domain.Season
import pl.opalek.android.domain.SeasonJournal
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

    suspend fun saveEntry(entry: Entry): Entry = database.withTransaction {
        require(entry.bags >= 1)
        if (entry.id == 0L) {
            val id = dao.addEntry(entry.toRow())
            dao.savePreferences(JournalPreferences(lastBags = entry.bags))
            entry.copy(id = id)
        } else {
            check(dao.updateEntry(entry.toRow()) == 1)
            entry
        }
    }

    suspend fun deleteEntry(id: Long): Entry? = database.withTransaction {
        val existing = dao.entry(id) ?: return@withTransaction null
        dao.deleteEntry(id)
        existing.toEntry()
    }

    suspend fun restoreEntry(entry: Entry) = database.withTransaction {
        if (dao.season(entry.seasonId) != null) dao.addEntry(entry.toRow())
    }

    suspend fun journals(): List<SeasonJournal> = dao.journals().map(JournalRows::toJournal)

    suspend fun activeJournal(): SeasonJournal? = dao.activeJournal()?.toJournal()

    suspend fun replaceAll(journals: List<SeasonJournal>) = database.withTransaction {
        dao.clearSeasons()
        journals.forEach { journal ->
            dao.addSeason(journal.season.toRow())
            journal.entries.forEach { dao.addEntry(it.toRow()) }
        }
        dao.savePreferences(JournalPreferences())
    }
}
