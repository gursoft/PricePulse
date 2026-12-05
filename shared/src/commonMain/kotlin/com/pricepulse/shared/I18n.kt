package com.pricepulse.shared

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

/** Çok dilli metinler. Dil Compose durumudur: değişince arayüz kendiliğinden yenilenir. */
object I18n {
    var lang: String by mutableStateOf("en")
        private set

    /** Kayıtlı dil yoksa telefon dili Türkçe ise "tr", değilse "en". */
    fun init() {
        lang = Store.data.value.lang ?: systemLanguage()
    }

    fun setLanguage(code: String) {
        lang = code
        AppScope.launch { Store.setLang(code) }
    }

    fun t(key: String, vararg args: Any?): String {
        val map = if (lang == "tr") StringsTr else StringsEn
        val raw = map[key] ?: StringsEn[key] ?: key
        if (args.isEmpty()) return raw
        return PLACEHOLDER.replace(raw) { m ->
            val idx = m.groupValues[1].toInt() - 1
            args.getOrNull(idx)?.toString() ?: ""
        }
    }

    private val PLACEHOLDER = Regex("%(\\d+)\\$[sd]")
}

fun t(key: String, vararg args: Any?): String = I18n.t(key, *args)
