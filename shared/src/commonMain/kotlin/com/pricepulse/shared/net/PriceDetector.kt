package com.pricepulse.shared.net

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element
import com.pricepulse.shared.Urls
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class FetchResult(
    val price: Double? = null,
    val currency: String? = null,
    val title: String? = null,
    val faviconUrl: String? = null,
    val error: String? = null,
    /** Fiyatı üreten CSS seçici (otomatik tespitte null). */
    val selector: String? = null
)

/**
 * HTML içinden fiyat bulur. Sıra:
 * 0) Kullanıcının işaretlediği CSS seçici (varsa yalnızca o)
 * 1) JSON-LD (schema.org Product/Offer)
 * 2) <meta> etiketleri (og/product:price:amount)
 * 3) itemprop="price"
 * 4) class/id içinde "price"/"fiyat" geçen öğeler (üstü çizili/eski fiyatlar elenir)
 */
object PriceDetector {

    private val badMarker = Regex(
        "(^|[\\s_-])(old|eski|was|before|strike|through|taksit|installment|kargo|shipping)([\\s_-]|$)"
    )
    private val strikeTags = setOf("del", "s", "strike")

    fun detect(html: String, baseUrl: String, selector: String?): FetchResult {
        val doc = Ksoup.parse(html, baseUrl)
        val title = doc.select("meta[property=og:title]").attr("content")
            .ifBlank { doc.title() }.trim().ifBlank { null }
        val favicon = findFavicon(doc, baseUrl)

        var price: Double? = null
        var currency: String? = null

        if (!selector.isNullOrBlank()) {
            val el = try {
                doc.select(selector).first()
            } catch (e: Exception) {
                null
            }
            if (el != null) {
                val txt = el.attr("content").ifBlank { el.text() }
                price = PriceParser.parse(txt)
                currency = PriceParser.detectCurrency(txt)
            }
        } else {
            fromJsonLd(doc)?.let { price = it.first; currency = PriceParser.symbolFor(it.second) }
            if (price == null) fromMeta(doc)?.let { price = it.first; currency = it.second }
            if (price == null) fromItemprop(doc)?.let { price = it.first; currency = it.second }
            if (price == null) fromHeuristic(doc)?.let { price = it.first; currency = it.second }
        }
        return FetchResult(price, currency, title, favicon)
    }

    // ---- 1) JSON-LD ---------------------------------------------------------------------------
    private fun fromJsonLd(doc: Document): Pair<Double, String?>? {
        for (script in doc.select("script[type=application/ld+json]")) {
            val raw = script.data().ifBlank { script.html() }.trim()
            if (raw.isEmpty()) continue
            try {
                scan(Json.parseToJsonElement(raw), 0)?.let { return it }
            } catch (e: Exception) {
                // bozuk JSON-LD'yi yoksay
            }
        }
        return null
    }

    private fun scan(node: JsonElement?, depth: Int): Pair<Double, String?>? {
        if (node == null || depth > 8) return null
        when (node) {
            is JsonArray -> {
                for (c in node) scan(c, depth + 1)?.let { return it }
            }
            is JsonObject -> {
                node["offers"]?.let { o -> scan(o, depth + 1)?.let { return it } }
                val p = node["price"] ?: node["lowPrice"]
                if (p is JsonPrimitive) {
                    PriceParser.parseMachine(p.content)?.let { d ->
                        val cur = (node["priceCurrency"] as? JsonPrimitive)?.content?.ifBlank { null }
                        return d to cur
                    }
                }
                for (key in listOf("@graph", "mainEntity", "hasVariant", "itemOffered")) {
                    node[key]?.let { c -> scan(c, depth + 1)?.let { return it } }
                }
            }
            else -> {}
        }
        return null
    }

    // ---- 2) meta ------------------------------------------------------------------------------
    private fun fromMeta(doc: Document): Pair<Double, String?>? {
        val keys = listOf(
            "meta[property=product:price:amount]",
            "meta[property=og:price:amount]",
            "meta[property=product:sale_price:amount]"
        )
        for (k in keys) {
            val content = doc.select(k).first()?.attr("content").orEmpty()
            val v = PriceParser.parseMachine(content) ?: continue
            val cur = doc.select("meta[property=product:price:currency], meta[property=og:price:currency]")
                .first()?.attr("content")
            return v to (PriceParser.symbolFor(cur) ?: PriceParser.detectCurrency(content))
        }
        return null
    }

    // ---- 3) itemprop --------------------------------------------------------------------------
    private fun fromItemprop(doc: Document): Pair<Double, String?>? {
        for (el in doc.select("[itemprop=price]")) {
            val txt = el.attr("content").ifBlank { el.text() }
            val v = PriceParser.parseMachine(txt) ?: continue
            val curEl = doc.select("[itemprop=priceCurrency]").first()
            val cur = curEl?.let { it.attr("content").ifBlank { it.text() } }
            return v to (PriceParser.symbolFor(cur) ?: PriceParser.detectCurrency(txt))
        }
        return null
    }

    // ---- 4) sezgisel --------------------------------------------------------------------------
    private fun fromHeuristic(doc: Document): Pair<Double, String?>? {
        val candidates = doc.select(
            "[class*=price], [class*=fiyat], [id*=price], [id*=fiyat], [data-price]"
        ).filter { isGood(it) }

        // Önce para birimi içerenler, sonra yalnızca rakam içerenler.
        for (strict in listOf(true, false)) {
            for (el in candidates) {
                val txt = textOf(el)
                if (txt.isEmpty() || txt.length > 40) continue
                val cur = PriceParser.detectCurrency(txt)
                if (strict && cur == null) continue
                val v = PriceParser.parse(txt) ?: continue
                return v to cur
            }
        }
        return null
    }

    private fun textOf(el: Element): String =
        el.attr("content").ifBlank { el.attr("data-price") }.ifBlank { el.text() }.trim()

    private fun isGood(el: Element): Boolean {
        var cur: Element? = el
        var depth = 0
        while (cur != null) {
            if (cur.tagName().lowercase() in strikeTags) return false
            if (depth <= 3) {
                val marker = (cur.className() + " " + cur.id()).lowercase()
                if (badMarker.containsMatchIn(marker)) return false
            }
            cur = cur.parent()
            depth++
        }
        return true
    }

    // ---- favicon ------------------------------------------------------------------------------
    private fun findFavicon(doc: Document, baseUrl: String): String {
        val links = doc.select("link[rel][href]")
            .filter { it.attr("rel").lowercase().contains("icon") }
            .filter { !it.attr("href").lowercase().substringBefore('?').endsWith(".svg") }
        val best = links.firstOrNull { it.attr("rel").lowercase().contains("apple") }
            ?: links.firstOrNull()
        val abs = best?.absUrl("href").orEmpty()
        return abs.ifBlank { Urls.googleFavicon(baseUrl) }
    }
}
