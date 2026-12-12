package ca.phantomnomad.larderlists

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ca.phantomnomad.larderlists.data.LarderStore
import ca.phantomnomad.larderlists.ui.ListScreen
import ca.phantomnomad.larderlists.ui.ListsScreen
import ca.phantomnomad.larderlists.ui.theme.LarderListsTheme

class MainActivity : ComponentActivity() {

    private val store by lazy { LarderStore.get(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LarderListsTheme {
                LarderApp(store)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Make sure the latest changes are on disk before Android might close the app.
        store.flush()
    }
}

@Composable
fun LarderApp(store: LarderStore) {
    val data by store.data.collectAsState()
    var openListId by rememberSaveable { mutableStateOf<String?>(null) }
    val openList = openListId?.let { id -> data.lists.find { it.id == id } }

    if (openList == null) {
        ListsScreen(
            data = data,
            onOpen = { openListId = it },
            onCreate = { name, type -> openListId = store.createList(name, type) },
        )
    } else {
        BackHandler { openListId = null }
        ListScreen(
            store = store,
            data = data,
            list = openList,
            onBack = { openListId = null },
        )
    }
}
