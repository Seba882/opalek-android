package pl.opalek.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.patrykandpatrick.vico.compose.cartesian.CartesianChart
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.Axis
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.columnModel
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.compose.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.cartesian.rememberVicoScrollState
import com.patrykandpatrick.vico.compose.common.Fill
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberShapeComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import pl.opalek.android.domain.SeasonJournal
import pl.opalek.android.domain.SeasonStats
import pl.opalek.android.domain.newestFirst
import pl.opalek.android.domain.totals
import pl.opalek.android.domain.statistics
import pl.opalek.android.domain.withIntervals
import kotlin.math.roundToInt

@Composable
fun StatisticsScreen(active: SeasonJournal?, journals: List<SeasonJournal>) {
    val comparisons = remember(journals) {
        journals.asReversed().map { it to it.statistics() }
    }
    val stats = remember(active) { active?.statistics() }
    val purchases = remember(active) { active?.purchases?.newestFirst().orEmpty() }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (active != null && stats != null) {
            item(key = "summary") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("Sezon ${active.season.name}")
                    StatisticsCard("Koszt wpisów") {
                        Text(polishMoney(stats.recordedCost), style = MaterialTheme.typography.headlineMedium)
                        if (stats.entriesWithoutPrice > 0) {
                            Text(
                                "Wpisy bez ceny: ${polishInteger(stats.entriesWithoutPrice.toLong())}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Summary(active, stats)
                }
            }
            if (purchases.isNotEmpty()) {
                item(key = "purchases") {
                    val totals = remember(purchases) { purchases.totals() }
                    StatisticsCard("Wydatki na zakup opału") {
                        Text(polishMoney(totals.paid), style = MaterialTheme.typography.headlineMedium)
                        Text("${tonnesLabel(totals.tonnes)} · ${bagsLabel(totals.bags)}")
                    }
                }
                items(purchases, key = { "purchase-${it.id}" }) { PurchaseCard(it) }
            }
            if (active.entries.isNotEmpty()) {
                item(key = "consumption") {
                    StatisticsCard("Zużycie w czasie") { CumulativeChart(active, stats) }
                }
                item(key = "entries") {
                    StatisticsCard("Worki i odstępy") { EntryChart(active) }
                }
            } else {
                item(key = "no-entries") {
                    EmptyMessage("Brak danych do wykresów", "Dodaj wpis w aktywnym sezonie, aby zobaczyć zużycie w czasie.")
                }
            }
        } else {
            item(key = "no-season") {
                EmptyMessage("Brak aktywnego sezonu", "Podsumowanie pojawi się po utworzeniu sezonu.")
            }
        }
        if (comparisons.isNotEmpty()) {
            item(key = "comparison-chart") {
                StatisticsCard("Porównanie sezonów") { ComparisonChart(comparisons) }
            }
            item(key = "comparison-table") {
                StatisticsCard("Tabela sezonów") { ComparisonTable(comparisons) }
            }
        }
    }
}

