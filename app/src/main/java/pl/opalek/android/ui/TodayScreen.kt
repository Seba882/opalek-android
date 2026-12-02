package pl.opalek.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.opalek.android.R
import pl.opalek.android.domain.SeasonJournal
import pl.opalek.android.domain.SeasonStats
import pl.opalek.android.domain.statistics
import pl.opalek.android.domain.withIntervals
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
internal fun currentDate(): LocalDate {
    val today by produceState(LocalDate.now()) {
        while (true) {
            delay(30_000)
            value = LocalDate.now()
        }
    }
    return today
}

@Composable
fun TodayScreen(
    journal: SeasonJournal?,
    threshold: Int,
    onAdd: () -> Unit,
    onHistory: () -> Unit,
    onCreateSeason: () -> Unit,
) {
    val stats = remember(journal) { journal?.statistics() }
    val recent = remember(journal) { journal?.entries?.withIntervals()?.asReversed()?.take(3).orEmpty() }
    val today = currentDate()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (journal == null || stats == null) {
            item {
                EmptyMessage("Brak aktywnego sezonu", "Utwórz sezon, podaj zapas worków i dodaj pierwszy wpis.") {
                    Button(onClick = onCreateSeason, modifier = Modifier.heightIn(min = 52.dp)) {
                        Text("Utwórz sezon")
                    }
                }
            }
            return@LazyColumn
        }
        item { StockCard(journal.season.name, stats, threshold) }
        item {
            Button(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                shape = MaterialTheme.shapes.large,
            ) {
                AppIcon(R.drawable.ic_plus)
                Spacer(Modifier.size(8.dp))
                Text("Wsypałem worki", style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionTitle("Ostatnie wpisy")
                    Text(
                        text = stats.lastEntry?.let {
                            when (val days = ChronoUnit.DAYS.between(it, today)) {
                                0L -> "Ostatni wpis dzisiaj"
                                in 1L..Long.MAX_VALUE -> "Ostatni wpis ${dayLabel(days)} temu"
                                else -> "Ostatni wpis z datą ${it.polishDate()}"
                            }
                        } ?: "W tym sezonie nie ma jeszcze wpisów.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (recent.isNotEmpty()) TextButton(onClick = onHistory) { Text("Historia") }
            }
        }
        items(recent, key = { it.entry.id }) { row ->
            EntryRowContent(row.entry, interval = null)
        }
    }
}

@Composable
private fun StockCard(seasonName: String, stats: SeasonStats, threshold: Int) {
    val low = stats.isLowStock(threshold)
    val (background, foreground) = stockColors(low)
    Surface(
        color = background, contentColor = foreground, shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Sezon $seasonName", modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                if (low) {
                    AppIcon(R.drawable.ic_warning, "Niski zapas")
                }
            }
            val amount = polishInteger(stats.remaining)
            val quantity = bagsLabel(stats.remaining).removePrefix("$amount ")
            Column {
                Text("Pozostało", style = MaterialTheme.typography.titleMedium)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontSize = 54.sp)) { append(amount) }
                        append(" $quantity")
                    },
                    style = MaterialTheme.typography.headlineLarge.copy(lineHeight = 61.sp),
                )
            }
            val progress = stats.fractionUsed
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0.0, 1.0).toFloat() },
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = "Zużycie ${polishPercent(progress)}"
                    },
                    color = foreground,
                    trackColor = foreground.copy(alpha = 0.18f),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Zużyto ${polishInteger(stats.used)} z ${polishInteger(stats.available)} worków",
                    modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(polishPercent(progress), style = MaterialTheme.typography.labelLarge)
            }
            HorizontalDivider(color = foreground.copy(alpha = 0.23f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(R.drawable.ic_history)
                Spacer(Modifier.size(10.dp))
                Column {
                    Text("Zapas wystarczy do", style = MaterialTheme.typography.bodyMedium)
                    Text(stats.forecast.polishDate(), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
