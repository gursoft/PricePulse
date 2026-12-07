@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.pricepulse.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.cValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSLocale
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.preferredLanguages
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile
import platform.UIKit.UIApplication
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.darwin.NSObject
import kotlin.coroutines.resume

// ---- Dosya / sistem -----------------------------------------------------------------------------
actual fun dataDir(): String {
    val dirs = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
    val dir = (dirs.firstOrNull() as? String) ?: "/tmp"
    NSFileManager.defaultManager.createDirectoryAtPath(dir, withIntermediateDirectories = true, attributes = null, error = null)
    return dir
}

actual fun readTextFile(path: String): String? =
    NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)

actual fun writeTextFile(path: String, text: String) {
    NSString.create(string = text).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
}

actual fun systemLanguage(): String {
    val first = NSLocale.preferredLanguages.firstOrNull() as? String ?: return "en"
    return if (first.startsWith("tr")) "tr" else "en"
}

private const val IOS_UA =
    "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 " +
        "(KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"

actual fun httpUserAgent(): String = IOS_UA

actual fun openUrl(url: String) {
    val u = NSURL.URLWithString(url) ?: return
    UIApplication.sharedApplication.openURL(u, options = emptyMap<Any?, Any?>(), completionHandler = null)
}

// ---- Bildirim / arka plan -----------------------------------------------------------------------
actual fun postNotification(itemId: Long, title: String, text: String) {
    val content = UNMutableNotificationContent()
    content.setTitle(title)
    content.setBody(text)
    content.setSound(UNNotificationSound.defaultSound)
    content.setUserInfo(mapOf<Any?, Any?>("itemId" to itemId.toString()))
    val req = UNNotificationRequest.requestWithIdentifier("item-$itemId-${nowMillis()}", content, null)
    UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(req, null)
}

actual fun requestNotificationPermission() {
    UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
        UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
    ) { _, _ -> }
}

/** iOS'ta BGTaskScheduler Swift tarafında (AppDelegate) kaydedilir ve runBackgroundChecks'i çağırır. */
actual fun scheduleBackgroundChecks() {}

// ---- Ekransız WKWebView ile sayfa çözme ---------------------------------------------------------
private class NavDelegate(val onFinish: () -> Unit, val onFail: () -> Unit) : NSObject(), WKNavigationDelegateProtocol {
    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) = onFinish()

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFailNavigation: WKNavigation?, withError: NSError) = onFail()

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFailProvisionalNavigation: WKNavigation?, withError: NSError) = onFail()
}

private suspend fun WKWebView.eval(js: String): String? = suspendCancellableCoroutine { cont ->
    evaluateJavaScript(js) { result, _ ->
        if (cont.isActive) cont.resume(result as? String)
    }
}

actual suspend fun renderPage(url: String, waitFor: List<String>): String? = withContext(Dispatchers.Main) {
    val nsUrl = NSURL.URLWithString(url) ?: return@withContext null
    withTimeoutOrNull(45_000L) {
        suspendCancellableCoroutine<String?> { cont ->
            val cfg = WKWebViewConfiguration()
            val wv = WKWebView(frame = cgRect(), configuration = cfg)
            wv.customUserAgent = IOS_UA
            var done = false
            var started = false

            fun finish(html: String?) {
                if (done) return
                done = true
                wv.stopLoading()
                wv.navigationDelegate = null
                wv.removeFromSuperview()
                if (cont.isActive) cont.resume(html)
            }

            val selectors = JsonArray(waitFor.map { JsonPrimitive(it) }).toString()
            val readyJs = PickerScript.readyJs(selectors)

            val delegate = NavDelegate(
                onFinish = {
                    if (!started) {
                        started = true
                        AppScope.launch(Dispatchers.Main) {
                            var attempt = 0
                            while (!done) {
                                if (waitFor.isEmpty()) {
                                    if (attempt >= 6) break
                                } else {
                                    if (wv.eval(readyJs) == "1" || attempt >= 20) break
                                }
                                attempt++
                                delay(700)
                            }
                            finish(wv.eval(PickerScript.OUTER_HTML_JS))
                        }
                    }
                },
                onFail = { finish(null) }
            )
            wv.navigationDelegate = delegate
            // Sayfa yüklenirken delegate'in serbest kalmaması için kapanışa bağla
            cont.invokeOnCancellation { AppScope.launch(Dispatchers.Main) { if (!done) { done = true; wv.stopLoading() } } }
            // delegate referansını canlı tut
            holdDelegate(delegate)
            UIApplication.sharedApplication.keyWindow?.let {
                wv.setAlpha(0.01)
                it.insertSubview(wv, atIndex = 0)
            }
            wv.loadRequest(NSURLRequest.requestWithURL(nsUrl))
        }
    }.also { releaseDelegates() }
}

private fun cgRect() = CGRectMake(0.0, 0.0, 390.0, 844.0)

private val heldDelegates = mutableListOf<Any>()
private fun holdDelegate(d: Any) { heldDelegates.add(d) }
private fun releaseDelegates() { heldDelegates.clear() }

// ---- Elle işaretleme WKWebView'ı ----------------------------------------------------------------
private class PickHandler(val onPick: (String, String, String) -> Unit) : NSObject(), WKScriptMessageHandlerProtocol {
    override fun userContentController(userContentController: WKUserContentController, didReceiveScriptMessage: WKScriptMessage) {
        val arr = didReceiveScriptMessage.body as? List<*> ?: return
        if (arr.size >= 3) onPick(arr[0].toString(), arr[1].toString(), arr[2].toString())
    }
}

@Composable
actual fun PlatformWebView(
    url: String,
    controller: WebController,
    onPick: (String, String, String) -> Unit,
    modifier: Modifier
) {
    UIKitView(
        factory = {
            val cfg = WKWebViewConfiguration()
            val ucc = cfg.userContentController
            ucc.addScriptMessageHandler(PickHandler(onPick), name = "pp")
            ucc.addUserScript(
                WKUserScript(
                    source = PickerScript.JS,
                    injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentEnd,
                    forMainFrameOnly = true
                )
            )
            val wv = WKWebView(frame = cgRect(), configuration = cfg)
            wv.customUserAgent = IOS_UA
            wv.scrollView.setScrollEnabled(true)
            wv.scrollView.setBounces(true)
            wv.scrollView.setAlwaysBounceVertical(true)
            wv.setAllowsBackForwardNavigationGestures(false)
            controller.evaluate = { js -> wv.evaluateJavaScript(js, null) }
            controller.title = { wv.title }
            NSURL.URLWithString(url)?.let { wv.loadRequest(NSURLRequest.requestWithURL(it)) }
            wv
        },
        modifier = modifier
    )
}

// ---- Platforma özel arayüz parçaları (iOS'ta boş) -----------------------------------------------
@Composable
actual fun PlatformListBanner() {}

@Composable
actual fun PlatformPromptsHost() {}

@Composable
actual fun BackHandlerCompat(enabled: Boolean, onBack: () -> Unit) {}
