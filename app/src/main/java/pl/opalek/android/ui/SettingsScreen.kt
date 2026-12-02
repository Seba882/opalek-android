package pl.opalek.android.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import pl.opalek.android.data.Settings

private const val RepositoryUrl = "https://github.com/Seba882/opalek-android"

private const val DrivePackage = "com.google.android.apps.docs"
private const val DriveDocumentsAuthority = "${DrivePackage}.storage"

private enum class RestoreSource { LOCAL, DRIVE }

@Composable
fun SettingsScreen(settings: Settings, viewModel: JournalViewModel, onBoiler: () -> Unit) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val links = LocalUriHandler.current
    var pendingRestore by rememberSaveable { mutableStateOf<RestoreSource?>(null) }
    var wrongDriveSource by rememberSaveable { mutableStateOf(false) }
    var threshold by rememberSaveable(settings.lowStockPercent) {
        mutableStateOf(settings.lowStockPercent.toString())
    }
    var days by rememberSaveable(settings.reminderDays) {
        mutableStateOf((settings.reminderDays ?: 7).toString())
    }
    var notificationsAllowed by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    LifecycleResumeEffect(context) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsAllowed = granted
    }
    val localExport = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) viewModel.export(uri, resolver)
    }
    val localImport = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) viewModel.import(uri, resolver)
    }
    val driveImport = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && uri != null) {
            if (uri.scheme == "content" && uri.authority?.substringAfter('@') == DriveDocumentsAuthority) {
                viewModel.import(uri, resolver)
            } else {
                wrongDriveSource = true
            }
        }
    }

    fun openLocalPicker(restore: Boolean) {
        val intent = Intent(if (restore) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(if (restore) "*/*" else "text/csv")
            .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            .putExtra(
                DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Download"),
            )
        if (!restore) intent.putExtra(Intent.EXTRA_TITLE, "opalek-${java.time.LocalDate.now()}.csv")
        if (restore) localImport.launch(intent) else localExport.launch(intent)
    }

    fun openDrivePicker() {
        driveImport.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"))
    }

    fun sendBackupToDrive() {
        viewModel.exportToDrive { uri ->
            val intent = Intent(Intent.ACTION_SEND)
                .setPackage(DrivePackage)
                .setType("text/csv")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .apply { clipData = ClipData.newRawUri("Kopia Opałka", uri) }
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(intent)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsCard("Kocioł") {
            OutlinedButton(onClick = onBoiler) { Text("Parametry kotła") }
        }
        SettingsCard("Niski zapas") {
            val value = threshold.toIntOrNull()
            Text("Karta zapasu zmieni kolor, gdy zostanie mniej niż ustawiony procent dostępnych worków.")
            OutlinedTextField(
                threshold, { threshold = it.filter(Char::isDigit) },
                label = { Text("Próg ostrzeżenia (%)") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = { Text("Od 0 do 100") },
                isError = value == null || value !in 0..100,
            )
            Button(
                onClick = { value?.let(viewModel::setThreshold) },
                enabled = value != null && value in 0..100 && value != settings.lowStockPercent,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Zapisz próg") }
        }
        SettingsCard("Kopie zapasowe") {
            Text("Plik CSV zawiera sezony, wpisy, zakupy oraz parametry kotła z historią.")
            Text("Na urządzeniu", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { openLocalPicker(restore = false) }) { Text("Zapisz lokalnie") }
                OutlinedButton(onClick = { pendingRestore = RestoreSource.LOCAL }) { Text("Przywróć lokalnie") }
            }
            Text("Dysk Google", style = MaterialTheme.typography.titleMedium)
            Text("W aplikacji Dysk Google wybierzesz konto i folder kopii.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = ::sendBackupToDrive) { Text("Zapisz na Dysku") }
                OutlinedButton(onClick = { pendingRestore = RestoreSource.DRIVE }) { Text("Przywróć z Dysku") }
            }
        }
        SettingsCard("Przypomnienia") {
            val enabled = settings.reminderDays != null
            val count = days.toIntOrNull()?.takeIf { it > 0 }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Przypomnij mi o wpisie", modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = { checked ->
                        viewModel.setReminder(if (checked) count ?: 7 else null)
                        if (checked && !notificationsAllowed && Build.VERSION.SDK_INT >= 33) {
                            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = "Przypomnij mi o wpisie" },
                )
            }
            if (enabled) {
                OutlinedTextField(
                    days, { days = it.filter(Char::isDigit) }, label = { Text("Po ilu dniach bez wpisu") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, isError = count == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Button(
                    onClick = { viewModel.setReminder(count) },
                    enabled = count != null && count != settings.reminderDays,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Zapisz odstęp") }
                if (!notificationsAllowed) {
                    Text("Włącz powiadomienia Opałka w ustawieniach Androida, aby otrzymywać przypomnienia.")
                    TextButton(onClick = {
                        context.startActivity(
                            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
                        )
                    }) { Text("Ustawienia powiadomień") }
                }
            }
        }
        SettingsCard("Aktualizacje") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { links.openUri(RepositoryUrl) }) { Text("Repozytorium") }
                OutlinedButton(onClick = { links.openUri("$RepositoryUrl/releases/latest") }) { Text("Sprawdź aktualizacje") }
            }
        }
    }

    val source = pendingRestore
    if (source != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Przywrócić kopię CSV?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Kopia zastąpi sezony, wpisy i zakupy. Kopia przywróci także zawarte w niej parametry i historię kotła.")
                    if (source == RestoreSource.DRIVE) {
                        Text("Otwórz menu po lewej w wyborze plików, wybierz Dysk Google i wskaż plik CSV.")
                    }
                }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Anuluj") } },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    if (source == RestoreSource.DRIVE) openDrivePicker() else openLocalPicker(restore = true)
                }) { Text("Wybierz kopię CSV") }
            },
        )
    }
    if (wrongDriveSource) {
        AlertDialog(
            onDismissRequest = { wrongDriveSource = false },
            title = { Text("Wybierz plik na Dysku Google") },
            text = { Text("Otwórz menu po lewej i wybierz Dysk Google. Do pliku z telefonu użyj opcji Przywróć lokalnie.") },
            dismissButton = { TextButton(onClick = { wrongDriveSource = false }) { Text("Anuluj") } },
            confirmButton = {
                TextButton(onClick = {
                    wrongDriveSource = false
                    openDrivePicker()
                }) { Text("Wybierz ponownie") }
            },
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(title)
            content()
        }
    }
}
