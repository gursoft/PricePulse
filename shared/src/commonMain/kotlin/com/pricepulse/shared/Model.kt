package com.pricepulse.shared

import kotlinx.serialization.Serializable

/** Takip edilen bir URL (ürün / ilan). */
@Serializable
data class TrackedItem(
    val id: Long,
    val url: String,
    val title: String,
    val faviconUrl: String? = null,
    /** Elle işaretlenen fiyat alanının CSS seçicisi (otomatik tespitte null). */
    val selector: String? = null,
    val currency: String = "₺",
    val currentPrice: Double? = null,
    val previousPrice: Double? = null,
    val targetMin: Double? = null,
    val targetMax: Double? = null,
    /** Kontrol aralığı (dakika). */
    val intervalMinutes: Int = 60,
    val notifyOnDrop: Boolean = true,
    val active: Boolean = true,
    val lastCheckedAt: Long = 0,
    val lastError: String? = null,
    val checkCount: Int = 0,
    val inRangeNotified: Boolean = false,
    val createdAt: Long = 0
)

/** Fiyat geçmişi: yalnızca fiyatın değiştiği anlar (+ ilk kayıt) saklanır. */
@Serializable
data class PricePoint(val itemId: Long, val price: Double, val checkedAt: Long)

/** Bir sitede elle işaretlenen fiyat alanının CSS seçicisi. */
@Serializable
data class DomainRule(val host: String, val selector: String, val updatedAt: Long)

@Serializable
data class AppData(
    val nextId: Long = 1,
    val items: List<TrackedItem> = emptyList(),
    val history: List<PricePoint> = emptyList(),
    val rules: List<DomainRule> = emptyList(),
    val lang: String? = null,
    val oemConfirmed: Boolean = false
)
