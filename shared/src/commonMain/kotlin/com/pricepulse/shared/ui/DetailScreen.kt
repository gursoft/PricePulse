package com.pricepulse.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pricepulse.shared.Actions
import com.pricepulse.shared.Fmt
import com.pricepulse.shared.Store
import com.pricepulse.shared.computeStats
import com.pricepulse.shared.nowMillis
import com.pricepulse.shared.openUrl
import com.pricepulse.shared.t
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(id: Long, onBack: () -> Unit, onEdit: () -> Unit) {
    val data by Store.data.collectAsState()
    val item = data.items.firstOrNull { it.id == id }
    val checking by Actions.checking.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(item == null) { if (item == null) onBack() }
    if (item == null) return

    val history = remember(data.history, id) { data.history.filter { it.itemId == id }.sortedBy { it.checkedAt } }
    val stats = remember(history) { computeStats(history) }
    val cur = item.currency

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t("detail_title")) },
                navigationIcon = { IconButton(onClick = onBack) { Text("←", fontSize = 22.sp) } },
                actions = {
                    LanguageFlags()
                    IconButton(onClick = onEdit) { Text("✎", fontSize = 20.sp, color = Color.White) }
                    IconButton(onClick = { confirmDelete = true }) { Text("🗑", fontSize = 18.sp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Favicon(item.faviconUrl, item.title, 52.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        Fmt.host(item.url), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                Fmt.price(item.currentPrice, cur),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            item.lastError?.let { Text(t("last_error", Fmt.error(it)), color = PriceUp, style = MaterialTheme.typography.bodySmall) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { Actions.checkNow(id) }, enabled = !checking, modifier = Modifier.weight(1f)) {
                    if (checking) CircularProgressIndicator(Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                    else Text(t("btn_check_now"))
                }
                OutlinedButton(onClick = { openUrl(item.url) }, modifier = Modifier.weight(1f)) { Text(t("btn_open_site")) }
            }

            if (stats != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(t("stat_min"), Fmt.price(stats.min.price, cur), Fmt.shortDate(stats.min.checkedAt), PriceDown, Modifier.weight(1f))
                    StatCard(t("stat_max"), Fmt.price(stats.max.price, cur), Fmt.shortDate(stats.max.checkedAt), PriceUp, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(t("stat_avg"), Fmt.price(stats.avg, cur), t("stat_avg_sub"), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    StatCard(t("stat_first"), Fmt.price(stats.first.price, cur), Fmt.shortDate(stats.first.checkedAt), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                }
                val down = stats.changeAbs < 0
                val pct = stats.changePct
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard(
                        t("stat_vs_first"),
                        (if (stats.changeAbs == 0.0) "" else if (down) "▼ " else "▲ ") +
                            Fmt.price(abs(stats.changeAbs), cur),
                        if (pct != null) "%" + Fmt.input(abs(pct).let { kotlin.math.round(it * 10) / 10.0 }) else "",
                        if (stats.changeAbs == 0.0) MaterialTheme.colorScheme.onSurface else if (down) PriceDown else PriceUp,
                        Modifier.weight(1f)
                    )
                    StatCard(
                        t("stat_changes"), t("stat_changes_value", stats.changes),
                        t("stat_checks", item.checkCount), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f)
                    )
                }

                Text(t("chart_title"), style = MaterialTheme.typography.titleSmall)
                Card(Modifier.fillMaxWidth()) {
                    PriceChart(history, cur, maxOf(nowMillis(), item.lastCheckedAt), Modifier.fillMaxWidth().height(200.dp))
                }
            }

            Text(t("history_title"), style = MaterialTheme.typography.titleSmall)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    history.asReversed().forEachIndexed { i, p ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(Fmt.date(p.checkedAt), style = MaterialTheme.typography.bodySmall)
                            Text(Fmt.price(p.price, cur), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoRow(t("info_interval"), Fmt.interval(item.intervalMinutes))
                    InfoRow(t("info_target"), Fmt.target(item.targetMin, item.targetMax, cur))
                    InfoRow(t("info_notify_drop"), t(if (item.notifyOnDrop) "yes" else "no"))
                    InfoRow(t("info_price_field"), t(if (item.selector != null) "field_manual" else "field_auto"))
                    InfoRow(t("info_last_check"), Fmt.date(item.lastCheckedAt))
                    InfoRow(t("info_added"), Fmt.date(item.createdAt))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(t("info_active"), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = item.active, onCheckedChange = { Actions.setActive(id, it) })
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(t("dialog_delete_title")) },
            text = { Text(t("dialog_delete_msg")) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; Actions.delete(id) }) { Text(t("btn_delete")) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(t("btn_cancel")) } }
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, sub: String, color: Color, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
