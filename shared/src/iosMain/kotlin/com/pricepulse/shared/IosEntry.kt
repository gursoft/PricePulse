package com.pricepulse.shared

import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.coroutines.launch
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.setUnhandledExceptionHook
import platform.UIKit.UIViewController

/** Swift: IosEntryKt.MainViewController() */
fun MainViewController(): UIViewController = ComposeUIViewController { App() }

/** Uygulama açılışında bir kez çağrılır. */
@OptIn(ExperimentalNativeApi::class)
fun startShared() {
    setUnhandledExceptionHook { CrashLog.record(it) }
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
