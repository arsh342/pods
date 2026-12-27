package com.arsh.pods.presentation.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.arsh.pods.MainActivity
import com.arsh.pods.R
import com.arsh.pods.bluetooth.AACPManager.Companion.ControlCommandIdentifiers as Command
import com.arsh.pods.bluetooth.BluetoothConnectionManager
import com.arsh.pods.data.AirPodsModels
import com.arsh.pods.data.Capability
import com.arsh.pods.services.ServiceManager

internal fun listeningModes(capabilities: Set<Capability>, off: Boolean): List<Int> = buildList {
    if (Capability.LISTENING_MODE !in capabilities) return@buildList
    if (off) add(1)
    add(3)
    if (Capability.ADAPTIVE_AUDIO in capabilities) add(4)
    add(2)
}

internal fun Context.supportedModes(): List<Int> {
    val service = ServiceManager.getService()
    val model = service?.airpodsInstance?.model ?: AirPodsModels.remembered(this) ?: return emptyList()
    val reported = service?.aacpManager?.getControlCommandStatus(Command.ALLOW_OFF_OPTION)?.value?.firstOrNull()
    val off = reported?.let { it.toInt() == 1 }
        ?: getSharedPreferences("settings", Context.MODE_PRIVATE).getBoolean("off_listening_mode", true)
    return listeningModes(model.capabilities, off)
}

internal fun Context.requestListeningMode(mode: Int): Boolean {
    val service = ServiceManager.getService()
    val sent = mode in supportedModes() && BluetoothConnectionManager.aacpSocket?.isConnected == true &&
        service?.aacpManager?.sendControlCommand(Command.LISTENING_MODE.value, mode) == true
    if (!sent) Toast.makeText(this, R.string.mode_unavailable, Toast.LENGTH_SHORT).show()
    return sent
}

class ListeningWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetSettings.remove(context, it) }
    }

    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        oldWidgetIds.zip(newWidgetIds).forEach { (old, new) -> WidgetSettings.move(context, old, new) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != CHANGE) return super.onReceive(context, intent)
        context.requestListeningMode(intent.getIntExtra("mode", -1))
        refresh(context)
    }

    companion object {
        private const val CHANGE = "com.arsh.pods.WIDGET_MODE"
        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private data class Button(val mode: Int, val slot: Int, val icon: Int, val pill: Int, val label: Int)
        private val buttons = listOf(
            Button(1, R.id.mode_off, R.id.icon_off, R.id.highlight_off, R.string.off),
            Button(3, R.id.mode_transparency, R.id.icon_transparency, R.id.highlight_transparency, R.string.transparency),
            Button(4, R.id.mode_adaptive, R.id.icon_adaptive, R.id.highlight_adaptive, R.string.adaptive),
            Button(2, R.id.mode_cancel, R.id.icon_cancel, R.id.highlight_cancel, R.string.noise_cancellation)
        )

        fun refresh(context: Context, disconnected: Boolean = false) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ListeningWidget::class.java))
            if (ids.isEmpty()) return
            val service = ServiceManager.getService()
            val active = !disconnected && BluetoothConnectionManager.aacpSocket?.isConnected == true && service != null
            val modes = if (active) context.supportedModes() else emptyList()
            val selected = if (active) service.getANC() else null
            for (id in ids) {
                manager.updateAppWidget(id, render(context, WidgetSettings.load(context, id), modes, selected, active))
            }
        }

        internal fun preview(context: Context, appearance: WidgetAppearance): RemoteViews {
            val modes = context.supportedModes().ifEmpty { buttons.map { it.mode } }
            val selected = ServiceManager.getService()?.getANC()?.takeIf { it in modes }
                ?: if (4 in modes) 4 else modes.first()
            return render(context, appearance, modes, selected, active = true, preview = true)
        }

        private fun render(
            context: Context, appearance: WidgetAppearance, modes: List<Int>,
            selected: Int?, active: Boolean, preview: Boolean = false
        ): RemoteViews = RemoteViews(context.packageName, R.layout.listening_widget).apply {
            fun colors(id: Int, method: String, light: Int, dark: Int) {
                when (appearance.theme) {
                    WidgetTheme.SYSTEM -> setColorInt(id, method, light, dark)
                    WidgetTheme.DARK -> setInt(id, method, dark)
                    WidgetTheme.LIGHT -> setInt(id, method, light)
                }
            }
            colors(R.id.mode_background, "setColorFilter", Color.WHITE, Color.BLACK)
            setInt(R.id.mode_background, "setImageAlpha", backgroundAlpha(appearance.transparency))
            setViewVisibility(R.id.mode_status, if (modes.isEmpty()) View.VISIBLE else View.GONE)
            if (modes.isEmpty()) {
                colors(R.id.mode_status, "setTextColor", DARK_INK, LIGHT_INK)
                setTextViewText(R.id.mode_status, context.getString(
                    if (active) R.string.mode_unavailable else R.string.airpods_not_connected))
                val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), FLAGS)
                setOnClickPendingIntent(R.id.mode_status, open)
            }
            for ((mode, slot, icon, pill, labelId) in buttons) {
                setViewVisibility(slot, if (mode in modes) View.VISIBLE else View.GONE)
                if (mode !in modes) continue
                val chosen = mode == selected
                setViewVisibility(pill, if (chosen) View.VISIBLE else View.GONE)
                if (chosen) {
                    setInt(pill, "setColorFilter", appearance.highlight.color)
                    setInt(pill, "setImageAlpha", backgroundAlpha(appearance.highlightTransparency))
                    colors(icon, "setColorFilter", appearance.selectedInk(false), appearance.selectedInk(true))
                } else {
                    colors(icon, "setColorFilter", DARK_INK, LIGHT_INK)
                }
                val label = context.getString(labelId)
                setContentDescription(slot, if (chosen) context.getString(R.string.selected_mode, label) else label)
                if (!preview) {
                    val intent = Intent(context, ListeningWidget::class.java).setAction(CHANGE).putExtra("mode", mode)
                    setOnClickPendingIntent(slot, PendingIntent.getBroadcast(context, mode, intent, FLAGS))
                }
            }
        }
    }
}
