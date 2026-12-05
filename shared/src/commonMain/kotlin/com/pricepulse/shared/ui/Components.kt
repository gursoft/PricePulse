@file:OptIn(org.jetbrains.compose.resources.ExperimentalResourceApi::class)

package com.pricepulse.shared.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pricepulse.shared.Fmt
import com.pricepulse.shared.I18n
import com.pricepulse.shared.PricePoint
import com.pricepulse.shared.httpUserAgent
import com.pricepulse.shared.net.Http
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.decodeToImageBitmap

/** Favicon'ları bir kez indirip bellekte tutar. */
object FaviconCache {
    private val cache = mutableMapOf<String, ImageBitmap?>()

    suspend fun load(url: String): ImageBitmap? {
        if (cache.containsKey(url)) return cache[url]
        val bmp = try {
            val bytes: ByteArray = Http.client.get(url) { header(HttpHeaders.UserAgent, httpUserAgent()) }.body()
            bytes.decodeToImageBitmap()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        cache[url] = bmp
        return bmp
    }
}

/** Sitenin faviconu; yüklenemezse başlığın baş harfi. */
@Composable
fun Favicon(url: String?, title: String, size: Dp, modifier: Modifier = Modifier) {
    var bmp by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bmp = if (url.isNullOrBlank()) null else FaviconCache.load(url)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(bitmap = b, contentDescription = null, modifier = Modifier.fillMaxSize().padding(size / 7))
        } else {
            Text(
                text = title.trim().firstOrNull()?.uppercase() ?: "?",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** Fiyatın zaman içindeki değişimini basamaklı çizgiyle gösterir. */
@Composable
fun PriceChart(points: List<PricePoint>, currency: String, endTime: Long, modifier: Modifier = Modifier) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val textColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val style = TextStyle(color = textColor, fontSize = 11.sp)

    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas
        val padL = 12.dp.toPx()
        val padR = 12.dp.toPx()
        val padT = 22.dp.toPx()
        val padB = 24.dp.toPx()
        val w = size.width - padL - padR
        val h = size.height - padT - padB

        val minP = points.minOf { it.price }
        val maxP = points.maxOf { it.price }
        val range = maxP - minP
        val t0 = points.first().checkedAt
        val t1 = maxOf(points.last().checkedAt, endTime)
        val tr = maxOf(1L, t1 - t0).toFloat()

        fun px(t: Long): Float = padL + (t - t0) / tr * w
        fun py(p: Double): Float =
            if (range <= 0.0) padT + h / 2f else padT + (1f - ((p - minP) / range).toFloat()) * h

        drawLine(gridColor, Offset(padL, padT), Offset(padL + w, padT), 1.dp.toPx())
        drawLine(gridColor, Offset(padL, padT + h), Offset(padL + w, padT + h), 1.dp.toPx())

        val path = Path()
        var prevY = py(points[0].price)
        path.moveTo(px(points[0].checkedAt), prevY)
        for (i in 1 until points.size) {
            val x = px(points[i].checkedAt)
            path.lineTo(x, prevY)
            val y = py(points[i].price)
            path.lineTo(x, y)
            prevY = y
        }
        path.lineTo(px(t1), prevY)
        drawPath(path, lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        for (p in points) drawCircle(lineColor, 4.dp.toPx(), Offset(px(p.checkedAt), py(p.price)))

        // Etiketler
        drawText(measurer, Fmt.price(maxP, currency), Offset(padL, padT - 18.dp.toPx()), style)
        drawText(measurer, Fmt.shortDate(t0), Offset(padL, size.height - 16.dp.toPx()), style)
        if (range > 0.0) {
            val r = measurer.measure(Fmt.price(minP, currency), style)
            drawText(r, color = textColor, topLeft = Offset(padL + w - r.size.width, padT + h - 18.dp.toPx()))
        }
        val re = measurer.measure(Fmt.shortDate(t1), style)
        drawText(re, color = textColor, topLeft = Offset(padL + w - re.size.width, size.height - 16.dp.toPx()))
    }
}

/** Üst çubukta dil değiştirme bayrakları (TR / EN). Seçim kalıcıdır. */
@Composable
fun LanguageFlags() {
    val current = I18n.lang
    FlagButton("🇹🇷", current == "tr") { I18n.setLanguage("tr") }
    FlagButton("🇬🇧", current == "en") { I18n.setLanguage("en") }
}

@Composable
private fun FlagButton(flag: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .size(36.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White.copy(alpha = 0.35f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(flag, fontSize = 20.sp)
    }
}

/** Uygulama logosu: fiyat etiketi + nabız çizgisi (çubuğun rengine göre). */
@Composable
fun AppLogo(tint: Color, cutout: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(width = 35.dp, height = 20.dp)) {
        val k = size.width / 56f
        fun x(v: Float) = (v - 26f) * k
        fun y(v: Float) = (v - 38f) * k
        val tag = Path().apply {
            fillType = PathFillType.EvenOdd
            moveTo(x(26f), y(54f)); lineTo(x(40f), y(38f)); lineTo(x(78f), y(38f))
            quadraticBezierTo(x(82f), y(38f), x(82f), y(42f))
            lineTo(x(82f), y(66f))
            quadraticBezierTo(x(82f), y(70f), x(78f), y(70f))
            lineTo(x(40f), y(70f)); close()
            addOval(androidx.compose.ui.geometry.Rect(x(34.5f), y(50.5f), x(41.5f), y(57.5f)))
        }
        drawPath(tag, tint)
        val pulse = Path().apply {
            moveTo(x(46f), y(54f)); lineTo(x(54f), y(54f)); lineTo(x(58f), y(43f))
            lineTo(x(64f), y(63f)); lineTo(x(68f), y(54f)); lineTo(x(77f), y(54f))
        }
        drawPath(pulse, cutout, style = Stroke(width = 3.6f * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
