package com.pricepulse.shared

import io.ktor.http.Url
import io.ktor.http.encodeURLParameter
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.roundToLong

object Fmt {
    private val tr get() = I18n.lang == "tr"

    private fun group(digits: String, sep: Char): String {
        val sb = StringBuilder()
        digits.forEachIndexed { i, c ->
            if (i > 0 && (digits.length - i) % 3 == 0) sb.append(sep)
            sb.append(c)
        }
        return sb.toString()
    }

    private fun number(v: Double, grouping: Boolean): String {
        val cents = (abs(v) * 100).roundToLong()
        val whole = (cents / 100).toString()
        val frac = (cents % 100).toString().padStart(2, '0')
        val groupSep = if (tr) '.' else ','
        val dec = if (tr) ',' else '.'
        val w = if (grouping) group(whole, groupSep) else whole
        return (if (v < 0) "-" else "") + w + dec + frac
    }

    fun price(p: Double?, currency: String): String =
        if (p == null) "—" else number(p, true) + " " + currency

    /** Giriş alanları için (binlik ayraç olmadan). */
    fun input(p: Double?): String = if (p == null) "" else number(p, false)

    private fun p2(n: Int) = n.toString().padStart(2, '0')

    fun date(ts: Long): String {
        if (ts <= 0) return "—"
        val d = Instant.fromEpochMilliseconds(ts).toLocalDateTime(TimeZone.currentSystemDefault())
        return "${p2(d.dayOfMonth)}.${p2(d.monthNumber)}.${d.year} ${p2(d.hour)}:${p2(d.minute)}"
    }

    fun shortDate(ts: Long): String {
        if (ts <= 0) return "—"
        val d = Instant.fromEpochMilliseconds(ts).toLocalDateTime(TimeZone.currentSystemDefault())
        return "${p2(d.dayOfMonth)}.${p2(d.monthNumber)} ${p2(d.hour)}:${p2(d.minute)}"
    }

    fun interval(minutes: Int): String {
        if (minutes == 1440) return t("interval_daily_once")
        val en = I18n.lang != "tr"
        return when {
            minutes % 1440 == 0 -> {
                val n = minutes / 1440
                if (en) "Every $n days" else "$n günde bir"
            }
            minutes % 60 == 0 -> {
                val n = minutes / 60
                if (en) (if (n == 1) "Every hour" else "Every $n hours") else "$n saatte bir"
            }
            else -> if (en) (if (minutes == 1) "Every minute" else "Every $minutes min") else "$minutes dakikada bir"
        }
    }

    fun host(url: String): String {
        var s = url.substringAfter("://", url)
        s = s.substringBefore('/').substringBefore('?').substringBefore('#').substringBefore(':')
        return s.removePrefix("www.")
    }

    /** Veritabanında saklanan hata kodunu ("DOWNLOAD:..." / "NOT_FOUND") yerelleştirir. */
    fun error(code: String): String =
        if (code.startsWith("DOWNLOAD:")) t("err_download", code.removePrefix("DOWNLOAD:")) else t("err_not_found")

    fun target(min: Double?, max: Double?, cur: String): String = when {
        min != null && max != null -> "${price(min, cur)} – ${price(max, cur)}"
        min != null -> t("target_min_only", price(min, cur))
        max != null -> t("target_max_only", price(max, cur))
        else -> t("target_none")
    }
}

object Urls {
    /** "example.com/x" -> "https://example.com/x"; geçersizse null. */
    fun normalize(input: String): String? {
        var s = input.trim()
        if (s.isEmpty() || s.contains(' ')) return null
        if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "https://$s"
        return try {
            val u = Url(s)
            if (!u.host.contains('.')) null else u.toString()
        } catch (e: Exception) {
            null
        }
    }

    fun googleFavicon(url: String): String =
        "https://www.google.com/s2/favicons?sz=64&domain_url=" + url.encodeURLParameter()
}
