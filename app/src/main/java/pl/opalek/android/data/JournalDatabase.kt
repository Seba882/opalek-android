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
import pl.opalek.android.domain.BoilerChange
import pl.opalek.android.domain.BoilerField
import pl.opalek.android.domain.BoilerRevision
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPrice
import pl.opalek.android.domain.FuelPurchase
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
    tableName = "fuel_purchases",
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
data class FuelPurchaseRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val seasonId: Long,
    val epochDay: Long,
    val name: String?,
    val massGrams: Long,
    val bags: Int,
    val paidGrosze: Long,
    val inOpeningStock: Boolean,
) {
    fun toPurchase() = FuelPurchase(
        id, seasonId, LocalDate.ofEpochDay(epochDay), name, massGrams, bags, paidGrosze, inOpeningStock,
    )
}

fun FuelPurchase.toRow() = FuelPurchaseRow(id, seasonId, date.toEpochDay(), name, massGrams, bags, paidGrosze, inOpeningStock)

@Entity(tableName = "boiler_parameters")
data class BoilerParameterRow(@PrimaryKey val field: String, val value: String)

fun List<BoilerParameterRow>.toProfile(): Map<BoilerField, String> {
    val values = associate { it.field to it.value }
    return BoilerField.entries.mapNotNull { field -> values[field.name]?.let { field to it } }.toMap()
}

@Entity(tableName = "boiler_revisions")
data class BoilerRevisionRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val savedAtMillis: Long,
)

@Entity(
    tableName = "boiler_changes",
    primaryKeys = ["revisionId", "field"],
    foreignKeys = [
        ForeignKey(
            entity = BoilerRevisionRow::class,
            parentColumns = ["id"],
            childColumns = ["revisionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class BoilerChangeRow(
    val revisionId: Long,
    val field: String,
    val beforeValue: String?,
    val afterValue: String?,
)

data class BoilerRevisionRows(
    @Embedded val revision: BoilerRevisionRow,
    @Relation(parentColumn = "id", entityColumn = "revisionId") val changes: List<BoilerChangeRow>,
) {
    fun toRevision() = BoilerRevision(
        revision.id,
        Instant.ofEpochMilli(revision.savedAtMillis),
        changes.map { BoilerChange(BoilerField.valueOf(it.field), it.beforeValue, it.afterValue) }
            .sortedBy { it.field },
    )
}

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = SeasonRow::class,
            parentColumns = ["id"],
            childColumns = ["seasonId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FuelPurchaseRow::class,
            parentColumns = ["id"],
            childColumns = ["purchaseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("seasonId"), Index("purchaseId")],
)
data class EntryRow(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val seasonId: Long,
    val epochDay: Long,
    val bags: Int,
    val note: String?,
    @Embedded(prefix = "price_") val price: FuelPrice?,
    val purchaseId: Long?,
) {
    fun toEntry() = Entry(id, seasonId, LocalDate.ofEpochDay(epochDay), bags, note, price, purchaseId)
}

fun Entry.toRow() = EntryRow(id, seasonId, date.toEpochDay(), bags, note, price, purchaseId)

@Entity(tableName = "journal_preferences")
data class JournalPreferences(
    @PrimaryKey val id: Int = 1,
    val lastBags: Int = 1,
)

data class JournalRows(
    @Embedded val season: SeasonRow,
    @Relation(parentColumn = "id", entityColumn = "seasonId") val entries: List<EntryRow>,
    @Relation(parentColumn = "id", entityColumn = "seasonId") val purchases: List<FuelPurchaseRow>,
) {
    fun toJournal() = SeasonJournal(season.toSeason(), entries.map(EntryRow::toEntry), purchases.map(FuelPurchaseRow::toPurchase))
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

    @Insert suspend fun addPurchase(purchase: FuelPurchaseRow): Long

    @Update suspend fun updatePurchase(purchase: FuelPurchaseRow): Int

    @Query("SELECT * FROM fuel_purchases WHERE id = :id")
    suspend fun purchase(id: Long): FuelPurchaseRow?

    @Query("DELETE FROM fuel_purchases WHERE id = :id")
    suspend fun deletePurchase(id: Long): Int

    @Query("SELECT * FROM boiler_parameters")
    suspend fun boiler(): List<BoilerParameterRow>

    @Insert suspend fun insertBoiler(fields: List<BoilerParameterRow>)

    @Query("DELETE FROM boiler_parameters")
    suspend fun clearBoiler()

    @Transaction
    @Query("SELECT * FROM boiler_revisions ORDER BY id DESC LIMIT :limit")
    suspend fun boilerHistory(limit: Int): List<BoilerRevisionRows>

    @Insert suspend fun insertBoilerRevision(revision: BoilerRevisionRow): Long

    @Insert suspend fun insertBoilerChanges(changes: List<BoilerChangeRow>)

    @Query("DELETE FROM boiler_revisions WHERE id NOT IN (SELECT id FROM boiler_revisions ORDER BY id DESC LIMIT :limit)")
    suspend fun pruneBoilerHistory(limit: Int)

    @Query("DELETE FROM boiler_revisions")
    suspend fun clearBoilerHistory()

    @Insert suspend fun addEntry(entry: EntryRow): Long
    @Update suspend fun updateEntry(entry: EntryRow): Int

    @Query("""
        UPDATE entries
        SET price_amountGrosze = :amountGrosze, price_bagWeightGrams = :bagWeightGrams, price_lotBags = NULL
        WHERE seasonId = :seasonId AND price_amountGrosze IS NULL
    """)
    suspend fun priceUnpricedEntries(seasonId: Long, amountGrosze: Long, bagWeightGrams: Int?)

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun entry(id: Long): EntryRow?

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteEntry(id: Long): Int
}

@Database(
    entities = [
        SeasonRow::class, EntryRow::class, JournalPreferences::class, FuelPurchaseRow::class,
        BoilerParameterRow::class, BoilerRevisionRow::class, BoilerChangeRow::class,
    ],
    version = 4,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4),
    ],
)
abstract class JournalDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao
}
