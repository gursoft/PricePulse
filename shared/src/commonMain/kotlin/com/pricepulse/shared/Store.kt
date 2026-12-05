package com.pricepulse.shared

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Uygulama genelinde kullanılan arka plan kapsamı. */
val AppScope = CoroutineScope(
    SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, e -> CrashLog.record(e) }
)

/** Beklenmeyen hataları dosyaya yazar; iOS'ta bir sonraki açılışta gösterilir. */
object CrashLog {
    fun path() = dataDir().trimEnd('/') + "/last_crash.txt"

    fun record(e: Throwable) {
        try {
            writeTextFile(path(), e.stackTraceToString().take(6000))
        } catch (_: Throwable) {
        }
    }
}

fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

/** Tüm veri tek bir JSON dosyasında tutulur (Android ve iOS'ta aynı). */
object Store {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()
    private val _data = MutableStateFlow(AppData())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private fun path() = dataDir().trimEnd('/') + "/pricepulse.json"

    fun load() {
        val text = readTextFile(path()) ?: return
        try {
            _data.value = json.decodeFromString<AppData>(text)
        } catch (e: Exception) {
            // bozuk dosyada boş veriyle devam et
        }
    }

    private suspend fun update(block: (AppData) -> AppData): AppData = mutex.withLock {
        val next = block(_data.value)
        _data.value = next
        try {
            writeTextFile(path(), json.encodeToString(next))
        } catch (e: Exception) {
        }
        next
    }

    // ---- Sorgular ----
    fun item(id: Long): TrackedItem? = _data.value.items.firstOrNull { it.id == id }
    fun history(id: Long): List<PricePoint> =
        _data.value.history.filter { it.itemId == id }.sortedBy { it.checkedAt }
    fun rulesFor(host: String): List<String> =
        _data.value.rules.filter { it.host == host }.sortedByDescending { it.updatedAt }.map { it.selector }

    // ---- Değişiklikler ----
    suspend fun insertItem(item: TrackedItem, firstPrice: Double?): Long {
        var newId = 0L
        update { d ->
            newId = d.nextId
            val created = item.copy(id = newId, createdAt = nowMillis())
            val hist = if (firstPrice != null) d.history + PricePoint(newId, firstPrice, created.createdAt) else d.history
            d.copy(nextId = d.nextId + 1, items = d.items + created, history = hist)
        }
        return newId
    }

    suspend fun updateItem(item: TrackedItem) {
        update { d -> d.copy(items = d.items.map { if (it.id == item.id) item else it }) }
    }

    suspend fun deleteItem(id: Long) {
        update { d -> d.copy(items = d.items.filter { it.id != id }, history = d.history.filter { it.itemId != id }) }
    }

    suspend fun addPoint(itemId: Long, price: Double, ts: Long) {
        update { d -> d.copy(history = d.history + PricePoint(itemId, price, ts)) }
    }

    suspend fun upsertRule(host: String, selector: String, ts: Long) {
        update { d ->
            d.copy(rules = d.rules.filterNot { it.host == host && it.selector == selector } + DomainRule(host, selector, ts))
        }
    }

    suspend fun setLang(code: String) {
        update { it.copy(lang = code) }
    }

    suspend fun setOemConfirmed() {
        update { it.copy(oemConfirmed = true) }
    }
}
