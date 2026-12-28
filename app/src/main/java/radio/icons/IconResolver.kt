package radio.icons

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class IconResolver(
    private val cache: IconCache,
    baseClient: OkHttpClient = OkHttpClient(),
    private val useExternalServices: Boolean = true,
) {
    private val client = baseClient.newBuilder()
        .callTimeout(4, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .dns(PublicOnlyDns)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = ConcurrentHashMap<String, Deferred<StationIcon?>>()
    private val limiter = Semaphore(4)

    fun siteHost(streamUrl: String, homepage: String? = null): String? {
        homepage?.toHttpUrlOrNull()?.let { return it.host }
        val url = streamUrl.toHttpUrlOrNull() ?: return null
        val labels = url.host.split('.')
        val parent = url.topPrivateDomain()
        val isStreamSubdomain = STREAM_LABEL.matches(labels.first())
        val host = if (parent != null && isStreamSubdomain) parent else url.host
        if (SHARED_PROVIDERS.any { host == it || host.endsWith(".$it") }) return null
        val port = url.port
        return if (port == 443) host else "$host:$port"
    }

    fun peek(host: String): CacheResult = cache.peek(host)

    suspend fun resolve(host: String): StationIcon? {
        when (val cached = withContext(Dispatchers.IO) { cache.get(host) }) {
            is CacheResult.Hit -> return cached.icon
            CacheResult.Negative -> return null
            CacheResult.Miss -> Unit
        }
        val job = inFlight.computeIfAbsent(host) {
            scope.async(start = CoroutineStart.LAZY) {
                limiter.withPermit { runCatching { discover(host) }.getOrNull() }
            }
        }
        job.invokeOnCompletion { inFlight.remove(host, job) }
        return job.await()
    }

    private class Attempt { var transientFailure = false }
    private class Found(val candidate: IconCandidate, val info: ImageInfo, val bytes: ByteArray) {
        val score = if (info.isVector) Int.MAX_VALUE else minOf(info.width, info.height)
    }

    private fun discover(host: String): StationIcon? {
        (cache.get(host) as? CacheResult.Hit)?.let { return it.icon }
        val root = "https://$host/".toHttpUrlOrNull() ?: return null
        val attempt = Attempt()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12)

        val page = fetch(root, "text/html", MAX_HTML, truncate = true, attempt)
        val html = page?.let { String(it.second) }
        val pageUrl = page?.first?.toString() ?: root.toString()
        val fromHtml = html?.let { IconHtmlParser.parse(it, pageUrl) }.orEmpty()

        val homeHost = html?.let { extractStreamHome(it) }?.toHttpUrlOrNull()?.host
            ?.takeIf { it != host }
        val homeHtml = homeHost?.let { h ->
            "https://$h/".toHttpUrlOrNull()?.let { hu ->
                fetch(hu, "text/html", MAX_HTML, truncate = true, attempt)
                    ?.let { (u, b) -> IconHtmlParser.parse(String(b), u.toString()) }
            }
        }.orEmpty()
        val declared = fromHtml + homeHtml
        val hosts = listOfNotNull(host, homeHost)

        val standard = hosts.flatMap { h ->
            listOf("apple-touch-icon.png", "apple-touch-icon-precomposed.png", "favicon.ico")
                .map { IconCandidate("https://$h/$it", IconSource.STANDARD_PATH) }
        }

        var best = pickBest(IconRanking.order(declared).take(8), null, deadline, attempt)
        if (best == null || best.score < IconRanking.GOOD_PX) {
            best = pickBest(standard, best, deadline, attempt)
        }
        if (useExternalServices && (best == null || best.score < 96)) {
            val external = hosts.flatMap { h ->
                listOf(
                    "https://www.google.com/s2/favicons?domain=$h&sz=256",
                    "https://icons.duckduckgo.com/ip3/$h.ico",
                ).map { IconCandidate(it, IconSource.EXTERNAL) }
            }
            best = pickBest(external, best, deadline, attempt)
        }

        if (best == null || best.score < 96) {
            extractStreamTitle(html)?.let { title ->
                RadioBrowserLogos.lookupBlocking(title)?.toHttpUrlOrNull()?.let { u ->
                    best = pickBest(
                        listOf(IconCandidate(u.toString(), IconSource.EXTERNAL)),
                        best, deadline, attempt,
                    )
                }
            }
        }

        val winner = best
        if (winner == null) {
            cache.putNegative(host, if (attempt.transientFailure) TEN_MINUTES else ONE_DAY)
            return null
        }
        val ttl = if (attempt.transientFailure) ONE_DAY else 7 * ONE_DAY
        return cache.put(host, winner.candidate, winner.info, winner.bytes, ttl)
    }

    private fun extractStreamHome(html: String): String? {
        val m = Regex("(?i)stream\\s*url[\\s\\S]{0,400}?(https?://[^\\s\"'<>]+)").find(html)
        return m?.groupValues?.get(1)
    }

    private fun pickBest(
        candidates: List<IconCandidate>,
        current: Found?,
        deadline: Long,
        attempt: Attempt,
    ): Found? {
        var best = current
        for (c in candidates) {
            if (best != null && best.score >= IconRanking.GOOD_PX) break
            if (System.nanoTime() > deadline) { attempt.transientFailure = true; break }
            if (c.source == IconSource.SOCIAL && best != null && best.score >= 96) continue
            val url = c.url.toHttpUrlOrNull() ?: continue
            val (_, bytes) = fetch(url, "image/*", MAX_IMAGE, truncate = false, attempt) ?: continue
            val info = ImageProbe.probe(bytes) ?: continue
            if (!IconRanking.isUsable(c.source, info)) continue
            val found = Found(c, info, bytes)
            if (best == null || found.score > best.score) best = found
        }
        return best
    }

    private fun fetch(
        start: HttpUrl, accept: String, maxBytes: Long, truncate: Boolean, attempt: Attempt,
    ): Pair<HttpUrl, ByteArray>? {
        var url = start
        repeat(MAX_REDIRECTS + 1) {
            if (!url.isHttps || IP_LITERAL.matches(url.host)) return null
            val request = Request.Builder().url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", accept)
                .build()
            try {
                client.newCall(request).execute().use { res ->
                    if (res.isRedirect) {
                        url = res.header("Location")?.let(url::resolve) ?: return null
                        return@use
                    }
                    if (res.code == 429 || res.code >= 500) attempt.transientFailure = true
                    if (!res.isSuccessful) return null
                    val source = res.body?.source() ?: return null
                    val tooBig = source.request(maxBytes + 1)
                    if (tooBig && !truncate) return null
                    val bytes = source.buffer.readByteArray(minOf(source.buffer.size, maxBytes))
                    return url to bytes
                }
            } catch (_: UnknownHostException) {
                attempt.transientFailure = true
                return null
            } catch (_: IOException) {
                attempt.transientFailure = true
                return null
            }
        }
        return null
    }

    private object PublicOnlyDns : Dns {
        override fun lookup(hostname: String): List<InetAddress> =
            Dns.SYSTEM.lookup(hostname).filter { it.isPublic() }
                .ifEmpty { throw UnknownHostException("No public address for $hostname") }

        private fun InetAddress.isPublic(): Boolean {
            if (isAnyLocalAddress || isLoopbackAddress || isLinkLocalAddress ||
                isSiteLocalAddress || isMulticastAddress
            ) return false
            val first = address[0].toInt() and 0xFF
            val second = address[1].toInt() and 0xFF
            return if (this is Inet6Address) (first and 0xFE) != 0xFC
            else !(first == 100 && second in 64..127)
        }
    }

    private fun extractStreamTitle(html: String?): String? {
        val body: String = html ?: return null
        val text: String = runCatching { Jsoup.parse(body).text() }.getOrNull() ?: return null
        val m = Regex(
            "(?i)stream\\s*title[:\\s]+(.+?)\\s*(?:content type|stream genre|stream url|current song|copyright)"
        ).find(text) ?: return null
        val raw: String = m.groupValues.getOrNull(1) ?: return null
        val title: String = raw.substringBefore(" (").trim()
        return if (title.length in 2..80) title else null
    }

    private companion object {
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36"
        const val MAX_REDIRECTS = 1
        const val MAX_HTML = 512L * 1024
        const val MAX_IMAGE = 2L * 1024 * 1024
        const val TEN_MINUTES = 10 * 60 * 1000L
        const val ONE_DAY = 24 * 60 * 60 * 1000L
        val IP_LITERAL = Regex("""(\d{1,3}\.){3}\d{1,3}|.*:.*""")
        val STREAM_LABEL = Regex("""(stream|streaming|live|listen|icecast|shoutcast|radio|cast|s)\d*""")
        val SHARED_PROVIDERS = setOf(
            "streamtheworld.com", "zeno.fm", "radiojar.com", "streamguys1.com",
            "akamaized.net", "cloudfront.net",
        )
    }
}
