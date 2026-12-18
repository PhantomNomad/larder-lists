package ca.phantomnomad.larderlists.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import ca.phantomnomad.larderlists.R
import ca.phantomnomad.larderlists.data.Deal
import ca.phantomnomad.larderlists.data.Flyer
import ca.phantomnomad.larderlists.data.LarderData
import ca.phantomnomad.larderlists.data.LarderStore
import ca.phantomnomad.larderlists.domain.DealMatching
import ca.phantomnomad.larderlists.domain.nameKey
import ca.phantomnomad.larderlists.ui.theme.larderBarColors
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

private const val TILE = 256
private const val IMAGE_HOST = "https://f.wishabi.net/"

/**
 * A store's flier as the store printed it: swipe through the pages, pinch or double-tap to zoom,
 * and tap a product to see it and add it to a list. Products that are on your lists are outlined.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlyerScreen(
    store: LarderStore,
    data: LarderData,
    flyer: Flyer,
    deals: List<Deal>,
    preferredListId: String?,
    onBack: () -> Unit,
) {
    val onFlyer = remember(deals, flyer.id) {
        deals.filter { it.flyerId == flyer.id && it.left != null && it.top != null && it.right != null && it.bottom != null }
    }
    // Products on this flier that match something on your shopping lists.
    val wantedIds = remember(onFlyer, data.items, data.lists) {
        val index = DealMatching.Index(onFlyer)
        val shopping = data.lists.filterNot { it.isInventory }.map { it.id }.toSet()
        data.items
            .filter { it.listId in shopping && it.parentId == null && !it.done }
            .map { it.name }
            .distinctBy { nameKey(it) }
            .flatMap { index.matching(it) }
            .map { it.id }
            .toSet()
    }
    var shown by remember { mutableStateOf<Deal?>(null) }
    var adding by remember { mutableStateOf<Deal?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(flyer.merchant, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = larderBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Text(
                if (wantedIds.isEmpty()) "Tap a product to add it to a list. Pinch or double-tap to zoom."
                else "Outlined: on your lists. Tap a product to add it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            FlyerView(
                flyer = flyer,
                deals = onFlyer,
                outlined = wantedIds,
                outlineColor = MaterialTheme.colorScheme.tertiary,
                onTap = { shown = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }

    shown?.let { deal ->
        DealCard(
            deal = deal,
            onDismiss = { shown = null },
            onAdd = {
                shown = null
                adding = deal
            },
        )
    }

    adding?.let { deal ->
        AddDealDialog(
            deal = deal,
            data = data,
            preferredListId = preferredListId,
            onDismiss = { adding = null },
            onAdd = { listId, name ->
                adding = null
                val listName = addDealToList(store, data, deal, listId, name)
                if (listName != null) scope.launch { snackbar.showSnackbar("Added to $listName") }
            },
        )
    }
}

/** The flier pictures, drawn from 256-pixel pieces at the zoom level the screen needs. */
@Composable
private fun FlyerView(
    flyer: Flyer,
    deals: List<Deal>,
    outlined: Set<String>,
    outlineColor: Color,
    onTap: (Deal) -> Unit,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    // Pieces that have loaded, by address. Reading this map makes the canvas redraw as they arrive.
    val loaded = remember(flyer.id) { mutableStateMapOf<String, ImageBitmap>() }
    val requested = remember(flyer.id) { mutableSetOf<String>() }

    BoxWithConstraints(modifier.background(Color.White)) {
        val viewW = constraints.maxWidth.toFloat()
        val viewH = constraints.maxHeight.toFloat()
        // Screen pixels per flier unit when the flier's full height fits the screen.
        val fit = viewH / flyer.height
        val minZoom = 0.35f
        // Up to about two screen pixels per full-size flier pixel.
        val maxZoom = max(1f, 2f / fit)

        var zoom by remember(flyer.id) { mutableStateOf(1f) }
        // The flier point (in flier units) at the screen's top left corner.
        var originX by remember(flyer.id) { mutableStateOf(0f) }
        var originY by remember(flyer.id) { mutableStateOf(0f) }

        fun scale() = fit * zoom

        /** Keep the flier on screen; centre it along a direction where it's smaller than the screen. */
        fun clampOrigin() {
            val s = scale()
            val visW = viewW / s
            val visH = viewH / s
            // A little room past each edge, so the last row of products isn't stuck under a finger.
            val slack = 48f / s
            originX = if (visW >= flyer.width) (flyer.width - visW) / 2f else originX.coerceIn(-slack, flyer.width - visW + slack)
            originY = if (visH >= flyer.height) (flyer.height - visH) / 2f else originY.coerceIn(-slack, flyer.height - visH + slack)
        }

        /** Zoom by [factor] keeping the flier point under [focus] (screen pixels) where it is. */
        fun zoomAround(focus: Offset, factor: Float) {
            val before = scale()
            val fx = originX + focus.x / before
            val fy = originY + focus.y / before
            zoom = (zoom * factor).coerceIn(minZoom, maxZoom)
            val after = scale()
            originX = fx - focus.x / after
            originY = fy - focus.y / after
        }

        // The zoom level whose pictures are at least as sharp as the screen needs, else the sharpest.
        val s = scale()
        val levels = flyer.resolutions
        val level = levels.indexOfFirst { 1f / it >= s }.let { if (it < 0) levels.lastIndex else it }

        /**
         * The pieces of zoom level [lvl] on screen, as (address, column, row). Flipp lines its
         * pieces up from the bottom of the flier: row 0 sits on the bottom edge and rows count
         * upward, so the top row is the one that's only partly filled.
         */
        fun tilesFor(lvl: Int): List<Triple<String, Int, Int>> {
            val res = levels[lvl]
            val span = TILE * res // flier units per piece
            val cols = ceil(flyer.width / res / TILE).toInt()
            val rows = ceil(flyer.height / res / TILE).toInt()
            val c0 = max(0, floor(originX / span).toInt())
            val c1 = min(cols - 1, floor((originX + viewW / s) / span).toInt())
            // Row r covers from (height - (r + 1) * span) to (height - r * span), measured from the top.
            val r0 = max(0, floor((flyer.height - (originY + viewH / s)) / span).toInt())
            val r1 = min(rows - 1, floor((flyer.height - originY) / span).toInt())
            val out = mutableListOf<Triple<String, Int, Int>>()
            val base = IMAGE_HOST + flyer.path.trimStart('/').let { if (it.endsWith("/")) it else "$it/" }
            for (c in c0..c1) for (r in r0..r1) {
                out += Triple(base + "${lvl}_${c}_${r}.jpg", c, r)
            }
            return out
        }

        // The most-shrunk level underneath (quick to load), the sharp level on top.
        val background = tilesFor(0)
        val sharp = if (level > 0) tilesFor(level) else emptyList()
        val needed = (background + sharp).map { it.first }

        // Start at the left of the first page, centred if the flier is shorter than the screen.
        LaunchedEffect(flyer.id, viewW, viewH) { clampOrigin() }

        LaunchedEffect(needed) {
            for (url in needed) {
                if (url in requested) continue
                requested += url
                scope.launch { RemoteImages.load(url)?.let { loaded[url] = it } }
            }
            // Forget pieces that are far out of view, so a long browse doesn't fill memory.
            if (loaded.size > 160) {
                val keep = needed.toSet()
                loaded.keys.filter { it !in keep }.forEach { loaded.remove(it); requested.remove(it) }
            }
        }

        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(flyer.id, viewW, viewH) {
                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                        if (gestureZoom != 1f) zoomAround(centroid, gestureZoom)
                        val sc = scale()
                        originX -= pan.x / sc
                        originY -= pan.y / sc
                        clampOrigin()
                    }
                }
                .pointerInput(flyer.id, viewW, viewH, deals) {
                    detectTapGestures(
                        onDoubleTap = { at ->
                            zoomAround(at, if (zoom < 2f) 2.5f else 1f / zoom)
                            clampOrigin()
                        },
                        onTap = { at ->
                            val sc = scale()
                            val fx = originX + at.x / sc
                            val fy = originY + at.y / sc
                            deals
                                .filter { d -> fx >= d.left!! && fx <= d.right!! && fy >= d.top!! && fy <= d.bottom!! }
                                .minByOrNull { d -> (d.right!! - d.left!!) * (d.bottom!! - d.top!!) }
                                ?.let(onTap)
                        },
                    )
                },
        ) {
            val sc = scale()
            fun drawTiles(tiles: List<Triple<String, Int, Int>>, lvl: Int) {
                val res = levels[lvl]
                for ((url, c, r) in tiles) {
                    val img = loaded[url] ?: continue
                    val x = (c * TILE * res - originX) * sc
                    val y = (flyer.height - (r + 1) * TILE * res - originY) * sc
                    drawImage(
                        image = img,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(img.width, img.height),
                        dstOffset = IntOffset(floor(x).toInt(), floor(y).toInt()),
                        // One extra pixel so neighbouring pieces never show a hairline gap.
                        dstSize = IntSize(ceil(img.width * res * sc).toInt() + 1, ceil(img.height * res * sc).toInt() + 1),
                    )
                }
            }
            drawTiles(background, 0)
            if (level > 0) drawTiles(sharp, level)

            for (d in deals) {
                if (d.id !in outlined) continue
                drawRect(
                    color = outlineColor,
                    topLeft = Offset((d.left!! - originX) * sc, (d.top!! - originY) * sc),
                    size = Size((d.right!! - d.left!!) * sc, (d.bottom!! - d.top!!) * sc),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }
        }
    }
}

/** What you see when you tap a product: its photo, price and dates, and Add to list. */
@Composable
private fun DealCard(deal: Deal, onDismiss: () -> Unit, onAdd: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(deal.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (deal.imageUrl.isNotBlank()) {
                    RemoteImage(deal.imageUrl, contentDescription = deal.name, modifier = Modifier.fillMaxWidth().height(180.dp))
                }
                if (deal.priceText.isNotBlank()) {
                    Text(
                        deal.priceText,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                val details = listOf(deal.saleStory, deal.merchant, DealMatching.untilText(deal.validTo)).filter { it.isNotBlank() }
                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = { TextButton(onClick = onAdd) { Text("Add to list…") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
