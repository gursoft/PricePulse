package com.pricepulse.shared

import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.coroutines.launch
import platform.UIKit.UIViewController

/** Swift: IosEntryKt.MainViewController() */
fun MainViewController(): UIViewController = ComposeUIViewController { App() }

/** Uygulama açılışında bir kez çağrılır. */
fun startShared() {
    Store.load()
    I18n.init()
    requestNotificationPermission()
}

/** BGAppRefreshTask içinden çağrılır; iş bitince onDone. */
fun runBackgroundChecks(onDone: () -> Unit) {
    AppScope.launch {
        try {
            Store.load()
            I18n.init()
            PriceChecker.checkDue(force = false)
        } catch (e: Exception) {
        } finally {
            onDone()
        }
    }
}

/** Bildirime dokunulunca çağrılır. */
fun onNotificationTap(itemId: Long) {
    NavBus.openItem(itemId)
}
