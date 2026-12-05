package com.pricepulse.shared

import com.pricepulse.shared.net.PriceFetcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs

object PriceChecker {
    /** Aynı anda tek kontrol: WebView ve ağ yükü sıraya girer. */
    private val lock = Mutex()

    /** Vadesi gelen (veya force ise tüm aktif) ürünleri kontrol eder. */
    suspend fun checkDue(force: Boolean = false) {
        val now = nowMillis()
        val slack = 2 * 60_000L // periyodik işlerin sapmasına tolerans
        val due = Store.data.value.items.filter {
            it.active && (force || now - it.lastCheckedAt >= it.intervalMinutes * 60_000L - slack)
        }
        for (item in due) {
            try {
                check(item)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // bir ürün hata verse de diğerleri kontrol edilsin
            }
        }
    }

    /** Bir URL'yi kontrol eder, değişiklik varsa kaydeder, hedefe ulaşıldıysa bildirim gönderir. */
    suspend fun check(item: TrackedItem): TrackedItem = lock.withLock {
        val rules = Store.rulesFor(Fmt.host(item.url))
        val r = PriceFetcher.fetch(item.url, item.selector, allowWebView = true, rules = rules, expected = item.currentPrice)
        val now = nowMillis()

        // Kontrol sürerken kullanıcı kaydı düzenlemiş/silmiş olabilir: güncel halini al.
        val cur = Store.item(item.id) ?: return@withLock item

        val newPrice = r.price
        if (newPrice == null) {
            val upd = cur.copy(
                lastCheckedAt = now,
                lastError = r.error ?: "NOT_FOUND",
                checkCount = cur.checkCount + 1
            )
            Store.updateItem(upd)
            return@withLock upd
        }

        val old = cur.currentPrice
        val changed = old == null || abs(old - newPrice) > 0.005
        if (changed) Store.addPoint(cur.id, newPrice, now)

        val currency = r.currency ?: cur.currency
        val min = cur.targetMin
        val max = cur.targetMax
        val hasTarget = min != null || max != null
        val inRange = hasTarget &&
            (min == null || newPrice >= min) &&
            (max == null || newPrice <= max)

        var notified = cur.inRangeNotified
        if (inRange) {
            if (changed || !notified) {
                postNotification(
                    cur.id,
                    t("notif_target_title"),
                    t("notif_target_text", cur.title, Fmt.price(newPrice, currency), Fmt.target(min, max, currency))
                )
                notified = true
            }
        } else {
            notified = false
            if (changed && old != null && newPrice < old && cur.notifyOnDrop) {
                postNotification(
                    cur.id,
                    t("notif_drop_title"),
                    t("notif_drop_text", cur.title, Fmt.price(old, currency), Fmt.price(newPrice, currency))
                )
            }
        }

        val upd = cur.copy(
            currentPrice = newPrice,
            previousPrice = if (changed) old else cur.previousPrice,
            currency = currency,
            lastCheckedAt = now,
            lastError = null,
            checkCount = cur.checkCount + 1,
            inRangeNotified = notified
        )
        Store.updateItem(upd)
        upd
    }
}
