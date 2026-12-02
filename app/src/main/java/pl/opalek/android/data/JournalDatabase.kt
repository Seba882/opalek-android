package pl.opalek.android.data

import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPrice
import pl.opalek.android.domain.Season
import pl.opalek.android.domain.SeasonJournal
import java.time.Instant
import java.time.LocalDate

@Entity(tableName = "seasons")
data class SeasonRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val initialStock: Int,
    val purchases: Int,
    val active: Boolean,
    val createdAt: String,
    @Embedded(prefix = "price_") val price: FuelPrice?,
) {
    fun toSeason() = Season(id, name, initialStock, purchases, active, Instant.parse(createdAt), price)
}

fun Season.toRow() = SeasonRow(id, name, initialStock, purchases, active, createdAt.toString(), price)

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = SeasonRow::class,
            parentColumns = ["id"],
            childColumns = ["seasonId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("seasonId")],
)
data class EntryRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val seasonId: Long,
    val epochDay: Long,
    val bags: Int,
    val note: String?,
    @Embedded(prefix = "price_") val price: FuelPrice?,
) {
    fun toEntry() = Entry(id, seasonId, LocalDate.ofEpochDay(epochDay), bags, note, price)
}

fun Entry.toRow() = EntryRow(id, seasonId, date.toEpochDay(), bags, note, price)

@Entity(tableName = "journal_preferences")
data class JournalPreferences(
    @PrimaryKey val id: Int = 1,
    val lastBags: Int = 1,
)

data class JournalRows(
    @Embedded val season: SeasonRow,
    @Relation(parentColumn = "id", entityColumn = "seasonId") val entries: List<EntryRow>,
) {
    fun toJournal() = SeasonJournal(season.toSeason(), entries.map(EntryRow::toEntry))
}

@Dao
interface JournalDao {
    @Transaction
    @Query("SELECT * FROM seasons ORDER BY createdAt DESC, id DESC")
    fun observeJournals(): Flow<List<JournalRows>>

    @Transaction
    @Query("SELECT * FROM seasons ORDER BY createdAt DESC, id DESC")
    suspend fun journals(): List<JournalRows>

    @Transaction
    @Query("SELECT * FROM seasons WHERE active = 1 LIMIT 1")
    suspend fun activeJournal(): JournalRows?

    @Query("SELECT * FROM journal_preferences WHERE id = 1")
    fun observePreferences(): Flow<JournalPreferences?>

    @Query("SELECT * FROM journal_preferences WHERE id = 1")
    suspend fun preferences(): JournalPreferences?

    @Upsert suspend fun savePreferences(preferences: JournalPreferences)

    @Insert suspend fun addSeason(season: SeasonRow): Long
    @Update suspend fun updateSeason(season: SeasonRow): Int
    @Query("SELECT * FROM seasons WHERE id = :id")
    suspend fun season(id: Long): SeasonRow?

    @Query("UPDATE seasons SET active = (id = :id) WHERE active = 1 OR id = :id")
    suspend fun activate(id: Long)

    @Query("SELECT id FROM seasons ORDER BY createdAt DESC, id DESC LIMIT 1")
    suspend fun newestSeasonId(): Long?

    @Query("DELETE FROM seasons WHERE id = :id")
    suspend fun deleteSeason(id: Long): Int

    @Query("DELETE FROM seasons")
    suspend fun clearSeasons()

    @Insert suspend fun addEntry(entry: EntryRow): Long
    @Update suspend fun updateEntry(entry: EntryRow): Int

    @Query("""
        UPDATE entries
        SET price_amountGrosze = :amountGrosze, price_bagWeightGrams = :bagWeightGrams
        WHERE seasonId = :seasonId AND price_amountGrosze IS NULL
    """)
    suspend fun priceUnpricedEntries(seasonId: Long, amountGrosze: Long, bagWeightGrams: Int?)

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun entry(id: Long): EntryRow?

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteEntry(id: Long): Int
}

@Database(
    entities = [SeasonRow::class, EntryRow::class, JournalPreferences::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class JournalDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao
}
