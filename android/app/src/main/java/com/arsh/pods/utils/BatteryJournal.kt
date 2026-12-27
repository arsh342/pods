package com.arsh.pods.utils

import android.content.SharedPreferences
import androidx.core.content.edit
import com.arsh.pods.data.Battery
import com.arsh.pods.data.BatteryComponent
import com.arsh.pods.data.BatteryStatus

internal const val HISTORY_KEY = "battery_history_v1"
internal const val DEFAULT_ALERTS = "10, 5, 2, 1"

internal fun alertKey(component: Int) =
    if (component == BatteryComponent.CASE) "case_alerts" else "bud_alerts"

internal fun parseAlerts(text: String): List<Int>? {
    if (text.isBlank()) return emptyList()
    val values = text.split(',').map { it.trim().toIntOrNull()?.takeIf { n -> n in 1..95 } ?: return null }
    return values.distinct().sorted().takeIf { it.size <= 8 }
}

internal fun SharedPreferences.alerts(component: Int): List<Int> =
    parseAlerts(getString(alertKey(component), DEFAULT_ALERTS) ?: DEFAULT_ALERTS) ?: listOf(1, 2, 5, 10)

internal data class BatterySample(val time: Long, val component: Int, val level: Int, val status: Int) {
    fun encode() = "$time,$component,$level,$status"

    companion object {
        fun decode(line: String): BatterySample? {
            val parts = line.split(',')
            if (parts.size != 4) return null
            return BatterySample(parts[0].toLongOrNull() ?: return null, parts[1].toIntOrNull() ?: return null,
                parts[2].toIntOrNull() ?: return null, parts[3].toIntOrNull() ?: return null)
        }
    }
}

internal fun appendReadings(history: List<BatterySample>, battery: List<Battery>, time: Long): List<BatterySample> {
    val changes = battery.mapNotNull { reading ->
        if (reading.status == BatteryStatus.DISCONNECTED || reading.level !in 1..100) return@mapNotNull null
        val last = history.firstOrNull { it.component == reading.component }
        if (last?.level == reading.level && last.status == reading.status) return@mapNotNull null
        BatterySample(time, reading.component, reading.level, reading.status)
    }
    return if (changes.isEmpty()) history else (changes + history).take(240)
}

internal fun SharedPreferences.history() = getString(HISTORY_KEY, null).orEmpty()
    .lineSequence().mapNotNull(BatterySample::decode).toList()

@Synchronized
internal fun recordBattery(prefs: SharedPreferences, battery: List<Battery>) {
    if (!prefs.getBoolean("keep_history", true)) return
    val old = prefs.history()
    val updated = appendReadings(old, battery, System.currentTimeMillis())
    if (old !== updated) prefs.edit { putString(HISTORY_KEY, updated.joinToString("\n") { it.encode() }) }
}
