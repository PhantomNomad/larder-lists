package ca.phantomnomad.larderlists.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One deal from a store flier, as the server fetched it. */
data class Deal(
    val id: String,
    val merchant: String,
    val name: String,
    /** The price of one, when the flier gives a simple price; null for "2/$5" and the like. */
    val priceCents: Long?,
    /** The price as printed: "$3.97", "2/$6.00", "$4.99 /lb". */
    val priceText: String,
    /** What the price is per, like "/lb" or "ea."; blank when it's just the price. */
    val unit: String,
    val saleStory: String,
    val validFrom: Long?,
    val validTo: Long?,
    /** Flipp's id for the flier it's in, for "View flier". */
    val flyerId: String = "",
    /** From a grocery flier. Only these are used to tag items on your lists. */
    val grocery: Boolean = true,
    /** Where it sits on its flier, in the flier's full-size units from the top left; null if unknown. */
    val left: Float? = null,
    val top: Float? = null,
    val right: Float? = null,
    val bottom: Float? = null,
    /** A photo of just this product. */
    val imageUrl: String = "",
)

/**
 * A flier's page layout. Its pictures are 256-pixel pieces on Flipp's image server, at
 * "https://f.wishabi.net/" + [path] + "{level}_{column}_{row}.jpg", where zoom level n is the
 * full-size flier shrunk by [resolutions][n] (most shrunk first, full size last).
 */
data class Flyer(
    val id: String,
    val merchant: String,
    val name: String,
    val path: String,
    val width: Float,
    val height: Float,
    val resolutions: List<Float>,
    val grocery: Boolean,
) {
    val viewable: Boolean get() = path.isNotBlank() && width > 0f && height > 0f && resolutions.isNotEmpty()
}

/** This week's deals, and when the server last fetched them ([updated] is the server's own marker). */
data class Deals(
    val on: Boolean = false,
    val updated: String = "",
    val deals: List<Deal> = emptyList(),
    val flyers: List<Flyer> = emptyList(),
    /** The household these are for (its postal code and stores); blank for the server's default. */
    val householdId: String = "",
    /** The postal code they're from. */
    val area: String = "",
    /** Which version of the app saved these. Older saves lack newer fields, so they're fetched again. */
    val format: Int = FORMAT,
) {
    companion object {
        /** 2: flier layouts and deal positions. */
        const val FORMAT = 2
    }
}

/**
 * The current flier deals, kept in their own file (they're replaceable and can be large), so a
 * phone only downloads them again when the server has fetched new fliers.
 */
class DealsStore private constructor(private val file: File) {

    private val _deals = MutableStateFlow(load())
    val deals: StateFlow<Deals> = _deals.asStateFlow()

    fun replace(d: Deals) {
        _deals.value = d
        runCatching { file.writeText(toJson(d).toString()) }
    }

    fun clear() = replace(Deals())

    private fun load(): Deals = runCatching { fromJson(JSONObject(file.readText())) }.getOrDefault(Deals())

    companion object {
        @Volatile
        private var instance: DealsStore? = null

        fun get(context: Context): DealsStore = instance ?: synchronized(this) {
            instance ?: DealsStore(File(context.applicationContext.filesDir, "deals.json")).also { instance = it }
        }

        private fun toJson(d: Deals) = JSONObject()
            .put("format", d.format)
            .put("householdId", d.householdId)
            .put("area", d.area)
            .put("on", d.on)
            .put("updated", d.updated)
            .put("deals", JSONArray().apply {
                d.deals.forEach { x ->
                    put(JSONObject()
                        .put("id", x.id).put("merchant", x.merchant).put("name", x.name)
                        .put("priceCents", x.priceCents ?: JSONObject.NULL).put("priceText", x.priceText)
                        .put("unit", x.unit).put("saleStory", x.saleStory)
                        .put("validFrom", x.validFrom ?: JSONObject.NULL).put("validTo", x.validTo ?: JSONObject.NULL)
                        .put("flyerId", x.flyerId).put("grocery", x.grocery)
                        .put("left", x.left ?: JSONObject.NULL).put("top", x.top ?: JSONObject.NULL)
                        .put("right", x.right ?: JSONObject.NULL).put("bottom", x.bottom ?: JSONObject.NULL)
                        .put("imageUrl", x.imageUrl))
                }
            })
            .put("flyers", JSONArray().apply {
                d.flyers.forEach { f ->
                    put(JSONObject()
                        .put("id", f.id).put("merchant", f.merchant).put("name", f.name).put("path", f.path)
                        .put("width", f.width.toDouble()).put("height", f.height.toDouble())
                        .put("resolutions", JSONArray(f.resolutions.map { it.toDouble() }))
                        .put("grocery", f.grocery))
                }
            })

        private fun fromJson(o: JSONObject): Deals {
            val arr = o.optJSONArray("deals") ?: JSONArray()
            val list = (0 until arr.length()).map { i ->
                val x = arr.getJSONObject(i)
                Deal(
                    id = x.optString("id"),
                    merchant = x.optString("merchant"),
                    name = x.optString("name"),
                    priceCents = if (x.isNull("priceCents")) null else x.optLong("priceCents"),
                    priceText = x.optString("priceText"),
                    unit = x.optString("unit"),
                    saleStory = x.optString("saleStory"),
                    validFrom = if (x.isNull("validFrom")) null else x.optLong("validFrom"),
                    validTo = if (x.isNull("validTo")) null else x.optLong("validTo"),
                    flyerId = x.optString("flyerId"),
                    grocery = x.optBoolean("grocery", true),
                    left = x.floatOrNull("left"),
                    top = x.floatOrNull("top"),
                    right = x.floatOrNull("right"),
                    bottom = x.floatOrNull("bottom"),
                    imageUrl = x.optString("imageUrl"),
                )
            }
            val fa = o.optJSONArray("flyers") ?: JSONArray()
            val flyers = (0 until fa.length()).map { i -> flyerFrom(fa.getJSONObject(i)) }
            return Deals(
                o.optBoolean("on", false), o.optString("updated"), list, flyers,
                householdId = o.optString("householdId"), area = o.optString("area"), format = o.optInt("format", 1),
            )
        }

        /** A flier from the app's own file or from the server's reply (same field names). */
        fun flyerFrom(f: JSONObject): Flyer {
            val res = f.optJSONArray("resolutions") ?: JSONArray()
            return Flyer(
                id = f.optString("id"),
                merchant = f.optString("merchant"),
                name = f.optString("name"),
                path = f.optString("path"),
                width = f.optDouble("width", 0.0).toFloat(),
                height = f.optDouble("height", 0.0).toFloat(),
                resolutions = (0 until res.length()).map { res.optDouble(it, 0.0).toFloat() }.filter { it > 0f },
                grocery = f.optBoolean("grocery", true),
            )
        }

        /** A number field that may be missing, null, or 0 meaning "not set" from the server. */
        fun JSONObject.floatOrNull(key: String): Float? =
            if (!has(key) || isNull(key)) null else optDouble(key, Double.NaN).takeIf { !it.isNaN() }?.toFloat()
    }
}
