package ca.phantomnomad.larderlists

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ca.phantomnomad.larderlists.data.LarderStore
import ca.phantomnomad.larderlists.sync.SyncEngine
import ca.phantomnomad.larderlists.ui.AccountScreen
import ca.phantomnomad.larderlists.ui.AislesScreen
import ca.phantomnomad.larderlists.ui.HouseholdScreen
import ca.phantomnomad.larderlists.ui.ImportScreen
import ca.phantomnomad.larderlists.ui.ListScreen
import ca.phantomnomad.larderlists.ui.ListsScreen
import ca.phantomnomad.larderlists.ui.ScanScreen
import ca.phantomnomad.larderlists.ui.DealsScreen
import ca.phantomnomad.larderlists.ui.FlyerScreen
import ca.phantomnomad.larderlists.ui.RememberedScreen
import ca.phantomnomad.larderlists.data.DealsStore
import ca.phantomnomad.larderlists.ui.theme.LarderListsTheme

class MainActivity : ComponentActivity() {

    private val store by lazy { LarderStore.get(this) }
    private val engine by lazy { SyncEngine.get(this) }
    private val dealsStore by lazy { DealsStore.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // The title bars are always green, so status bar icons are always light.
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            LarderListsTheme {
                LarderApp(store, engine, dealsStore)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        engine.start()
    }

    override fun onStop() {
        super.onStop()
        engine.stop()
        // Make sure the latest changes are on disk before Android might close the app.
        store.flush()
    }
}

@Composable
fun LarderApp(store: LarderStore, engine: SyncEngine, dealsStore: DealsStore) {
    val data by store.data.collectAsState()
    val deals by dealsStore.deals.collectAsState()
    var showDeals by rememberSaveable { mutableStateOf(false) }
    var openFlyerId by rememberSaveable { mutableStateOf<String?>(null) }
    // The deals page's search and picked store, kept here so they survive opening a flier.
    var dealsQuery by rememberSaveable { mutableStateOf("") }
    var dealsPickedStore by rememberSaveable { mutableStateOf<String?>(null) }
    val openFlyer = openFlyerId?.let { id -> deals.flyers.find { it.id == id && it.viewable } }
    var openListId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAccount by rememberSaveable { mutableStateOf(false) }
    var showRemembered by rememberSaveable { mutableStateOf(false) }
    var openHouseholdId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAisles by rememberSaveable { mutableStateOf(false) }
    var showImport by rememberSaveable { mutableStateOf(false) }
    var showScan by rememberSaveable { mutableStateOf(false) }
    val canImport by engine.recipeImport.collectAsState()
    val notice by engine.notice.collectAsState()
    val openList = openListId?.let { id -> data.lists.find { it.id == id } }

    when {
        openHouseholdId != null -> {
            BackHandler { openHouseholdId = null }
            HouseholdScreen(engine = engine, data = data, householdId = openHouseholdId!!, onBack = { openHouseholdId = null })
        }

        openFlyer != null -> {
            BackHandler { openFlyerId = null }
            FlyerScreen(
                store = store,
                data = data,
                flyer = openFlyer,
                deals = deals.deals,
                preferredListId = openListId,
                onBack = { openFlyerId = null },
            )
        }

        showDeals -> {
            BackHandler {
                showDeals = false
                // Leaving the deals page starts it fresh next time.
                dealsQuery = ""
                dealsPickedStore = null
            }
            DealsScreen(
                store = store,
                data = data,
                deals = deals.deals,
                preferredListId = openListId,
                onBack = {
                    showDeals = false
                    dealsQuery = ""
                    dealsPickedStore = null
                },
                flyers = deals.flyers,
                onOpenFlyer = { openFlyerId = it },
                query = dealsQuery,
                onQueryChange = { dealsQuery = it },
                onlyStore = dealsPickedStore,
                onStoreChange = { dealsPickedStore = it },
            )
        }

        showRemembered -> {
            BackHandler { showRemembered = false }
            RememberedScreen(store = store, data = data, onBack = { showRemembered = false })
        }

        showAccount -> {
            BackHandler { showAccount = false }
            AccountScreen(
                engine = engine,
                data = data,
                onBack = { showAccount = false },
                onOpenHousehold = { openHouseholdId = it },
                onOpenRemembered = { showRemembered = true },
            )
        }

        openList != null && showScan -> {
            BackHandler { showScan = false }
            ScanScreen(store = store, data = data, list = openList, onBack = { showScan = false })
        }

        openList != null && showImport -> {
            BackHandler { showImport = false }
            ImportScreen(engine = engine, store = store, data = data, list = openList, onBack = { showImport = false })
        }

        openList != null && showAisles -> {
            BackHandler { showAisles = false }
            AislesScreen(store = store, data = data, list = openList, onBack = { showAisles = false })
        }

        openList != null -> {
            BackHandler { openListId = null }
            ListScreen(
                store = store,
                engine = engine,
                data = data,
                list = openList,
                onBack = { openListId = null },
                onOpenAisles = { showAisles = true },
                canImport = canImport,
                onImport = { showImport = true },
                onScan = { showScan = true },
                deals = deals.deals,
                onDeals = { showDeals = true },
                notice = notice,
                onNoticeShown = { engine.clearNotice() },
            )
        }

        else -> ListsScreen(
            data = data,
            onOpen = { openListId = it },
            onCreate = { name, type, householdId -> openListId = store.createList(name, type, householdId) },
            onAccount = { showAccount = true },
            notice = notice,
            onNoticeShown = { engine.clearNotice() },
            hasDeals = deals.on && deals.deals.isNotEmpty(),
            onDeals = { showDeals = true },
        )
    }
}
