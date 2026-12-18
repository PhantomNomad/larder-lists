package ca.phantomnomad.larderlists.ui

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import ca.phantomnomad.larderlists.R
import ca.phantomnomad.larderlists.data.AppSettings
import ca.phantomnomad.larderlists.data.Item
import ca.phantomnomad.larderlists.data.LarderData
import ca.phantomnomad.larderlists.data.LarderStore
import ca.phantomnomad.larderlists.data.ShoppingList
import ca.phantomnomad.larderlists.data.categoriesFor
import ca.phantomnomad.larderlists.data.formatPrice
import ca.phantomnomad.larderlists.data.parsePrice
import ca.phantomnomad.larderlists.domain.Emoji
import ca.phantomnomad.larderlists.domain.Inventory
import ca.phantomnomad.larderlists.domain.ScanMatching
import ca.phantomnomad.larderlists.domain.nameKey
import ca.phantomnomad.larderlists.sync.OpenFoodFacts
import ca.phantomnomad.larderlists.ui.theme.larderBarColors
import com.google.zxing.BarcodeFormat
import com.google.zxing.ResultPoint
import com.google.zxing.client.android.BeepManager
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch

/** One line in the "scanned so far" list, with ways to correct it. */
private data class ScanEvent(
    val id: Long,
    val emoji: String,
    val title: String,
    val detail: String,
    val undo: (() -> Unit)?,
    val addSeparately: (() -> Unit)?,
)

/** A question the scan flow is waiting on: a name for an unknown barcode, or a price. */
private sealed interface Ask {
    data class Name(val code: String, val answer: CompletableDeferred<String?>) : Ask
    data class Price(val name: String, val lastPrice: String?, val answer: CompletableDeferred<Long?>) : Ask
}

