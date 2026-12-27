package com.arsh.pods.presentation.screens

import com.arsh.pods.presentation.components.OneUiDialog
import com.arsh.pods.presentation.components.DialogField
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.arsh.pods.bluetooth.BluetoothConnectionManager
import com.arsh.pods.data.AirPodsModels
import com.arsh.pods.data.BatteryComponent
import com.arsh.pods.data.BatteryStatus
import com.arsh.pods.presentation.components.StyledList
import com.arsh.pods.presentation.components.StyledListItem
import com.arsh.pods.presentation.components.StyledSwitch
import com.arsh.pods.presentation.components.StyledToggle
import com.arsh.pods.services.associationId
import com.arsh.pods.services.audioAddress
import com.arsh.pods.utils.*
import java.text.DateFormat
import java.util.Date

private enum class Tool { Alerts, History, Diagnostics }

@Composable
internal fun DeviceTools() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    var tool by remember { mutableStateOf<Tool?>(null) }
    var panel by remember { mutableStateOf(prefs.getString("qs_click_behavior", "cycle") == "dialog") }
    CompanionSetup()
    StyledList(title = "Controls and battery") {
        StyledToggle(label = "Open Quick Settings panel",
            description = if (panel) "Tap the Pods tile to open controls." else "Tap the Pods tile to cycle listening modes.",
            checked = panel, onCheckedChange = {
                panel = it
                prefs.edit { putString("qs_click_behavior", if (it) "dialog" else "cycle") }
            })
        StyledListItem(name = "Battery alerts", onClick = { tool = Tool.Alerts })
        StyledListItem(name = "Battery history", onClick = { tool = Tool.History })
        StyledListItem(name = "Connection diagnostics", onClick = { tool = Tool.Diagnostics })
    }
    Spacer(Modifier.height(16.dp))
    val close = { tool = null }
    when (tool) {
        Tool.Alerts -> AlertEditor(prefs, close)
        Tool.History -> HistoryDialog(prefs, close)
        Tool.Diagnostics -> DiagnosticsDialog(prefs, close)
        null -> Unit
    }
}

@Composable
private fun AlertEditor(prefs: SharedPreferences, close: () -> Unit) {
    val context = LocalContext.current
    var buds by remember { mutableStateOf(prefs.getString("bud_alerts", DEFAULT_ALERTS).orEmpty()) }
    var case by remember { mutableStateOf(prefs.getString("case_alerts", DEFAULT_ALERTS).orEmpty()) }
    val budLevels = parseAlerts(buds)
    val caseLevels = parseAlerts(case)
    OneUiDialog("Battery alerts", close, action = "Save", secondary = "Cancel",
        enabled = budLevels != null && caseLevels != null, confirm = {
            val sent = context.getSharedPreferences(LowBatteryNotification.PREFERENCES, Context.MODE_PRIVATE)
            val components = listOf(BatteryComponent.LEFT, BatteryComponent.RIGHT, BatteryComponent.HEADSET, BatteryComponent.CASE)
            val changed = components.filter {
                prefs.alerts(it) != if (it == BatteryComponent.CASE) caseLevels else budLevels
            }
            prefs.edit {
                putString("bud_alerts", budLevels.orEmpty().reversed().joinToString())
                putString("case_alerts", caseLevels.orEmpty().reversed().joinToString())
            }
            sent.edit { changed.forEach { remove("component_$it") } }
            if (changed.isNotEmpty()) LowBatteryNotification.remove(context)
            close()
        }) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Enter up to eight percentages from 1 to 95, separated by commas. Leave a field empty to turn off its alerts.")
            DialogField(buds, { buds = it.take(48) }, "Earbuds or headphones", error = budLevels == null)
            DialogField(case, { case = it.take(48) }, "Charging case", error = caseLevels == null)
            TextButton(onClick = { buds = DEFAULT_ALERTS; case = DEFAULT_ALERTS }) { Text("Restore defaults") }
        }
    }
}

private fun stamp(time: Long) = if (time == 0L) "No reading yet" else
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(time))

@Composable
private fun HistoryDialog(prefs: SharedPreferences, close: () -> Unit) {
    var enabled by remember { mutableStateOf(prefs.getBoolean("keep_history", true)) }
    var rows by remember { mutableStateOf(prefs.history()) }
    var confirm by remember { mutableStateOf(false) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == HISTORY_KEY) rows = prefs.history()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    OneUiDialog("Battery history", close,
        secondary = when {
            rows.isEmpty() -> null
            confirm -> "Confirm clear"
            else -> "Clear history"
        },
        dismiss = {
            if (confirm) { prefs.edit { remove(HISTORY_KEY) }; confirm = false } else confirm = true
        }) {
        LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Keep the last 240 changes on this device", Modifier.weight(1f))
                    StyledSwitch(enabled, { enabled = it; prefs.edit { putBoolean("keep_history", it) } })
                }
            }
            if (rows.isEmpty()) item { Text("Changes appear here when Pods receives new battery levels.") }
            items(rows) { row ->
                val part = when (row.component) {
                    BatteryComponent.LEFT -> "Left"
                    BatteryComponent.RIGHT -> "Right"
                    BatteryComponent.CASE -> "Case"
                    else -> "Headphones"
                }
                val charging = when (row.status) {
                    BatteryStatus.CHARGING -> " · charging"
                    BatteryStatus.OPTIMIZED_CHARGING -> " · optimized charging"
                    else -> ""
                }
                Column {
                    Text("$part  ${row.level}%$charging", style = MaterialTheme.typography.titleMedium)
                    Text(stamp(row.time), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsDialog(prefs: SharedPreferences, close: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    OneUiDialog("Connection diagnostics", close, secondary = "Refresh", dismiss = { refresh++ }) {
        key(refresh) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val linked = context.audioAddress()?.let(context::associationId) != null
                val connected = BluetoothConnectionManager.aacpSocket?.isConnected == true
                Text(AirPodsModels.remembered(context)?.name ?: "No saved model")
                Text(if (connected) "Pods controls connected" else "Pods controls disconnected")
                if (Build.VERSION.SDK_INT >= 37) Text(if (linked) "Android audio controls linked" else "Android audio controls unlinked")
                Text("Last control connection\n" + stamp(prefs.getLong("last_control_connection", 0)))
                val attempt = prefs.getLong("case_attempt", 0)
                if (attempt != 0L) {
                    Text("Case sound request\n" + stamp(attempt))
                    Text(if (prefs.getBoolean("case_written", false)) "Sent. The case did not confirm the setting." else "Send failed. Pods will retry when it reconnects.")
                }
                prefs.history().firstOrNull { it.component == BatteryComponent.CASE }?.let {
                    Text("Last recorded case change\n${it.level}% · ${stamp(it.time)}")
                }
            }
        }
    }
}
