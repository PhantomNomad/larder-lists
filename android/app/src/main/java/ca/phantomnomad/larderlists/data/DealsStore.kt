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
)

/** This week's deals, and when the server last fetched them ([updated] is the server's own marker). */
data class Deals(val on: Boolean = false, val updated: String = "", val deals: List<Deal> = emptyList())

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
            .put("on", d.on)
            .put("updated", d.updated)
            .put("deals", JSONArray().apply {
                d.deals.forEach { x ->
                    put(JSONObject()
                        .put("id", x.id).put("merchant", x.merchant).put("name", x.name)
                        .put("priceCents", x.priceCents ?: JSONObject.NULL).put("priceText", x.priceText)
                        .put("unit", x.unit).put("saleStory", x.saleStory)
                        .put("validFrom", x.validFrom ?: JSONObject.NULL).put("validTo", x.validTo ?: JSONObject.NULL)
                        .put("flyerId", x.flyerId).put("grocery", x.grocery))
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
                )
            }
            return Deals(o.optBoolean("on", false), o.optString("updated"), list)
        }
    }
}
