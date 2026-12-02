package pl.opalek.android.ui

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.opalek.android.background.ReminderWorker
import pl.opalek.android.data.InvalidBackup
import pl.opalek.android.data.JournalCsv
import pl.opalek.android.data.JournalRepository
import pl.opalek.android.data.Settings
import pl.opalek.android.data.SettingsRepository
import pl.opalek.android.domain.BoilerField
import pl.opalek.android.domain.Entry
import pl.opalek.android.domain.FuelPurchase
import pl.opalek.android.domain.Season
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.LocalDate
import javax.inject.Inject

data class Notice(val message: String, val undo: (suspend () -> Unit)? = null)

@HiltViewModel
class JournalViewModel @Inject constructor(
    private val repository: JournalRepository,
    private val preferences: SettingsRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val boiler = repository.boiler.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val journal = repository.snapshot.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val settings = preferences.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings())
    private val noticeChannel = Channel<Notice>(Channel.UNLIMITED)
    val notices = noticeChannel.receiveAsFlow()

    private val quickEntry = MutableStateFlow(false)
    val quickEntryRequested = quickEntry.asStateFlow()

    fun requestQuickEntry() { quickEntry.value = true }
    fun consumeQuickEntry() { quickEntry.value = false }

    fun initialize(seed: Boolean) = action {
        repository.initialize(seed)
    }

    fun saveEntry(entry: Entry, onComplete: (Boolean) -> Unit) = action(onComplete) {
        val saved = repository.saveEntry(entry)
        clearReminder()
        if (entry.id == 0L) {
            noticeChannel.send(Notice("Zapisano wpis.") { repository.deleteEntry(saved.id) })
        } else {
            noticeChannel.send(Notice("Zapisano zmiany we wpisie."))
        }
    }

    fun deleteEntry(id: Long) = action {
        val deleted = repository.deleteEntry(id) ?: return@action
        noticeChannel.send(Notice("Usunięto wpis.") { repository.restoreEntry(deleted) })
    }

    fun saveSeason(season: Season, applyPriceToUnpriced: Boolean, onComplete: (Boolean) -> Unit) = action(onComplete) {
        repository.saveSeason(season, applyPriceToUnpriced)
        noticeChannel.send(Notice(if (season.id == 0L) "Utworzono sezon." else "Zapisano sezon."))
    }

    fun savePurchase(purchase: FuelPurchase, onComplete: (Boolean) -> Unit) = action(onComplete) {
        repository.savePurchase(purchase)
        noticeChannel.send(Notice(if (purchase.id == 0L) "Zapisano zakup opału." else "Zapisano zmiany w zakupie."))
    }

    fun deletePurchase(id: Long) = action {
        repository.deletePurchase(id)
        noticeChannel.send(Notice("Usunięto zakup opału."))
    }

    fun saveBoiler(fields: Map<BoilerField, String>, onComplete: (Boolean) -> Unit) = action(onComplete) {
        repository.saveBoiler(fields)
        noticeChannel.send(Notice("Zapisano parametry kotła."))
    }

    fun activateSeason(id: Long) = action {
        repository.activate(id)
        clearReminder()
        noticeChannel.send(Notice("Zmieniono aktywny sezon."))
    }

    fun deleteSeason(id: Long) = action {
        repository.deleteSeason(id)
        clearReminder()
        noticeChannel.send(Notice("Usunięto sezon wraz z wpisami."))
    }

    fun setThreshold(percent: Int) = action {
        preferences.setLowStock(percent)
    }

    fun setReminder(days: Int?) = action {
        preferences.setReminder(days)
        if (days == null) clearReminder()
    }

    fun export(uri: Uri, resolver: ContentResolver) = action {
        val current = repository.backup()
        withContext(Dispatchers.IO) {
            val output = resolver.openOutputStream(uri, "wt") ?: throw IOException("Brak dostępu do pliku")
            output.bufferedWriter(Charsets.UTF_8).use { JournalCsv.write(current, it) }
        }
        noticeChannel.send(Notice("Wyeksportowano kopię CSV."))
    }

    fun exportToDrive(openDrive: (Uri) -> Unit) = action {
        val current = repository.backup()
        val file = withContext(Dispatchers.IO) {
            val root = File(context.cacheDir, "drive-backups")
            root.mkdirs()
            val directory = Files.createTempDirectory(root.toPath(), "share-").toFile()
            val backup = File(directory, "opalek-${LocalDate.now()}.csv")
            try {
                backup.bufferedWriter(Charsets.UTF_8).use { JournalCsv.write(current, it) }
                backup
            } catch (error: Exception) {
                directory.deleteRecursively()
                throw error
            }
        }
        try {
            openDrive(FileProvider.getUriForFile(context, "${context.packageName}.drive-backup", file))
        } catch (_: ActivityNotFoundException) {
            withContext(Dispatchers.IO) { file.parentFile?.deleteRecursively() }
            noticeChannel.send(Notice("Zainstaluj aplikację Dysk Google i zaloguj się, aby zapisać kopię."))
        }
    }

    fun import(uri: Uri, resolver: ContentResolver) = action {
        val imported = withContext(Dispatchers.IO) {
            val input = resolver.openInputStream(uri) ?: throw IOException("Brak dostępu do pliku")
            input.bufferedReader(Charsets.UTF_8).use(JournalCsv::read)
        }
        repository.replaceAll(imported)
        clearReminder()
        noticeChannel.send(Notice("Przywrócono dane z kopii CSV."))
    }

    fun undo(notice: Notice) = action {
        notice.undo?.invoke()
    }

    private fun clearReminder() {
        context.getSystemService(NotificationManager::class.java).cancel(ReminderWorker.NOTIFICATION)
    }

    private fun action(onComplete: (Boolean) -> Unit = {}, block: suspend () -> Unit) {
        viewModelScope.launch {
            val succeeded = try {
                block()
                true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("Opalek", "Operacja dziennika", error)
                val message = when (error) {
                    is InvalidBackup -> error.message ?: "Sprawdź format kopii CSV."
                    is IOException -> "Nie udało się otworzyć pliku. Wybierz inny plik lub folder."
                    else -> "Nie udało się zapisać zmian. Spróbuj ponownie."
                }
                noticeChannel.send(Notice(message))
                false
            }
            onComplete(succeeded)
        }
    }
}
