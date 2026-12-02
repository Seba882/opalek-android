package pl.opalek.android.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.opalekSettings by preferencesDataStore("settings")

data class Settings(val lowStockPercent: Int = 15, val reminderDays: Int? = null)

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.opalekSettings
    private val lowStock = intPreferencesKey("low_stock_percent")
    private val reminder = intPreferencesKey("reminder_days")

    val settings = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }.map { Settings(it[lowStock] ?: 15, it[reminder]) }

    suspend fun setLowStock(percent: Int) {
        require(percent in 0..100)
        store.edit { it[lowStock] = percent }
    }

    suspend fun setReminder(days: Int?) {
        require(days == null || days > 0)
        store.edit {
            if (days == null) it.remove(reminder) else it[reminder] = days
        }
    }
}