/**
 * Scan mode: the camera stays open, and each barcode either ticks off the matching item on the list
 * or adds the product as a new, already-bought item. With Track prices on, each scan asks the price.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(store: LarderStore, data: LarderData, list: ShoppingList, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCamera = granted
    }

    // The classic scanner beep (it comes with the scanner library). Like other app sounds, it
    // follows the media volume, and stays quiet when the phone is on silent or vibrate.
    val beeper = remember(context) {
        context.findActivity()?.let { activity -> BeepManager(activity).apply { isBeepEnabled = true; isVibrateEnabled = false } }
    }

    val events = remember { mutableStateListOf<ScanEvent>() }
    var ask by remember { mutableStateOf<Ask?>(null) }
    var status by remember { mutableStateOf("Point the camera at a barcode.") }
    // While one scan is being handled (looking it up, asking a price), others are ignored.
    var busy by remember { mutableStateOf(false) }
    val recent = remember { mutableMapOf<String, Long>() }
    var nextEventId by remember { mutableStateOf(0L) }

    // Always read the latest data inside the scan flow, not the copy from when it started.
    val latest = remember { mutableStateOf(data) }
    latest.value = data

    fun addEvent(emoji: String, title: String, detail: String, undo: (() -> Unit)?, separately: (() -> Unit)?) {
        nextEventId += 1
        events.add(0, ScanEvent(nextEventId, emoji, title, detail, undo, separately))
    }

    fun handle(code: String) {
        busy = true
        scope.launch {
            try {
                val d = latest.value
                val aisles = d.categoriesFor(list)
                val inScope = d.products.filter { it.householdId == list.householdId }
                val known = inScope.filter { it.code == code }.maxByOrNull { it.lastPriceAt ?: 0L }

                // 1. What is it? Our own memory first, then Open Food Facts, then ask.
                status = "Looking up $code…"
                val found = if (known == null) OpenFoodFacts.lookup(code, AppSettings.get(context).productLanguage.value) else null
                var names = listOfNotNull(known?.name, found?.name).distinct()
                if (names.isEmpty()) {
                    val answer = CompletableDeferred<String?>()
                    ask = Ask.Name(code, answer)
                    val typed = answer.await()?.trim()
                    ask = null
                    if (typed.isNullOrEmpty()) {
                        status = "Skipped. Point the camera at the next barcode."
                        return@launch
                    }
                    names = listOf(typed)
                }

                // Inventory: add it, or one more of it if it's already there. No prices.
                if (list.isInventory) {
                    val name = names.first()
                    val icon = d.iconMemory[nameKey(name)] ?: known?.icon?.takeIf { it.isNotBlank() } ?: Emoji.suggest(name).orEmpty()
                    val byName = aisles.associateBy { nameKey(it.name) }
                    val aisle = d.itemMemory[nameKey(name)]?.takeIf { id -> aisles.any { it.id == id } }
                        ?: Emoji.suggestAisleNames(name).firstNotNullOfOrNull { byName[nameKey(it)] }?.id
                    val (id, before) = store.stockAdd(list.id, name, code, icon, aisle)
                    val now = store.data.value.items.find { it.id == id }?.let { Inventory.count(it) } ?: 1
                    addEvent(
                        emoji = icon.ifBlank { "📦" },
                        title = if (before == null) "Added $name" else "One more $name",
                        detail = "$now in ${list.name}",
                        undo = { if (before == null) store.deleteItem(id) else store.putBack(listOf(before)) },
                        separately = null,
                    )
                    status = "Done. Point the camera at the next barcode."
                    return@launch
                }

                // 2. Is it on the list?
                val match = ScanMatching.findOnList(d.items, list.id, names)
                val shownName = match?.name ?: names.first()

                // 3. Price, if this list tracks prices.
                var price: Long? = null
                if (list.trackPrices) {
                    val last = known?.lastPriceCents
                        ?: inScope.find { it.nameKey == nameKey(shownName) }?.lastPriceCents
                    val answer = CompletableDeferred<Long?>()
                    ask = Ask.Price(shownName, last?.let { formatPrice(it) }, answer)
                    price = answer.await()
                    ask = null
                }
                val priceText = price?.let { " · ${formatPrice(it)}" }.orEmpty()

                // 4. Tick it off, or add it already bought.
                val newName = names.last()
                val newIcon = d.iconMemory[nameKey(newName)] ?: Emoji.suggest(newName).orEmpty()
                val byName = aisles.associateBy { nameKey(it.name) }
                val newAisle = d.itemMemory[nameKey(newName)]?.takeIf { id -> aisles.any { it.id == id } }
                    ?: Emoji.suggestAisleNames(newName).firstNotNullOfOrNull { byName[nameKey(it)] }?.id

                if (match != null) {
                    val before: List<Item> = store.scanTick(list.id, match.id, code, price)
                    addEvent(
                        emoji = Emoji.forItem(match, aisles.find { it.id == match.categoryId }),
                        title = "Ticked ${match.name}",
                        detail = (if (found != null && found.name != match.name) found.name else "On your list") + priceText,
                        undo = { store.replaceItems(before) },
                        separately = {
                            store.replaceItems(before)
                            store.scanAdd(list.id, newName, code, newIcon, newAisle, price)
                        },
                    )
                } else {
                    val id = store.scanAdd(list.id, newName, code, newIcon, newAisle, price)
                    addEvent(
                        emoji = newIcon.ifBlank { "🛒" },
                        title = "Added $newName",
                        detail = "Wasn't on the list" + priceText,
                        undo = { store.deleteItem(id) },
                        separately = null,
                    )
                }
                status = "Done. Point the camera at the next barcode."
            } finally {
                ask = null
                busy = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (list.isInventory) "Scan into ${list.name}" else "Scan · ${list.name}") },
                colors = larderBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                if (hasCamera) {
                    CameraScanner(onCode = { code ->
                        val now = System.currentTimeMillis()
                        // The camera sees the same barcode many times a second: handle each once,
                        // and ignore a repeat of the same code within a few seconds.
                        if (!busy && now - (recent[code] ?: 0L) > 4000L) {
                            recent[code] = now
                            beeper?.playBeepSoundAndVibrate()
                            handle(code)
                        }
                    })
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text("Larder Lists needs the camera to read barcodes.", color = Color.White)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { askCamera.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
                    }
                }
            }
            Text(
                status,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 8.dp)) {
                items(events, key = { it.id }) { event -> EventRow(event, onRemoved = { events.remove(event) }) }
            }
            if (list.trackPrices && !list.isInventory) {
                val spent = data.items.filter { it.listId == list.id && it.done }.sumOf { it.priceCents ?: 0L }
                val left = data.items.count { it.listId == list.id && it.parentId == null && !it.done }
                Text(
                    "In the cart: ${formatPrice(spent)} · $left still to buy",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }

    when (val current = ask) {
        is Ask.Name -> NameForBarcodeDialog(current)
        is Ask.Price -> PriceDialog(current)
        null -> Unit
    }
}

/** The camera preview that reads grocery barcodes (UPC and EAN) continuously. */
@Composable
private fun CameraScanner(onCode: (String) -> Unit) {
    val context = LocalContext.current
    // The activity owns the lifecycle: the camera pauses when the app goes to the background.
    val lifecycleOwner = remember(context) { context.findLifecycleOwner() }
    val view = remember {
        DecoratedBarcodeView(context).apply {
            barcodeView.decoderFactory = DefaultDecoderFactory(
                listOf(BarcodeFormat.UPC_A, BarcodeFormat.UPC_E, BarcodeFormat.EAN_13, BarcodeFormat.EAN_8)
            )
            setStatusText("")
        }
    }
    val latestOnCode = remember { mutableStateOf(onCode) }
    latestOnCode.value = onCode

    DisposableEffect(lifecycleOwner) {
        view.decodeContinuous(object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult) {
                result.text?.let { latestOnCode.value(it) }
            }

            override fun possibleResultPoints(resultPoints: List<ResultPoint>) = Unit
        })
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> view.resume()
                Lifecycle.Event.ON_PAUSE -> view.pause()
                else -> Unit
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        view.resume()
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
            view.pause()
        }
    }
    AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
}

