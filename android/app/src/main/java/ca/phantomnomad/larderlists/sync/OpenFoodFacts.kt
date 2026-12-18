package ca.phantomnomad.larderlists.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** What Open Food Facts knows about a barcode. */
data class FoundProduct(val name: String, val brand: String)

/**
 * Looks up barcodes in Open Food Facts (openfoodfacts.org), a free, open database of food products.
 * Only the barcode number is sent. Returns null when the product isn't known or there's no connection.
 */
object OpenFoodFacts {
    private const val USER_AGENT = "LarderLists/0.4 (https://github.com/ThreeHundredBaud/larder-lists)"

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun lookup(code: String): FoundProduct? = withContext(Dispatchers.IO) {
        if (code.isBlank() || !code.all { it.isDigit() }) return@withContext null
        val request = Request.Builder()
            .url("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name,product_name_en,product_name_fr,brands")
            .header("User-Agent", USER_AGENT)
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string().orEmpty())
                if (json.optInt("status", 0) != 1) return@use null
                val product = json.optJSONObject("product") ?: return@use null
                val name = listOf("product_name", "product_name_en", "product_name_fr")
                    .map { product.optString(it).trim() }
                    .firstOrNull { it.isNotEmpty() }
                    ?: return@use null
                FoundProduct(name = name, brand = product.optString("brands").substringBefore(',').trim())
            }
        }.getOrNull()
    }
}
