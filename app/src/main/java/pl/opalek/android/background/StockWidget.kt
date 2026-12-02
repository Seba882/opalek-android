package pl.opalek.android.background

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import pl.opalek.android.BackgroundDependencies
import pl.opalek.android.MainActivity
import pl.opalek.android.domain.SeasonJournal
import pl.opalek.android.domain.statistics
import pl.opalek.android.ui.bagsLabel

data class WidgetStock(val remaining: Long?, val lowStock: Boolean) {
    companion object {
        fun from(journal: SeasonJournal?, threshold: Int): WidgetStock {
            val stats = journal?.statistics()
            return WidgetStock(stats?.remaining, stats?.isLowStock(threshold) == true)
        }
    }
}

class StockWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: androidx.glance.GlanceId) {
        val dependencies = EntryPointAccessors.fromApplication(context, BackgroundDependencies::class.java)
        val threshold = dependencies.preferences().settings.first().lowStockPercent
        val initial = WidgetStock.from(dependencies.journal().activeJournal(), threshold)
        val addIntent = Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_ADD_BAGS)
        provideContent {
            val updates = remember {
                combine(dependencies.journal().snapshot, dependencies.preferences().settings) { snapshot, settings ->
                    WidgetStock.from(snapshot.active, settings.lowStockPercent)
                }
            }
            val stock by updates.collectAsState(initial)
            StockContent(stock, addIntent)
        }
    }
}

@Composable
private fun StockContent(stock: WidgetStock, addIntent: Intent) {
    Column(
        GlanceModifier.fillMaxSize().background(Color(0xFFFCE4D6))
            .cornerRadius(20.dp).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            stock.remaining?.let { "Pozostało ${bagsLabel(it)}" } ?: "Brak aktywnego sezonu",
            maxLines = 2,
            style = TextStyle(
                color = ColorProvider(if (stock.lowStock) Color(0xFFA30000) else Color(0xFF32551D)),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Spacer(GlanceModifier.height(2.dp))
        Button(
            text = "+ worki",
            onClick = actionStartActivity(addIntent),
        )
    }
}

class StockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = StockWidget()
}
