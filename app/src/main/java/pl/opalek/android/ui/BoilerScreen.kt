package pl.opalek.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.opalek.android.domain.BoilerField
import pl.opalek.android.domain.BoilerField.*

private data class BoilerInput(
    val field: BoilerField,
    val label: String,
    val unit: String? = null,
    val multiline: Boolean = false,
)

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

private val BoilerDraftSaver = listSaver<Map<BoilerField, String>, String>(
    save = { values -> BoilerField.entries.map { values[it].orEmpty() } },
    restore = { BoilerField.entries.zip(it).toMap() },
)

@Composable
fun BoilerScreen(
    profile: Map<BoilerField, String>?,
    onSave: (Map<BoilerField, String>, (Boolean) -> Unit) -> Unit,
) {
    if (profile == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    var fields by rememberSaveable(profile, stateSaver = BoilerDraftSaver) { mutableStateOf(profile) }
    var saving by remember { mutableStateOf(false) }
    val values = fields.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() }

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            boilerSections.forEach { (title, inputs) ->
                item(key = title) { SectionTitle(title) }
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
        }
        Surface {
            Column {
                HorizontalDivider()
                Button(
                    onClick = {
                        saving = true
                        onSave(values) { saving = false }
                    },
                    enabled = !saving && values != profile,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 52.dp),
                ) { Text("Zapisz parametry") }
            }
        }
    }
}
