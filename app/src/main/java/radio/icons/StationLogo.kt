package radio.icons

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest

private const val MIN_COVERAGE = 0.5f

@Composable
fun StationLogo(
    name: String,
    streamUrl: String,
    resolver: IconResolver,
    modifier: Modifier = Modifier,
    homepage: String? = null,
    country: String = "",
    size: Dp = 48.dp,
) {
    val host = remember(streamUrl, homepage) { resolver.siteHost(streamUrl, homepage) }
    val boxPx = with(LocalDensity.current) { size.toPx() }

    key(host) {
        val icon by produceState(
            initialValue = host?.let { (resolver.peek(it) as? CacheResult.Hit)?.icon }
        ) {
            if (host != null) value = resolver.resolve(host)
        }
        var loaded by remember { mutableStateOf(false) }
        val usable = icon?.takeIf { it.isVector || it.size >= boxPx * MIN_COVERAGE }

        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (loaded) Color.White else MaterialTheme.colorScheme.secondaryContainer
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (!loaded) {
                val flag = countryFlag(country)
                Text(
                    text = flag ?: initials(name),
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = if (flag != null) (size.value * 0.45f).sp else MaterialTheme.typography.titleMedium.fontSize,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            if (usable != null) {
                val context = LocalContext.current
                val request = remember(usable) {
                    ImageRequest.Builder(context)
                        .data(usable.file)
                        .memoryCacheKey("${usable.url}#${usable.file.lastModified()}")
                        .apply { if (usable.isVector) decoderFactory(SvgDecoder.Factory()) }
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = if (usable.isVector) ContentScale.Fit else ContentScale.Inside,
                    filterQuality = FilterQuality.High,
                    onSuccess = { loaded = true },
                    onError = { loaded = false },
                )
            }
        }
    }
}

private fun initials(name: String): String =
    name.trim().take(2).uppercase()
