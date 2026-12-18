package ca.phantomnomad.larderlists.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings for this phone only (not synced). */
class AppSettings private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _productLanguage = MutableStateFlow(prefs.getString(KEY_PRODUCT_LANGUAGE, null) ?: DEFAULT_LANGUAGE)

    /**
     * The language to name scanned products in ("en", "fr"), when Open Food Facts has a name in it.
     * Nothing is translated: products with no name in this language keep the name they have.
     */
    val productLanguage: StateFlow<String> = _productLanguage.asStateFlow()

    fun setProductLanguage(code: String) {
        prefs.edit().putString(KEY_PRODUCT_LANGUAGE, code).apply()
        _productLanguage.value = code
    }

    companion object {
        const val DEFAULT_LANGUAGE = "en"
        private const val KEY_PRODUCT_LANGUAGE = "productLanguage"

        /** The languages offered, as (code, name in that language). */
        val LANGUAGES = listOf("en" to "English", "fr" to "Français")

        @Volatile
        private var instance: AppSettings? = null

        fun get(context: Context): AppSettings = instance ?: synchronized(this) {
            instance ?: AppSettings(context).also { instance = it }
        }
    }
}
