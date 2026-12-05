package com.pricepulse.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// ---- Dosya / sistem ----------------------------------------------------------------------------
expect fun dataDir(): String
expect fun readTextFile(path: String): String?
expect fun writeTextFile(path: String, text: String)

/** "tr" veya "en" (telefon dili Türkçe ise "tr", değilse "en"). */
expect fun systemLanguage(): String
expect fun httpUserAgent(): String
expect fun openUrl(url: String)

// ---- Bildirim / arka plan ----------------------------------------------------------------------
expect fun postNotification(itemId: Long, title: String, text: String)
expect fun requestNotificationPermission()
expect fun scheduleBackgroundChecks()

// ---- Gizli tarayıcı: JS ile çizilen / bot korumalı sayfaları yükleyip render edilmiş HTML'i verir ----
expect suspend fun renderPage(url: String, waitFor: List<String>): String?

// ---- Elle işaretleme WebView'ı -----------------------------------------------------------------
class WebController {
    var evaluate: ((String) -> Unit)? = null
    var title: (() -> String?)? = null
}

/** onPick(tamSeçici, gevşekSeçici, metin) */
@Composable
expect fun PlatformWebView(
    url: String,
    controller: WebController,
    onPick: (String, String, String) -> Unit,
    modifier: Modifier
)

// ---- Platforma özel arayüz parçaları (iOS'ta boş) ----------------------------------------------
@Composable
expect fun PlatformListBanner()

@Composable
expect fun PlatformPromptsHost()

@Composable
expect fun BackHandlerCompat(enabled: Boolean, onBack: () -> Unit)
