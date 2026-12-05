package com.pricepulse.shared

import com.pricepulse.shared.net.PriceFetcher
import com.pricepulse.shared.net.PriceParser
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Bildirime dokunulunca açılacak ürün (platform kodundan tetiklenir). */
object NavBus {
    val pending = MutableStateFlow<Long?>(null)
    fun openItem(id: Long) {
        pending.value = id
    }
}

/** Liste ekranının sayfa numarası (ekran değişse de korunur). */
object ListState {
    const val PAGE_SIZE = 8
    var page: Int by mutableStateOf(0)
}

// =================================================================================================
// Detay + istatistik
// =================================================================================================
data class Stats(
    val first: PricePoint,
    val min: PricePoint,
    val max: PricePoint,
    /** Zaman ağırlıklı ortalama fiyat. */
    val avg: Double,
    val changeAbs: Double,
    val changePct: Double?,
    val changes: Int
)

fun computeStats(h: List<PricePoint>): Stats? {
    if (h.isEmpty()) return null
    val first = h.first()
    val last = h.last()
    val diff = last.price - first.price
    val end = maxOf(nowMillis(), last.checkedAt)
    var weighted = 0.0
    var total = 0L
    for (i in h.indices) {
        val to = if (i < h.lastIndex) h[i + 1].checkedAt else end
        val dur = maxOf(0L, to - h[i].checkedAt)
        weighted += h[i].price * dur
        total += dur
    }
    val avg = if (total > 0) weighted / total else h.map { it.price }.average()
    return Stats(
        first = first,
        min = h.minBy { it.price },
        max = h.maxBy { it.price },
        avg = avg,
        changeAbs = diff,
        changePct = if (first.price > 0) diff / first.price * 100.0 else null,
        changes = h.size - 1
    )
}

object Actions {
    private val _checking = MutableStateFlow(false)
    val checking: StateFlow<Boolean> = _checking.asStateFlow()

    fun checkNow(id: Long) {
        if (_checking.value) return
        AppScope.launch {
            _checking.value = true
            try {
                Store.item(id)?.let { PriceChecker.check(it) }
            } finally {
                _checking.value = false
            }
        }
    }

    /** Tüm aktif URL'leri aralığa bakmadan hemen kontrol eder. */
    fun checkAllNow() {
        AppScope.launch { PriceChecker.checkDue(force = true) }
    }

    fun setActive(id: Long, active: Boolean) {
        AppScope.launch { Store.item(id)?.let { Store.updateItem(it.copy(active = active)) } }
    }

    fun delete(id: Long, onDone: () -> Unit = {}) {
        AppScope.launch {
            Store.deleteItem(id)
            withContext(Dispatchers.Main) { onDone() }
        }
    }
}

// =================================================================================================
// Ekle / Düzenle formu (global: elle işaretleme ekranıyla paylaşılır)
// =================================================================================================
enum class IntervalUnit(val labelKey: String) {
    MINUTE("unit_minute"),
    HOUR("unit_hour"),
    PER_DAY("unit_per_day")
}

data class FormState(
    val editingId: Long? = null,
    val url: String = "",
    val title: String = "",
    val faviconUrl: String? = null,
    val selector: String? = null,
    /** Elle işaretlenen öğenin gevşek (sayfalar arası geçerli) seçicisi: etiket.sınıf veya #id */
    val looseSelector: String? = null,
    val price: Double? = null,
    val currency: String = "₺",
    val unit: IntervalUnit = IntervalUnit.HOUR,
    val intervalValue: String = "1",
    val targetMin: String = "",
    val targetMax: String = "",
    val notifyOnDrop: Boolean = true,
    val busy: Boolean = false,
    /** I18n anahtarları */
    val message: String? = null,
    val needManual: Boolean = false,
    val error: String? = null
) {
    val intervalMinutes: Int
        get() {
            val v = intervalValue.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val m = when (unit) {
                IntervalUnit.MINUTE -> v
                IntervalUnit.HOUR -> v * 60
                IntervalUnit.PER_DAY -> 1440 / v
            }
            return m.coerceAtLeast(MIN_INTERVAL_MINUTES)
        }

    companion object {
        /** Mobil işletim sistemlerinin arka plan işleri için pratik alt sınır. */
        const val MIN_INTERVAL_MINUTES = 15
    }
}

object FormController {
    private val _state = MutableStateFlow(FormState())
    val state: StateFlow<FormState> = _state.asStateFlow()
    private var original: TrackedItem? = null

    fun startNew() {
        original = null
        _state.value = FormState()
    }

