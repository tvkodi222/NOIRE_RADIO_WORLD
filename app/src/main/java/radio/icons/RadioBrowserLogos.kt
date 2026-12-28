package radio.icons

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object RadioBrowserLogos {
    private val client = OkHttpClient.Builder()
        .callTimeout(5, TimeUnit.SECONDS)
        .build()

    fun lookupBlocking(name: String): String? = runCatching {
        val q = URLEncoder.encode(name, "UTF-8")
        val req = Request.Builder()
            .url("https://all.api.radio-browser.info/json/stations/search?name=$q&limit=8&order=votes&reverse=true")
            .header("User-Agent", "NoireRadioWorld/1.0")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@runCatching null
            val arr = JSONArray(res.body?.string() ?: return@runCatching null)
            var hit: String? = null
            for (i in 0 until arr.length()) {
                val f = arr.getJSONObject(i).optString("favicon").trim()
                if (f.startsWith("http")) { hit = f; break }
            }
            hit
        }
    }.getOrNull()

    suspend fun lookup(name: String): String? = withContext(Dispatchers.IO) { lookupBlocking(name) }
}