/** The activity behind a Compose context, unwrapping any ContextWrappers. */
private fun Context.findActivity(): android.app.Activity? {
    var current: Context? = this
    while (current != null) {
        if (current is android.app.Activity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}

/** The activity (a LifecycleOwner) behind a Compose context, unwrapping any ContextWrappers. */
private fun Context.findLifecycleOwner(): LifecycleOwner? {
    var current: Context? = this
    while (current != null) {
        if (current is LifecycleOwner) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}

@Composable
private fun EventRow(event: ScanEvent, onRemoved: () -> Unit) {
    Row(
        Modifier
            .cardPiece(CardPiece.SINGLE, MaterialTheme.colorScheme.surfaceContainerLowest)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EmojiBadge(event.emoji)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(event.title, style = MaterialTheme.typography.bodyLarge)
            Text(event.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        event.addSeparately?.let { action ->
            TextButton(onClick = { action(); onRemoved() }) { Text("Add separately") }
        }
        event.undo?.let { action ->
            TextButton(onClick = { action(); onRemoved() }) { Text("Undo") }
        }
    }
}

@Composable
private fun NameForBarcodeDialog(ask: Ask.Name) {
    var name by remember(ask) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { ask.answer.complete(null) },
        title = { Text("What is this?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Barcode ${ask.code} isn't in the product database yet. Name it once and your household's phones will know it next time.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { ask.answer.complete(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { ask.answer.complete(null) }) { Text("Skip") } },
    )
}

@Composable
private fun PriceDialog(ask: Ask.Price) {
    var text by remember(ask) { mutableStateOf("") }
    var error by remember(ask) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { ask.answer.complete(null) },
        title = { Text("Price of ${ask.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    ask.lastPrice?.let { "Last time: $it" } ?: "No price recorded before.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = false },
                    label = { Text("Price") },
                    placeholder = { Text(ask.lastPrice ?: "0.00") },
                    prefix = { Text("$") },
                    isError = error,
                    supportingText = if (error) ({ Text("Enter a price like 6.49") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cents = parsePrice(text)
                if (text.isNotBlank() && cents == null) error = true else ask.answer.complete(cents)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = { ask.answer.complete(null) }) { Text("No price") } },
    )
}
