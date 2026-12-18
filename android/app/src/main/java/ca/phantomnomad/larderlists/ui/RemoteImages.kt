package ca.phantomnomad.larderlists.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Downloads pictures (flier pieces, product photos) and keeps recent ones in memory. */
object RemoteImages {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    // About 48 MB of pictures: plenty for a flier at a couple of zoom levels.
    private val cache = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    fun cached(url: String): ImageBitmap? = cache.get(url)

    /** The picture at [url], or null if it can't be downloaded or read. */
    suspend fun load(url: String): ImageBitmap? {
        cache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                http.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val bytes = response.body?.bytes() ?: return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }
            }.getOrNull()?.also { cache.put(url, it) }
        }
    }
}

/** A picture from the web; empty space until it has loaded (or if it can't be). */
@Composable
fun RemoteImage(url: String, contentDescription: String?, modifier: Modifier = Modifier) {
    var image by remember(url) { mutableStateOf(RemoteImages.cached(url)) }
    LaunchedEffect(url) {
        if (image == null && url.isNotBlank()) image = RemoteImages.load(url)
    }
    val current = image
    if (current != null) {
        Image(current, contentDescription, modifier, contentScale = ContentScale.Fit)
    } else {
        Box(modifier)
    }
}
