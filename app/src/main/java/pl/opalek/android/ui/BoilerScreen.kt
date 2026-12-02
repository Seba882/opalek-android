package pl.opalek.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.opalek.android.R
import pl.opalek.android.domain.BoilerProfile
import pl.opalek.android.domain.BoilerRevision
import pl.opalek.android.domain.normalizedBoilerFields
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import pl.opalek.android.domain.BoilerField
import pl.opalek.android.domain.BoilerField.*

private data class BoilerInput(
    val field: BoilerField,
    val label: String,
    val unit: String? = null,
    val multiline: Boolean = false,
) {
    val labelWithUnit: String get() = unit?.let { "$label ($it)" } ?: label
}

private val boilerSections = listOf(
    "Instalacja i harmonogram" to listOf(
        BoilerInput(BOILER, "Kocioł i jego moc"),
        BoilerInput(HOPPER, "Pojemność zasobnika"),
        BoilerInput(CONTROLLER, "Sterownik kotła"),
        BoilerInput(OPERATING_MODE, "Zapalarka i tryb pracy"),
        BoilerInput(THERMOSTAT, "Termostat pokojowy"),
        BoilerInput(ROOM_TARGET, "Temperatura pokojowa", "°C"),
        BoilerInput(SCHEDULE, "Harmonogram grzania", multiline = true),
        BoilerInput(PUMP_OUTSIDE_SCHEDULE, "Praca pompy CO poza harmonogramem"),
        BoilerInput(FUEL, "Paliwo"),
        BoilerInput(FUEL_ENERGY, "Wartość opałowa", "MJ/kg"),
    ),
    "Praca (grzanie)" to listOf(
        BoilerInput(HEATING_FEED, "Czas podawania", "s"),
        BoilerInput(HEATING_PAUSE, "Przerwa podawania", "s"),
        BoilerInput(HEATING_FAN, "Moc nadmuchu", "%"),
    ),
    "Nadzór (podtrzymanie)" to listOf(
        BoilerInput(HOLD_FEED, "Czas podawania w nadzorze", "s"),
        BoilerInput(HOLD_PAUSE, "Przerwa podawania w nadzorze", "min"),
        BoilerInput(HOLD_FAN_TIME, "Czas nadmuchu w nadzorze", "s"),
        BoilerInput(HOLD_FAN, "Moc nadmuchu w nadzorze", "%"),
    ),
    "Temperatury i zabezpieczenia" to listOf(
        BoilerInput(BOILER_TARGET, "Temperatura zadana kotła", "°C"),
        BoilerInput(BOILER_HYSTERESIS, "Histereza kotła", "°C"),
        BoilerInput(WATER_HYSTERESIS, "Histereza CWU", "°C"),
        BoilerInput(PUMP_RUN_ON, "Wybieg pompy CO", "min"),
        BoilerInput(OVERHEAT_THRESHOLD, "Próg ochrony przed przegrzaniem", "°C"),
        BoilerInput(SAFETY_ACTION, "Działanie zabezpieczenia", multiline = true),
        BoilerInput(NOTES, "Uwagi", multiline = true),
    ),
)

private val boilerInputs = boilerSections.flatMap { it.second }.associateBy { it.field }
private val savedCardIndex = boilerSections.sumOf { (_, inputs) -> 1 + inputs.size }
private val boilerTimeFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu, HH:mm:ss")

private val BoilerDraftSaver = listSaver<Map<BoilerField, String>, String>(
    save = { values -> BoilerField.entries.map { values[it].orEmpty() } },
    restore = { BoilerField.entries.zip(it).toMap() },
)

@Composable
fun BoilerScreen(
    profile: BoilerProfile?,
    onSave: (Map<BoilerField, String>, (Boolean) -> Unit) -> Unit,
) {
    if (profile == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    val saved = profile.fields
    var fields by rememberSaveable(saved, stateSaver = BoilerDraftSaver) { mutableStateOf(saved) }
    var saving by remember { mutableStateOf(false) }
    val newestRevisionId = profile.history.firstOrNull()?.id
    var expandedRevisionId by rememberSaveable(newestRevisionId) { mutableStateOf(newestRevisionId) }
    val values = fields.normalizedBoilerFields()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            boilerSections.forEachIndexed { index, (title, inputs) ->
                item(key = title) {
                    Column {
                        if (index == 0 && (saved.isNotEmpty() || profile.history.isNotEmpty())) {
                            TextButton(onClick = {
                                focus.clearFocus()
                                scope.launch { listState.animateScrollToItem(savedCardIndex) }
                            }) { Text("Zobacz zapisane parametry") }
                        }
                        SectionTitle(title)
                    }
                }
                inputs.forEach { input ->
                    item(key = input.field.name) {
                        OutlinedTextField(
                            value = fields[input.field].orEmpty(),
                            onValueChange = { fields = fields + (input.field to it) },
                            label = { Text(input.label) },
                            suffix = input.unit?.let { unit -> { Text(unit) } },
                            singleLine = !input.multiline,
                            maxLines = if (input.multiline) 4 else 1,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            item(key = "saved-parameters") { SavedBoilerCard(saved) }
            item(key = "boiler-history") { SectionTitle("Historia zmian") }
            if (profile.history.isEmpty()) {
                item { Text("Zmiany pojawią się po zapisaniu parametrów.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(profile.history, key = { it.id }) { revision ->
                BoilerHistoryCard(
                    revision = revision,
                    expanded = expandedRevisionId == revision.id,
                    onToggle = { expandedRevisionId = if (expandedRevisionId == revision.id) null else revision.id },
                )
            }
        }
        Surface {
            Column {
                HorizontalDivider()
                Button(
                    onClick = {
                        saving = true
                        focus.clearFocus()
                        onSave(values) { success ->
                            saving = false
                            if (success) scope.launch { listState.animateScrollToItem(savedCardIndex) }
                        }
                    },
                    enabled = !saving && values != saved,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 52.dp),
                ) { Text("Zapisz parametry") }
            }
        }
    }
}

@Composable
private fun SavedBoilerCard(fields: Map<BoilerField, String>) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("Zapisane parametry")
            if (fields.isEmpty()) {
                Text("Brak zapisanych parametrów.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            boilerSections.forEach { (title, inputs) ->
                val populated = inputs.mapNotNull { input -> fields[input.field]?.let { input to it } }
                if (populated.isNotEmpty()) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    populated.forEach { (input, value) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(input.labelWithUnit, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoilerHistoryCard(revision: BoilerRevision, expanded: Boolean, onToggle: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Surface(
                onClick = onToggle,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().semantics {
                    stateDescription = if (expanded) "Rozwinięty" else "Zwinięty"
                },
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            boilerTimeFormat.format(revision.savedAt.atZone(ZoneId.systemDefault())),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (!expanded) {
                            Text(
                                revision.changes.joinToString { boilerInputs.getValue(it.field).label },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    AppIcon(R.drawable.ic_chevron)
                }
            }
            if (expanded) {
                Column(
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    revision.changes.forEach { change ->
                        HorizontalDivider()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(boilerInputs.getValue(change.field).labelWithUnit, style = MaterialTheme.typography.titleMedium)
                            Text("Przed zapisem", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(change.before ?: "Brak wartości")
                            Text("Po zapisie", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(change.after ?: "Brak wartości")
                        }
                    }
                }
            }
        }
    }
}
