package pl.opalek.android

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import androidx.room.Room
import androidx.work.WorkManager
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import pl.opalek.android.background.ReminderWorker
import pl.opalek.android.background.StockWidget
import pl.opalek.android.background.WidgetStock
import pl.opalek.android.data.JournalDatabase
import pl.opalek.android.data.JournalRepository
import pl.opalek.android.data.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

@HiltAndroidApp
class OpalekApplication : Application() {
    @Inject lateinit var journal: JournalRepository
    @Inject lateinit var preferences: SettingsRepository

    override fun onCreate() {
        super.onCreate()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        scope.launch {
            combine(journal.snapshot, preferences.settings) { snapshot, settings ->
                WidgetStock.from(snapshot.active, settings.lowStockPercent)
            }.distinctUntilChanged().collect {
                try {
                    StockWidget().updateAll(this@OpalekApplication)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.w("Opalek", "Aktualizacja widżetu", error)
                }
            }
        }
        scope.launch {
            preferences.settings.collect { settings ->
                ReminderWorker.schedule(WorkManager.getInstance(this@OpalekApplication), settings.reminderDays)
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object PersistenceModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): JournalDatabase =
        Room.databaseBuilder(context, JournalDatabase::class.java, "opalek.db").build()
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BackgroundDependencies {
    fun journal(): JournalRepository
    fun preferences(): SettingsRepository
}
