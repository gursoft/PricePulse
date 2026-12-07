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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pricepulse.shared.Fmt
import com.pricepulse.shared.FormController
import com.pricepulse.shared.FormState
import com.pricepulse.shared.IntervalUnit
import com.pricepulse.shared.t

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormScreen(onBack: () -> Unit, onMark: () -> Unit, onSaved: () -> Unit) {
    val s by FormController.state.collectAsState()
    val editing = s.editingId != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(t(if (editing) "form_title_edit" else "form_title_add")) },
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
        Column(
            Modifier.padding(pad).imePadding().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = s.url,
                onValueChange = { v -> FormController.edit { it.copy(url = v) } },
                label = { Text(t("form_url")) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { FormController.detect() }, enabled = !s.busy, modifier = Modifier.weight(1f)) {
                    if (s.busy) CircularProgressIndicator(Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                    else Text(t("btn_find_price"))
                }
                OutlinedButton(
                    onClick = { if (FormController.state.value.url.isNotBlank()) onMark() },
                    enabled = !s.busy, modifier = Modifier.weight(1f)
                ) { Text(t("btn_mark_manually")) }
            }

            s.message?.let { Text(t(it), color = MaterialTheme.colorScheme.secondary) }
            s.error?.let { Text(t(it), color = PriceUp) }

            if (s.price != null) {
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Favicon(s.faviconUrl, s.title, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                t(if (s.selector != null) "marked_manually" else "detected_price"),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                Fmt.price(s.price, s.currency),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = s.title,
                onValueChange = { v -> FormController.edit { it.copy(title = v) } },
                label = { Text(t("form_name")) },
                modifier = Modifier.fillMaxWidth()
            )

            Text(t("form_interval_header"), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IntervalUnit.entries.forEach { u ->
                    FilterChip(
                        selected = s.unit == u,
                        onClick = { FormController.edit { it.copy(unit = u) } },
                        label = { Text(t(u.labelKey)) }
                    )
                }
            }
            OutlinedTextField(
                value = s.intervalValue,
                onValueChange = { v -> FormController.edit { it.copy(intervalValue = v.filter(Char::isDigit).take(4)) } },
                label = {
                    Text(
                        t(
                            when (s.unit) {
                                IntervalUnit.MINUTE -> "interval_label_minute"
                                IntervalUnit.HOUR -> "interval_label_hour"
                                IntervalUnit.PER_DAY -> "interval_label_perday"
                            }
                        )
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                t("interval_effective", Fmt.interval(s.intervalMinutes), FormState.MIN_INTERVAL_MINUTES),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(t("form_target_header"), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = s.targetMin,
                    onValueChange = { v -> FormController.edit { it.copy(targetMin = v) } },
                    label = { Text(t("form_min", s.currency)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = s.targetMax,
                    onValueChange = { v -> FormController.edit { it.copy(targetMax = v) } },
                    label = { Text(t("form_max", s.currency)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                t("form_target_hint"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t("form_notify_drop"))
                    Text(
                        t("form_notify_drop_hint"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = s.notifyOnDrop, onCheckedChange = { v -> FormController.edit { it.copy(notifyOnDrop = v) } })
            }

            Button(
                onClick = { FormController.save(onSaved) },
                enabled = !s.busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(t(if (editing) "btn_save" else "btn_start")) }
            Spacer(Modifier.height(24.dp))
        }
    }
}
