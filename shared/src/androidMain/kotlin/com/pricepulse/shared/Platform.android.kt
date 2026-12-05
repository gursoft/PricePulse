package com.pricepulse.shared

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

object AppContext {
    lateinit var app: Context
    fun isInit() = ::app.isInitialized

    /** Bildirime dokunulunca açılacak aktivite sınıfı (androidApp tarafından verilir). */
    var launchActivity: Class<*>? = null
    const val EXTRA_ITEM_ID = "itemId"
    const val CHANNEL = "price_alerts"
}

/** Application.onCreate içinden çağrılır. */
fun initAndroid(app: Context, launchActivity: Class<*>) {
    AppContext.app = app.applicationContext
    AppContext.launchActivity = launchActivity
    Store.load()
    I18n.init()
    createChannel()
    scheduleBackgroundChecks()
}

private fun createChannel() {
    if (Build.VERSION.SDK_INT < 26) return
    val ch = NotificationChannel(AppContext.CHANNEL, t("notif_channel"), NotificationManager.IMPORTANCE_HIGH)
    ch.description = t("notif_channel_desc")
    AppContext.app.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
}

// ---- Dosya / sistem -----------------------------------------------------------------------------
actual fun dataDir(): String = AppContext.app.filesDir.absolutePath
actual fun readTextFile(path: String): String? = try {
    File(path).takeIf { it.exists() }?.readText()
} catch (e: Exception) {
    null
}

actual fun writeTextFile(path: String, text: String) {
    val f = File(path)
    val tmp = File(path + ".tmp")
    tmp.writeText(text)
    if (!tmp.renameTo(f)) f.writeText(text)
}

actual fun systemLanguage(): String = if (Locale.getDefault().language == "tr") "tr" else "en"

private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/124.0.0.0 Mobile Safari/537.36"

actual fun httpUserAgent(): String = MOBILE_UA

actual fun openUrl(url: String) {
    try {
        AppContext.app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
    }
}

// ---- Bildirim / arka plan -----------------------------------------------------------------------
@SuppressLint("MissingPermission")
actual fun postNotification(itemId: Long, title: String, text: String) {
    val ctx = AppContext.app
    val cls = AppContext.launchActivity ?: return
    val intent = Intent(ctx, cls).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(AppContext.EXTRA_ITEM_ID, itemId)
    }
    val pi = PendingIntent.getActivity(
        ctx, itemId.toInt(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val n = NotificationCompat.Builder(ctx, AppContext.CHANNEL)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(title)
        .setContentText(text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(pi)
        .setAutoCancel(true)
        .build()
    try {
        NotificationManagerCompat.from(ctx).notify(itemId.toInt(), n)
    } catch (e: SecurityException) {
    }
}

/** Android'de izin MainActivity'den istenir. */
actual fun requestNotificationPermission() {}

class PriceCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        if (!AppContext.isInit()) {
            AppContext.app = applicationContext
            Store.load()
            I18n.init()
        }
        try {
            PriceChecker.checkDue(force = false)
        } catch (e: Exception) {
        }
        return Result.success()
    }
}

actual fun scheduleBackgroundChecks() {
    val request = PeriodicWorkRequestBuilder<PriceCheckWorker>(15, TimeUnit.MINUTES)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .build()
    WorkManager.getInstance(AppContext.app).enqueueUniquePeriodicWork(
        "pricepulse_periodic_check", ExistingPeriodicWorkPolicy.KEEP, request
    )
}

// ---- Ekransız WebView ile sayfa çözme -----------------------------------------------------------
@SuppressLint("SetJavaScriptEnabled")
actual suspend fun renderPage(url: String, waitFor: List<String>): String? =
    withContext(Dispatchers.Main) {
        withTimeoutOrNull(45_000L) {
            suspendCancellableCoroutine<String?> { cont ->
                val main = Handler(Looper.getMainLooper())
                val wv = WebView(AppContext.app)
                var done = false
                var started = false

                fun finish(html: String?) {
                    if (done) return
                    done = true
                    try {
                        wv.stopLoading()
                        wv.destroy()
                    } catch (e: Exception) {
                    }
                    if (cont.isActive) cont.resume(html)
                }

                val selectors = JsonArray(waitFor.map { JsonPrimitive(it) }).toString()
                val readyJs = PickerScript.readyJs(selectors)

                fun grab() {
                    wv.evaluateJavascript(PickerScript.OUTER_HTML_JS) { r -> finish(decodeJs(r)) }
                }

                fun poll(attempt: Int) {
                    if (done) return
                    if (waitFor.isEmpty()) {
                        if (attempt >= 6) grab() else main.postDelayed({ poll(attempt + 1) }, 700)
                        return
                    }
                    wv.evaluateJavascript(readyJs) { r ->
                        if (r == "\"1\"" || r == "1" || attempt >= 20) grab()
                        else main.postDelayed({ poll(attempt + 1) }, 700)
                    }
                }

                wv.settings.javaScriptEnabled = true
                wv.settings.domStorageEnabled = true
                wv.settings.userAgentString = MOBILE_UA
                wv.onResume()
                wv.resumeTimers()
                wv.layout(0, 0, 1080, 1920)
                wv.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, u: String?) {
                        if (started) return
                        started = true
                        poll(0)
                    }

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) finish(null)
                    }
                }
                cont.invokeOnCancellation {
                    main.post {
                        if (!done) {
                            done = true
                            try {
                                wv.destroy()
                            } catch (e: Exception) {
                            }
                        }
                    }
                }
                wv.loadUrl(url)
            }
        }
    }