    fun startEdit(id: Long) {
        val it = Store.item(id) ?: return
        original = it
        val m = it.intervalMinutes
        val (unit, value) = if (m >= 60 && m % 60 == 0) IntervalUnit.HOUR to (m / 60)
        else IntervalUnit.MINUTE to m
        _state.value = FormState(
            editingId = id,
            url = it.url,
            title = it.title,
            faviconUrl = it.faviconUrl,
            selector = it.selector,
            price = it.currentPrice,
            currency = it.currency,
            unit = unit,
            intervalValue = value.toString(),
            targetMin = Fmt.input(it.targetMin),
            targetMax = Fmt.input(it.targetMax),
            notifyOnDrop = it.notifyOnDrop
        )
    }

    fun edit(block: (FormState) -> FormState) {
        _state.update(block)
    }

    /** URL için fiyatı otomatik bulmayı dener (önce bu siteye kayıtlı kurallar). */
    fun detect() {
        val s = _state.value
        val url = Urls.normalize(s.url)
        if (url == null) {
            _state.update { it.copy(error = "err_invalid_url") }
            return
        }
        _state.update { it.copy(url = url, busy = true, error = null, message = null, needManual = false) }
        AppScope.launch {
            val rules = Store.rulesFor(Fmt.host(url))
            val r = PriceFetcher.fetch(url, null, allowWebView = true, rules = rules)
            _state.update { cur ->
                val title = if (cur.title.isBlank()) (r.title ?: cur.title) else cur.title
                val fav = r.faviconUrl ?: cur.faviconUrl ?: Urls.googleFavicon(url)
                if (r.price != null) {
                    cur.copy(
                        busy = false, title = title, faviconUrl = fav,
                        price = r.price, currency = r.currency ?: cur.currency,
                        selector = r.selector, looseSelector = null, needManual = false,
                        message = if (r.selector != null) "msg_found_rule" else "msg_found_auto"
                    )
                } else {
                    cur.copy(
                        busy = false, title = title, faviconUrl = fav,
                        needManual = true, message = "msg_not_found_manual"
                    )
                }
            }
        }
    }

    /** Elle işaretleme ekranından dönen sonuç. */
    fun onPicked(selector: String, loose: String?, price: Double, currency: String?, pageTitle: String?) {
        _state.update {
            it.copy(
                selector = selector,
                looseSelector = loose?.takeIf { l -> l.isNotBlank() },
                price = price,
                currency = currency ?: it.currency,
                title = if (it.title.isBlank()) (pageTitle?.trim().orEmpty()) else it.title,
                faviconUrl = it.faviconUrl ?: Urls.googleFavicon(it.url),
                needManual = false,
                error = null,
                message = "msg_marked_saved"
            )
        }
    }

    fun save(onDone: () -> Unit) {
        val s = _state.value
        val url = Urls.normalize(s.url)
        if (url == null) {
            _state.update { it.copy(error = "err_invalid_url") }
            return
        }
        val price = s.price
        if (price == null) {
            _state.update { it.copy(error = "err_need_price") }
            return
        }
        val min = s.targetMin.takeIf { it.isNotBlank() }?.let { PriceParser.parse(it) }
        val max = s.targetMax.takeIf { it.isNotBlank() }?.let { PriceParser.parse(it) }
        if (min != null && max != null && min > max) {
            _state.update { it.copy(error = "err_min_gt_max") }
            return
        }

        AppScope.launch {
            val now = nowMillis()
            val title = s.title.ifBlank { Fmt.host(url) }
            val fav = s.faviconUrl ?: Urls.googleFavicon(url)
            val orig = original
            if (orig == null) {
                Store.insertItem(
                    TrackedItem(
                        id = 0, url = url, title = title, faviconUrl = fav, selector = s.selector,
                        currency = s.currency, currentPrice = price,
                        targetMin = min, targetMax = max,
                        intervalMinutes = s.intervalMinutes, notifyOnDrop = s.notifyOnDrop,
                        lastCheckedAt = now, checkCount = 1
                    ),
                    firstPrice = price
                )
            } else {
                val cur = Store.item(orig.id) ?: orig
                val old = cur.currentPrice
                val changed = old == null || abs(old - price) > 0.005
                Store.updateItem(
                    cur.copy(
                        url = url, title = title, faviconUrl = fav, selector = s.selector,
                        currency = s.currency, currentPrice = price,
                        previousPrice = if (changed) old else cur.previousPrice,
                        targetMin = min, targetMax = max,
                        intervalMinutes = s.intervalMinutes, notifyOnDrop = s.notifyOnDrop,
                        inRangeNotified = false, lastError = null
                    )
                )
                if (changed) Store.addPoint(cur.id, price, now)
            }
            // Bu sitede işaretlenen alanı hatırla: aynı siteden eklenecek URL'lerde otomatik denenir.
            s.selector?.let { sel ->
                val host = Fmt.host(url)
                Store.upsertRule(host, sel, now)
                s.looseSelector?.takeIf { it != sel }?.let { loose -> Store.upsertRule(host, loose, now - 1) }
            }
            withContext(Dispatchers.Main) { onDone() }
        }
    }
}
