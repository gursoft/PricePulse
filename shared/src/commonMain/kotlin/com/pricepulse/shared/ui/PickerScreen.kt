package com.pricepulse.shared.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pricepulse.shared.Fmt
import com.pricepulse.shared.FormController
import com.pricepulse.shared.PlatformWebView
import com.pricepulse.shared.WebController
import com.pricepulse.shared.net.PriceParser
import com.pricepulse.shared.t
import androidx.compose.foundation.layout.Arrangement

private class Picked(val selector: String, val loose: String, val text: String, val price: Double?, val currency: String?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerScreen(onBack: () -> Unit, onDone: () -> Unit) {
    val url = FormController.state.value.url
    val controller = remember { WebController() }
    var picked by remember { mutableStateOf<Picked?>(null) }
    var selecting by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t("picker_title")) },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", fontSize = 22.sp) } },
                actions = { LanguageFlags() },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                val p = picked
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val setMode = { on: Boolean ->
                            selecting = on
                            controller.evaluate?.invoke("window.__ppMode && window.__ppMode(" + on + ");")
                        }
                        if (!selecting) {
                            Button(onClick = { setMode(false) }) { Text(t("mode_browse")) }
                            OutlinedButton(onClick = { setMode(true) }) { Text(t("mode_select")) }
                        } else {
                            OutlinedButton(onClick = { setMode(false) }) { Text(t("mode_browse")) }
                            Button(onClick = { setMode(true) }) { Text(t("mode_select")) }
                        }
                        // Kaydırma yedeği: dokunmayla kaydırma çalışmasa da sayfa buradan hareket eder.
                        OutlinedButton(onClick = {
                            controller.evaluate?.invoke("window.scrollBy({top:-Math.round(window.innerHeight*0.7),behavior:'smooth'});")
                        }) { Text("▲") }
                        OutlinedButton(onClick = {
                            controller.evaluate?.invoke("window.scrollBy({top:Math.round(window.innerHeight*0.7),behavior:'smooth'});")
                        }) { Text("▼") }
                    }
                    if (p == null) {
                        Text(
                            t(if (selecting) "picker_hint_select" else "picker_hint"),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(t("picker_selected", p.text.take(60)), style = MaterialTheme.typography.bodySmall)
                        if (p.price != null) {
                            Text(
                                t("picker_detected", Fmt.price(p.price, p.currency ?: "₺")),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    picked = null
                                    controller.evaluate?.invoke("window.__ppClear && window.__ppClear();")
                                }) { Text(t("btn_reselect")) }
                                Button(onClick = {
                                    FormController.onPicked(p.selector, p.loose, p.price, p.currency, controller.title?.invoke())
                                    onDone()
                                }) { Text(t("btn_confirm")) }
                            }
                        } else {
                            Text(t("picker_no_price"), color = PriceUp, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            PlatformWebView(
                url = url,
                controller = controller,
                onPick = { sel, loose, text ->
                    picked = Picked(sel, loose, text, PriceParser.parse(text), PriceParser.detectCurrency(text))
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
