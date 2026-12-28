package com.noire.radioworld

import android.annotation.SuppressLint
import android.content.ComponentName
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.noire.radioworld.player.RadioPlaybackService
import org.json.JSONArray
import org.json.JSONObject

class GlobeActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val token = SessionToken(
            this,
            ComponentName(this, RadioPlaybackService::class.java)
        )

        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future

        future.addListener({
            controller = runCatching { future.get() }.getOrNull()
        }, mainExecutor)

        webView = WebView(this).apply {
            addJavascriptInterface(RecBridge(this@GlobeActivity), "RecBridge")
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
            clearCache(true)
            webChromeClient = object : android.webkit.WebChromeClient() {
                override fun onConsoleMessage(m: android.webkit.ConsoleMessage): Boolean {
                    android.util.Log.e("GLOBEJS", m.message() + " @ line " + m.lineNumber())
                    return true
                }
            }
            webViewClient = WebViewClient()
            addJavascriptInterface(Bridge(), "AndroidBridge")
            loadUrl("file:///android_asset/globe.html")
        }

        setContentView(webView)
    }

    inner class Bridge {

        @JavascriptInterface
        fun play(url: String, name: String) {
            runOnUiThread {
                controller?.apply {
                    setMediaItem(
                        MediaItem.Builder()
                            .setUri(url)
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(name)
                                    .build()
                            )
                            .build()
                    )
                    prepare()
                    play()
                }
            }
        }

        @JavascriptInterface
        fun saveFavorite(name: String, url: String, country: String, codec: String, bitrate: Int) {
            val prefs = getSharedPreferences("noire_radio", MODE_PRIVATE)
            val arr = JSONArray(prefs.getString("favorite_stations", "[]") ?: "[]")
            val next = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i)
                if (o != null && o.optString("url") != url) next.put(o)
            }
            next.put(
                JSONObject()
                    .put("name", name)
                    .put("url", url)
                    .put("country", country)
                    .put("codec", codec)
                    .put("bitrate", bitrate)
            )
            prefs.edit().putString("favorite_stations", next.toString()).apply()
            addUrl(prefs, url)
        }

        @JavascriptInterface
        fun removeFavorite(url: String) {
            val prefs = getSharedPreferences("noire_radio", MODE_PRIVATE)
            val arr = JSONArray(prefs.getString("favorite_stations", "[]") ?: "[]")
            val next = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i)
                if (o != null && o.optString("url") != url) next.put(o)
            }
            prefs.edit().putString("favorite_stations", next.toString()).apply()

            val urls = JSONArray(prefs.getString("favorite_urls", "[]") ?: "[]")
            val nextUrls = JSONArray()
            for (i in 0 until urls.length()) {
                val v = urls.optString(i)
                if (v != url) nextUrls.put(v)
            }
            prefs.edit().putString("favorite_urls", nextUrls.toString()).apply()
        }

        @JavascriptInterface
        fun getFavorites(): String {
            return getSharedPreferences("noire_radio", MODE_PRIVATE)
                .getString("favorite_stations", "[]") ?: "[]"
        }

        private fun addUrl(prefs: android.content.SharedPreferences, url: String) {
            val urls = JSONArray(prefs.getString("favorite_urls", "[]") ?: "[]")
            var found = false
            for (i in 0 until urls.length()) {
                if (urls.optString(i) == url) { found = true; break }
            }
            if (found) return
            val next = JSONArray()
            for (i in 0 until urls.length()) next.put(urls.optString(i))
            next.put(url)
            prefs.edit().putString("favorite_urls", next.toString()).apply()
        }

        @JavascriptInterface
        fun toggleFavorite(url: String): Boolean {
            val prefs = getSharedPreferences("noire_radio", MODE_PRIVATE)
            val arr = JSONArray(prefs.getString("favorite_urls", "[]") ?: "[]")
            var found = false
            for (i in 0 until arr.length()) {
                if (arr.optString(i) == url) { found = true; break }
            }
            val next = JSONArray()
            if (found) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v != url) next.put(v)
                }
            } else {
                for (i in 0 until arr.length()) next.put(arr.optString(i))
                next.put(url)
            }
            prefs.edit().putString("favorite_urls", next.toString()).apply()
            return !found
        }

        @JavascriptInterface
        fun favoriteUrls(): String {
            return getSharedPreferences("noire_radio", MODE_PRIVATE)
                .getString("favorite_urls", "[]") ?: "[]"
        }

        @JavascriptInterface
        fun close() {
            runOnUiThread { finish() }
        }
    }

    override fun onDestroy() {
        webView.destroy()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onDestroy()
    }
}


class RecBridge(private val ctx: android.content.Context) {
    private var rec: StreamRecorder? = null

    @android.webkit.JavascriptInterface
    fun recStart(url: String, name: String): String = try {
        val r = rec ?: StreamRecorder(ctx).also { rec = it }
        val n = r.start(url, name)
        if (n != null) "{\"ok\":true,\"name\":\"$n\"}" else "{\"error\":\"${r.lastError ?: "snimanje nije počelo"}\"}"
    } catch (e: Exception) {
        "{\"error\":\"${e.message ?: "greška"}\"}"
    }

    @android.webkit.JavascriptInterface
    fun recStop(): String = try {
        val n = rec?.stop()
        rec = null
        "{\"name\":\"${n ?: "snimak"}\"}"
    } catch (e: Exception) {
        "{\"error\":\"${e.message ?: "greška"}\"}"
    }

    @android.webkit.JavascriptInterface
    fun recordings(): String = try {
        val dir = java.io.File(ctx.getExternalFilesDir(null), "recordings")
        val arr = (dir.listFiles() ?: emptyArray()).sortedByDescending { it.lastModified() }
        arr.joinToString(",", "[", "]") { "{\"name\":\"${it.name}\",\"size\":${it.length()}}" }
    } catch (e: Exception) { "[]" }
}
