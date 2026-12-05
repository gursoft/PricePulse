package com.pricepulse.shared.net

import com.pricepulse.shared.httpUserAgent
import com.pricepulse.shared.renderPage
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException

object Http {
    val client: HttpClient by lazy {
        HttpClient {
            install(HttpTimeout) {
                requestTimeoutMillis = 25_000
                connectTimeoutMillis = 15_000
            }
            followRedirects = true
            expectSuccess = false
        }
    }
}

object PriceFetcher {

    /**
     * 1) Hızlı yol: HTTP ile HTML indir + fiyatı bul.
     * 2) Bulunamazsa / engellenirse (HTTP 403 vb.): gizli WebView'da sayfayı çalıştır ve
     *    render edilmiş HTML'i aynı dedektörden geçir.
     */
    suspend fun fetch(
        url: String,
        selector: String?,
        allowWebView: Boolean = true,
        rules: List<String> = emptyList(),
        expected: Double? = null
    ): FetchResult {
        var error: String? = null
        var last: FetchResult? = null

        // Kullanıcı bir öğeyi işaretlediyse seçici, işaretlendiği render edilmiş sayfaya göredir:
        // önce WebView'da çalıştır. Statik HTML yapısı farklı olabilir (yanlış öğeyi seçer).
        val marked = !selector.isNullOrBlank()
        if (marked && allowWebView) {
            val rendered = renderPage(url, listOfNotNull(selector) + rules)
            if (rendered != null) {
                val r = detectAll(rendered, url, selector, rules)
                if (r.price != null) return r
                last = r
            }
        }

        val html = try {
            download(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "DOWNLOAD:${e.message}"
            null
        }
        if (html != null) {
            val r = detectAll(html, url, selector, rules)
            // İşaretli fiyat varken statik sonuç beklenen fiyattan çok saparsa güvenme.
            val sane = !marked || expected == null || r.price == null ||
                kotlin.math.abs(r.price - expected) <= expected * 0.5
            if (r.price != null && sane) return r
            if (last == null) last = r.copy(price = null)
        }

        if (allowWebView && !marked) {
            val rendered = renderPage(url, listOfNotNull(selector) + rules)
            if (rendered != null) {
                error = null // sayfa yüklendi; sorun indirme değil, fiyatın bulunamaması
                val r = detectAll(rendered, url, selector, rules)
                if (r.price != null) return r
                last = r.copy(title = r.title ?: last?.title)
            }
        }
        return (last ?: FetchResult()).copy(error = error ?: "NOT_FOUND")
    }

    /** 1) Ürüne kayıtlı seçici  2) bu siteye kayıtlı kurallar  3) otomatik tespit */
    private fun detectAll(html: String, url: String, selector: String?, rules: List<String>): FetchResult {
        if (selector != null) {
            val r = PriceDetector.detect(html, url, selector)
            if (r.price != null) return r.copy(selector = selector)
        }
        for (rule in rules) {
            if (rule == selector) continue
            val r = PriceDetector.detect(html, url, rule)
            if (r.price != null) return r.copy(selector = rule)
        }
        return PriceDetector.detect(html, url, null)
    }

    private suspend fun download(url: String): String {
        val resp = Http.client.get(url) {
            header(HttpHeaders.UserAgent, httpUserAgent())
            header(HttpHeaders.AcceptLanguage, "tr-TR,tr;q=0.9,en;q=0.8")
        }
        if (!resp.status.isSuccess()) throw IllegalStateException("HTTP ${resp.status.value}")
        return resp.bodyAsText()
    }
}
