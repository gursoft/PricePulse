package com.pricepulse.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pricepulse.shared.Actions
import com.pricepulse.shared.Fmt
import com.pricepulse.shared.ListState
import com.pricepulse.shared.PlatformListBanner
import com.pricepulse.shared.Store
import com.pricepulse.shared.TrackedItem
import com.pricepulse.shared.t
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(onAdd: () -> Unit, onOpen: (Long) -> Unit, onEdit: (Long) -> Unit) {
    val data by Store.data.collectAsState()
    val all = remember(data.items) { data.items.sortedByDescending { it.createdAt } }
    val total = all.size
    val size = ListState.PAGE_SIZE
    val pages = maxOf(1, (total + size - 1) / size)
    LaunchedEffect(pages) { if (ListState.page > pages - 1) ListState.page = pages - 1 }
    val page = ListState.page.coerceIn(0, pages - 1)
    val list = all.drop(page * size).take(size)

    var toDelete by remember { mutableStateOf<TrackedItem?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val checkingMsg = t("toast_checking_all")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppLogo(
                            tint = MaterialTheme.colorScheme.onPrimary,
                            cutout = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("PricePulse", fontWeight = FontWeight.ExtraBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                actions = {
                    LanguageFlags()
                    IconButton(onClick = {
                        Actions.checkAllNow()
                        scope.launch { snackbar.showSnackbar(checkingMsg) }
                    }) { Text("⟳", fontSize = 24.sp, color = MaterialTheme.colorScheme.onPrimary) }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { Text("+", fontSize = 28.sp) }
        },
        bottomBar = {
            if (total > 0) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { ListState.page = (page - 1).coerceAtLeast(0) }, enabled = page > 0) {
                            Text("‹ " + t("pager_prev"))
                        }
                        Text(t("pager_info", page + 1, pages, total), style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = { ListState.page = page + 1 }, enabled = page < pages - 1) {
                            Text(t("pager_next") + " ›")
                        }
                    }
                }
            }
        }
    ) { pad ->
        if (total == 0) {
            Column(
                Modifier.fillMaxSize().padding(pad).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PlatformListBanner()
                Spacer(Modifier.height(12.dp))
                Text(t("empty_title"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                    t("empty_hint"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { PlatformListBanner() }
                items(list, key = { it.id }) { item ->
                    ItemCard(
                        item = item,
                        onClick = { onOpen(item.id) },
                        onEdit = { onEdit(item.id) },
                        onDelete = { toDelete = item }
                    )
                }
            }
        }
    }

    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(t("dialog_delete_title")) },
            text = { Text(t("dialog_delete_msg_item", item.title)) },
            confirmButton = {
                TextButton(onClick = { Actions.delete(item.id); toDelete = null }) { Text(t("btn_delete")) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(t("btn_cancel")) } }
        )
    }
}

@Composable
private fun ItemCard(item: TrackedItem, onClick: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Favicon(item.faviconUrl, item.title, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold
                )
                Text(
                    Fmt.host(item.url), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        Fmt.price(item.currentPrice, item.currency),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val prev = item.previousPrice
                    val curr = item.currentPrice
                    if (prev != null && curr != null && prev != curr) {
                        Spacer(Modifier.width(8.dp))
                        val down = curr < prev
                        Text(
                            (if (down) "▼ " else "▲ ") + Fmt.price(abs(curr - prev), item.currency),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (down) PriceDown else PriceUp
                        )
                    }
                }
                val err = item.lastError
                val status = when {
                    !item.active -> t("status_paused")
                    err != null -> t("status_error", Fmt.error(err))
                    else -> Fmt.interval(item.intervalMinutes) + " • " + Fmt.shortDate(item.lastCheckedAt)
                }
                Text(
                    status, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (err != null && item.active) PriceUp else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column {
                IconButton(onClick = onEdit) { Text("✎", fontSize = 20.sp) }
                IconButton(onClick = onDelete) { Text("🗑", fontSize = 18.sp) }
            }
        }
    }
}
