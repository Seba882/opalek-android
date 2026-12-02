@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)


package pl.opalek.android.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.opalek.android.R

internal val ScreenPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)

private enum class Page(val label: String, val icon: Int) {
    TODAY("Dziś", R.drawable.ic_today),
    HISTORY("Historia", R.drawable.ic_history),
    STATISTICS("Statystyki", R.drawable.ic_stats),
    SEASONS("Sezony", R.drawable.ic_seasons),
}

private enum class SettingsPage(val title: String) {
    SETTINGS("Ustawienia"),
    BOILER("Parametry kotła"),
}

@Composable
fun OpalekApp(viewModel: JournalViewModel) {
    val snapshot by viewModel.journal.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val quickEntry by viewModel.quickEntryRequested.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(Page.TODAY) }
    var settingsPage by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    var historySeasonId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editSeasonId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorSeasonId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var purchaseSeasonId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editPurchaseId by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbars = remember { SnackbarHostState() }
    val loaded = snapshot
    val active = loaded?.active
    val openSettings = settingsPage != null
    val onSettingsBack = {
        settingsPage = if (settingsPage == SettingsPage.BOILER) SettingsPage.SETTINGS else null
    }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { notice ->
            val undo = notice.undo != null
            val result = snackbars.showSnackbar(
                notice.message, if (undo) "Cofnij" else null,
                withDismissAction = undo,
                duration = if (undo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undo(notice)
        }
    }

    LaunchedEffect(quickEntry, loaded?.initialized, active?.season?.id) {
        if (quickEntry && loaded?.initialized == true) {
            settingsPage = null
            purchaseSeasonId = null
            editPurchaseId = null
            if (active == null) {
                page = Page.SEASONS
                editSeasonId = 0
            } else {
                page = Page.TODAY
                editEntryId = null
                editorSeasonId = active.season.id
            }
            viewModel.consumeQuickEntry()
        }
    }

    BackHandler(openSettings, onBack = onSettingsBack)
    BackHandler(!openSettings && page != Page.TODAY) { page = Page.TODAY }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (openSettings) {
                        Text(settingsPage?.title.orEmpty())
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Logo(38)
                            Spacer(Modifier.width(10.dp))
                            Text("Opałek", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                },
                navigationIcon = {
                    if (openSettings) IconButton(onClick = onSettingsBack) {
                        AppIcon(R.drawable.ic_back, "Wróć")
                    }
                },
                actions = {
                    if (!openSettings && loaded?.initialized == true) {
                        IconButton(onClick = { settingsPage = SettingsPage.SETTINGS }) {
                            AppIcon(R.drawable.ic_settings, "Ustawienia")
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (loaded?.initialized == true && !openSettings) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar {
                        Page.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = page == destination,
                                onClick = {
                                    if (destination == Page.HISTORY && page != destination) historySeasonId = null
                                    page = destination
                                },
                                icon = { AppIcon(destination.icon) },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbars) },
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 740.dp).fillMaxSize()) {
                when {
                    loaded == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(36.dp))
                    }
                    !loaded.initialized -> Welcome { viewModel.initialize(it) }
                    settingsPage == SettingsPage.BOILER -> {
                        val boiler by viewModel.boiler.collectAsStateWithLifecycle()
                        BoilerScreen(boiler, viewModel::saveBoiler)
                    }
                    openSettings -> SettingsScreen(settings, viewModel, onBoiler = { settingsPage = SettingsPage.BOILER })
                    page == Page.TODAY -> TodayScreen(
                        active, settings.lowStockPercent,
                        onAdd = { editorSeasonId = active?.season?.id },
                        onHistory = { historySeasonId = null; page = Page.HISTORY },
                        onCreateSeason = { page = Page.SEASONS; editSeasonId = 0 },
                    )
                    page == Page.HISTORY -> HistoryScreen(
                        loaded.journals, historySeasonId ?: active?.season?.id,
                        onSeason = { historySeasonId = it },
                        onEdit = { entry -> editorSeasonId = entry.seasonId; editEntryId = entry.id },
                        onDelete = viewModel::deleteEntry,
                        onAddPurchase = { seasonId ->
                            purchaseSeasonId = seasonId
                            editPurchaseId = null
                        },
                        onEditPurchase = { purchase ->
                            purchaseSeasonId = purchase.seasonId
                            editPurchaseId = purchase.id
                        },
                        onDeletePurchase = viewModel::deletePurchase,
                    )
                    page == Page.STATISTICS -> StatisticsScreen(active, loaded.journals)
                    page == Page.SEASONS -> SeasonsScreen(
                        loaded.journals,
                        onCreate = { editSeasonId = 0 },
                        onEdit = { editSeasonId = it },
                        onActivate = viewModel::activateSeason,
                        onDelete = viewModel::deleteSeason,
                    )
                }
            }
        }
    }

    val editorJournal = loaded?.journals?.firstOrNull { it.season.id == editorSeasonId }
    val entry = editorJournal?.entries?.firstOrNull { it.id == editEntryId }
    if (editorJournal != null && (editEntryId == null || entry != null)) {
        EntryEditor(
            journal = editorJournal,
            entry = entry,
            initialBags = loaded.lastBags,
            onDismiss = { editorSeasonId = null; editEntryId = null },
            onSave = viewModel::saveEntry,
        )
    }

    val purchaseJournal = loaded?.journals?.firstOrNull { it.season.id == purchaseSeasonId }
    val purchase = purchaseJournal?.purchases?.firstOrNull { it.id == editPurchaseId }
    if (purchaseJournal != null && (editPurchaseId == null || purchase != null)) {
        PurchaseEditor(
            seasonId = purchaseJournal.season.id,
            purchase = purchase,
            onDismiss = {
                purchaseSeasonId = null
                editPurchaseId = null
            },
            onSave = viewModel::savePurchase,
        )
    }

    val editing = loaded?.journals?.firstOrNull { it.season.id == editSeasonId }
    if (editSeasonId == 0L || editing != null) {
        SeasonEditor(
            season = editing?.season,
            unpricedEntries = editing?.entries?.count { it.price == null } ?: 0,
            onDismiss = { editSeasonId = null },
            onSave = viewModel::saveSeason,
        )
    }
}

@Composable
internal fun AppIcon(resource: Int, description: String? = null, tint: Color = androidx.compose.material3.LocalContentColor.current) {
    Icon(painterResource(resource), description, tint = tint)
}

@Composable
private fun Logo(size: Int) {
    Surface(
        color = Color(0xFFFCE4D6),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.size(size.dp),
    ) {
        Image(painterResource(R.drawable.ic_bag), contentDescription = null)
    }
}

@Composable
private fun Welcome(initialize: (Boolean) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Logo(76)
            SectionTitle("Dziennik zużycia opału")
            Text(
                "Możesz zacząć z przygotowaną historią pięciu sezonów od 2022/2023 do 2026/2027.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { initialize(true) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text("Importuj historię") }
            OutlinedButton(
                onClick = { initialize(false) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) { Text("Nie importuj") }
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}

@Composable
internal fun EmptyMessage(title: String, body: String, action: (@Composable () -> Unit)? = null) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(title)
            Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            action?.invoke()
        }
    }
}