@Composable
private fun Summary(journal: SeasonJournal, stats: SeasonStats) {
    val metrics = listOf(
        "Zapas początkowy" to bagsLabel(journal.season.initialStock.toLong()),
        "Dokupione (bez daty)" to bagsLabel(journal.season.purchases.toLong()),
        "Zużyto" to bagsLabel(stats.used),
        "Pozostało" to bagsLabel(stats.remaining),
        "% zużycia" to polishPercent(stats.fractionUsed),
        "Dni palenia" to dayLabel(stats.burningDays),
        "Śr. dni na 1 worek" to polishDecimal(stats.daysPerBag, 1),
        "Śr. worków na dzień" to polishDecimal(stats.bagsPerDay, 2),
        "Ostatni wpis" to stats.lastEntry.polishDate(),
        "Prognoza końca zapasu" to stats.forecast.polishDate(),
    )
    val columns = if (LocalDensity.current.fontScale >= 1.4f) 1 else 2
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        metrics.chunked(columns).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (label, value) ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(label, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CumulativeChart(journal: SeasonJournal, stats: SeasonStats) {
    val data = remember(journal) {
        var total = journal.season.purchases.toLong()
        journal.entries.groupBy { it.date }.toSortedMap().map { (date, entries) ->
            total += entries.sumOf { it.bags.toLong() }
            date to total
        }
    }
    val firstDate = data.first().first
    val elapsed = remember(data) { data.map { it.first.toEpochDay() - firstDate.toEpochDay() } }
    val span = elapsed.last()
    val values = remember(data) { data.map { it.second } }
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(data) { producer.runTransaction { lineModel { series(elapsed, values) } } }

    val color = MaterialTheme.colorScheme.primary
    val stock = MaterialTheme.colorScheme.tertiary
    val stroke = rememberLineComponent(Fill(stock), 2.dp)
    val stockLine = remember(stats.available, stroke) { HorizontalLine({ stats.available.toDouble() }, stroke) }
    val upper = maxOf(stats.used, stats.available, 1L) * 1.15
    val layer = TrendLayer(color, range = remember(upper) {
        CartesianLayerRangeProvider.fixed(minY = 0.0, maxY = upper)
    })
    val formatter = remember(firstDate) {
        CartesianValueFormatter { _, x, _ -> firstDate.plusDays(x.toLong()).polishDate() }
    }
    val chart = rememberCartesianChart(
        layer,
        startAxis = CountAxis(),
        bottomAxis = BottomAxis(formatter, maxOf(1, (span / 3).toInt())),
        decorations = listOf(stockLine),
        getXStep = { _, _, _ -> 1.0 },
    )
    Legend("Skumulowane worki" to color, "Dostępny zapas" to stock)
    Chart(
        chart, producer, scrollable = false,
        description = "Skumulowane zużycie. " +
            data.joinToString { (date, used) -> "${date.polishDate()}, ${bagsLabel(used)}" } +
            ". Dostępny zapas ${bagsLabel(stats.available)}.",
    )
}

@Composable
private fun EntryChart(journal: SeasonJournal) {
    val rows = remember(journal) { journal.entries.withIntervals() }
    val bags = remember(rows) { rows.map { it.entry.bags } }
    val elapsed = remember(rows) { rows.drop(1).map { it.daysSincePrevious ?: 0L } }
    val dates = remember(rows) { rows.map { it.entry.date.polishDate() } }
    val indices = remember(rows) { (1 until rows.size).toList() }
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(rows) {
        producer.runTransaction {
            columnModel {
                series(bags)
                if (elapsed.isNotEmpty()) series(indices, elapsed)
            }
        }
    }

    val color = MaterialTheme.colorScheme.primary
    val gap = MaterialTheme.colorScheme.tertiary
    val first = rememberLineComponent(Fill(color), 14.dp, shape = CircleShape)
    val second = rememberLineComponent(Fill(gap), 14.dp, shape = CircleShape)
    val layer = rememberColumnCartesianLayer(
        ColumnCartesianLayer.ColumnProvider.series(first, second),
        columnCollectionSpacing = 18.dp,
    )
    val formatter = remember(dates) { IndexedLabels(dates) }
    Legend("Worki na wpis" to color, "Dni od poprzedniego" to gap)
    Chart(
        rememberCartesianChart(layer, startAxis = CountAxis(), bottomAxis = BottomAxis(formatter)),
        producer, scrollable = true,
        description = rows.joinToString { (entry, interval) ->
            listOfNotNull(
                entry.date.polishDate(),
                bagsLabel(entry.bags.toLong()),
                interval?.let { "${dayLabel(it)} od poprzedniego wpisu" },
            ).joinToString()
        },
    )
}

@Composable
private fun ComparisonChart(comparisons: List<Pair<SeasonJournal, SeasonStats>>) {
    val labels = remember(comparisons) { comparisons.map { (journal) -> journal.season.name } }
    val used = remember(comparisons) { comparisons.map { (_, stats) -> stats.used } }
    val averages = remember(comparisons) {
        comparisons.mapIndexedNotNull { index, (_, stats) -> stats.daysPerBag?.let { index to it } }
    }
    val hasAverages = averages.isNotEmpty()
    key(hasAverages) {
        val producer = remember { CartesianChartModelProducer() }
        LaunchedEffect(used, averages) {
            producer.runTransaction {
                columnModel { series(used) }
                if (hasAverages) lineModel { series(averages.map { it.first }, averages.map { it.second }) }
            }
        }
        val usedColor = MaterialTheme.colorScheme.primary
        val timeColor = MaterialTheme.colorScheme.tertiary
        val columns = rememberColumnCartesianLayer(
            ColumnCartesianLayer.ColumnProvider.series(rememberLineComponent(Fill(usedColor), 24.dp, shape = CircleShape)),
            columnCollectionSpacing = 24.dp,
            verticalAxisPosition = Axis.Position.Vertical.Start,
        )
        val layers = if (hasAverages) {
            listOf(columns, TrendLayer(timeColor, axis = Axis.Position.Vertical.End))
        } else {
            listOf(columns)
        }
        val formatter = remember(labels) { IndexedLabels(labels) }
        val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
        val endAxis = if (hasAverages) {
            VerticalAxis.rememberEnd(
                label = rememberTextComponent(TextStyle(color = timeColor, fontSize = 11.sp)),
                valueFormatter = DayFormatter,
                guideline = null,
                itemPlacer = remember { VerticalAxis.ItemPlacer.count({ 4 }) },
            )
        } else null
        Legend(
            "Zużyto worków (lewa oś)" to usedColor,
            *if (hasAverages) arrayOf("Dni na 1 worek (prawa oś)" to timeColor) else emptyArray(),
        )
        Chart(
            rememberCartesianChart(
                *layers.toTypedArray(), startAxis = CountAxis(axisColor), endAxis = endAxis,
                bottomAxis = BottomAxis(formatter),
            ),
            producer, scrollable = true,
            description = comparisons.joinToString { (journal, stats) ->
                "${journal.season.name}, zużyto ${bagsLabel(stats.used)}, dni na worek ${polishDecimal(stats.daysPerBag, 1)}"
            },
        )
    }
}

@Composable
private fun TrendLayer(
    color: Color,
    axis: Axis.Position.Vertical? = null,
    range: CartesianLayerRangeProvider = remember { CartesianLayerRangeProvider.auto() },
): LineCartesianLayer {
    val point = rememberShapeComponent(Fill(color), CircleShape)
    val provider = remember(point) { LineCartesianLayer.PointProvider.single(LineCartesianLayer.Point(point, 7.dp)) }
    val line = LineCartesianLayer.rememberLine(
        fill = LineCartesianLayer.LineFill.single(Fill(color)),
        stroke = LineCartesianLayer.LineStroke.Continuous(2.dp),
        pointProvider = provider,
    )
    return rememberLineCartesianLayer(
        LineCartesianLayer.LineProvider.series(line),
        pointSpacing = 12.dp,
        rangeProvider = range,
        verticalAxisPosition = axis,
    )
}

private val CountFormatter = CartesianValueFormatter.decimal(1, ",", "\u00A0")
private val DayFormatter = CartesianValueFormatter { _, value, _ -> polishDecimal(value, 1) }

private class IndexedLabels(private val labels: List<String>) : CartesianValueFormatter {
    override fun format(
        context: com.patrykandpatrick.vico.compose.cartesian.CartesianMeasuringContext,
        value: Double,
        verticalAxisPosition: Axis.Position.Vertical?,
    ) = labels.getOrNull(value.roundToInt()).orEmpty()
}

@Composable
private fun CountAxis(color: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    VerticalAxis.rememberStart(
        label = rememberTextComponent(TextStyle(color = color, fontSize = 11.sp)),
        valueFormatter = CountFormatter,
        itemPlacer = remember { VerticalAxis.ItemPlacer.count({ 4 }) },
        guideline = rememberLineComponent(Fill(MaterialTheme.colorScheme.outlineVariant), 1.dp),
    )

@Composable
private fun BottomAxis(formatter: CartesianValueFormatter, spacing: Int = 1) =
    HorizontalAxis.rememberBottom(
        label = rememberTextComponent(TextStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)),
        valueFormatter = formatter,
        guideline = null,
        itemPlacer = remember(spacing) { HorizontalAxis.ItemPlacer.aligned(spacing = { spacing }) },
    )

@Composable
private fun Chart(chart: CartesianChart, producer: CartesianChartModelProducer, scrollable: Boolean, description: String) {
    CartesianChartHost(
        chart, producer,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
        scrollState = rememberVicoScrollState(scrollEnabled = scrollable),
        chartAreaHeight = 165.dp,
        initialAnimationSpec = null,
    )
}

@Composable
private fun Legend(vararg items: Pair<String, Color>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Text(label, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun StatisticsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(title)
            content()
        }
    }
}

@Composable
private fun ComparisonTable(comparisons: List<Pair<SeasonJournal, SeasonStats>>) {
    val headings = listOf(
        "Sezon", "Zapas", "Zużyto", "Pozostało", "%", "Dni palenia", "Dni/worek", "Worków/dzień", "Koszt wpisów",
    )
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        TableRow(headings, heading = true)
        comparisons.forEach { (journal, stats) ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val cost = polishMoney(stats.recordedCost)
            TableRow(
                listOf(
                    journal.season.name, polishInteger(journal.season.initialStock.toLong()),
                    polishInteger(stats.used), polishInteger(stats.remaining), polishPercent(stats.fractionUsed),
                    polishInteger(stats.burningDays), polishDecimal(stats.daysPerBag, 1), polishDecimal(stats.bagsPerDay, 2),
                    if (stats.recordedCost != null && stats.entriesWithoutPrice > 0) "$cost (częściowo)" else cost,
                ),
                columnLabels = headings,
            )
        }
    }
}

@Composable
private fun TableRow(values: List<String>, heading: Boolean = false, columnLabels: List<String> = emptyList()) {
    val scale = maxOf(1f, LocalDensity.current.fontScale)
    Row(verticalAlignment = Alignment.CenterVertically) {
        values.forEachIndexed { index, value ->
            val width = when (index) {
                values.lastIndex -> 144.dp
                0, values.lastIndex - 1 -> 111.dp
                else -> 86.dp
            }
            val modifier = Modifier.width(width * scale).padding(end = 8.dp, top = 10.dp, bottom = 10.dp)
            Text(
                text = value,
                modifier = if (heading) modifier else modifier.semantics { contentDescription = "${columnLabels[index]}: $value" },
                style = if (heading) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