private fun decodeJs(r: String?): String? {
    if (r == null || r == "null") return null
    return try {
        (Json.parseToJsonElement(r) as? JsonPrimitive)?.takeIf { it.isString }?.content
    } catch (e: Exception) {
        null
    }
}

// ---- Elle işaretleme WebView'ı ------------------------------------------------------------------
private class PickerBridge(val onPick: (String, String, String) -> Unit) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onPick(selector: String, loose: String, text: String) {
        main.post { onPick.invoke(selector, loose, text) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun PlatformWebView(
    url: String,
    controller: WebController,
    onPick: (String, String, String) -> Unit,
    modifier: Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).also { wv ->
                wv.settings.javaScriptEnabled = true
                wv.settings.domStorageEnabled = true
                wv.settings.userAgentString = MOBILE_UA
                wv.addJavascriptInterface(PickerBridge(onPick), "Android")
                wv.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, u: String?) {
                        view.evaluateJavascript(PickerScript.JS, null)
                    }
                }
                controller.evaluate = { js -> wv.evaluateJavascript(js, null) }
                controller.title = { wv.title }
                wv.loadUrl(url)
            }
        },
        onRelease = { it.destroy() }
    )
}

// ---- Pil / üretici izinleri ---------------------------------------------------------------------
private var batteryDismissed by mutableStateOf(false)

private fun isIgnoringBattery(ctx: Context): Boolean =
    (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)

@Composable
actual fun PlatformListBanner() {
    val ctx = LocalContext.current
    if (batteryDismissed || isIgnoringBattery(ctx)) return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("bat_title"), fontWeight = FontWeight.SemiBold)
            Text(t("bat_msg"), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    try {
                        ctx.startActivity(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                        )
                    } catch (e: ActivityNotFoundException) {
                        ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }) { Text(t("bat_allow")) }
                TextButton(onClick = { batteryDismissed = true }) { Text(t("bat_later")) }
            }
        }
    }
}

private object Oem {
    var dismissedThisLaunch by mutableStateOf(false)
    private val keys = listOf(
        "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "oneplus",
        "vivo", "iqoo", "samsung", "asus", "meizu", "letv", "tecno", "infinix", "itel"
    )
    val manufacturer: String get() = Build.MANUFACTURER.lowercase(Locale.ROOT)
    fun displayName(): String = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    fun known() = keys.any { manufacturer.contains(it) }

    private fun c(pkg: String, cls: String) = Intent().setComponent(ComponentName(pkg, cls))

    private fun candidates(): List<Intent> {
        val m = manufacturer
        return when {
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> listOf(
                c("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
            )
            m.contains("huawei") || m.contains("honor") -> listOf(
                c("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                c("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity")
            )
            m.contains("oppo") || m.contains("realme") -> listOf(
                c("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                c("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                c("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")
            )
            m.contains("oneplus") -> listOf(
                c("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
                c("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")
            )
            m.contains("vivo") || m.contains("iqoo") -> listOf(
                c("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                c("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity")
            )
            m.contains("samsung") -> listOf(
                c("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity")
            )
            m.contains("asus") -> listOf(
                c("com.asus.mobilemanager", "com.asus.mobilemanager.powersaver.PowerSaverSettings")
            )
            else -> emptyList()
        }
    }

    fun openSettings(ctx: Context) {
        for (intent in candidates()) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(intent)
                return
            } catch (e: Exception) {
            }
        }
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
        }
    }
}

@Composable
actual fun PlatformPromptsHost() {
    val ctx = LocalContext.current
    val data by Store.data.collectAsState()
    if (!Oem.known() || data.oemConfirmed || Oem.dismissedThisLaunch) return
    AlertDialog(
        onDismissRequest = { Oem.dismissedThisLaunch = true },
        title = { Text(t("oem_title")) },
        text = {
            Column {
                Text(t("oem_msg", Oem.displayName()))
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    Oem.dismissedThisLaunch = true
                    AppScope.launch { Store.setOemConfirmed() }
                }) { Text(t("oem_done")) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Oem.dismissedThisLaunch = true
                Oem.openSettings(ctx)
            }) { Text(t("oem_open")) }
        },
        dismissButton = { TextButton(onClick = { Oem.dismissedThisLaunch = true }) { Text(t("bat_later")) } }
    )
}

@Composable
actual fun BackHandlerCompat(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}
