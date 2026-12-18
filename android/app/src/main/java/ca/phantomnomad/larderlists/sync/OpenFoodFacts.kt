package ca.phantomnomad.larderlists.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** What Open Food Facts knows about a barcode. */
data class FoundProduct(
    val name: String,
    val brand: String,
    /** Its Open Food Facts categories, like "en:dairies", "en:cheeses" (general first). */
    val categories: List<String> = emptyList(),
)

/**
 * Looks up barcodes in Open Food Facts (openfoodfacts.org), a free, open database of food products.
 * Only the barcode number is sent. Returns null when the product isn't known or there's no connection.
 */
object OpenFoodFacts {
    private const val USER_AGENT = "LarderLists/0.5 (https://github.com/ThreeHundredBaud/larder-lists)"

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    /**
     * The product's name in [language] ("en", "fr") when Open Food Facts has one, otherwise the name
     * it does have (nothing is translated).
     */
    suspend fun lookup(code: String, language: String = "en"): FoundProduct? = withContext(Dispatchers.IO) {
        if (code.isBlank() || !code.all { it.isDigit() }) return@withContext null
        val lang = language.lowercase().filter { it in 'a'..'z' }.take(3).ifEmpty { "en" }
        val fields = listOf(
            "lang", "product_name", "product_name_$lang", "generic_name_$lang",
            "product_name_en", "product_name_fr", "brands", "categories_tags",
        ).distinct().joinToString(",")
        val request = Request.Builder()
            .url("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=$fields")
            .header("User-Agent", USER_AGENT)
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string().orEmpty())
                if (json.optInt("status", 0) != 1) return@use null
                val product = json.optJSONObject("product") ?: return@use null
                // "product_name" is in the product's own main language ("lang"), which for many
                // Canadian products is French. So: the name in your language first, then the main
                // name if that's already your language, then a general description in your language
                // ("Pie filling"), and only then whatever name there is.
                val mainIsMine = product.optString("lang").equals(lang, ignoreCase = true)
                val name = listOfNotNull(
                    "product_name_$lang",
                    "product_name".takeIf { mainIsMine },
                    "generic_name_$lang",
                    "product_name",
                    "product_name_en",
                    "product_name_fr",
                )
                    .map { product.optString(it).trim() }
                    .firstOrNull { it.isNotEmpty() }
                    ?: return@use null
                val tags = product.optJSONArray("categories_tags")
                val categories = (0 until (tags?.length() ?: 0)).map { tags!!.optString(it) }.filter { it.isNotBlank() }
                FoundProduct(name = name, brand = product.optString("brands").substringBefore(',').trim(), categories = categories)
            }
        }.getOrNull()
    }
}
