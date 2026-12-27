package com.arsh.pods.presentation.screens

import com.arsh.pods.presentation.components.OneUiDialog
import com.arsh.pods.presentation.components.DialogField
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.arsh.pods.data.ListeningProfile
import com.arsh.pods.presentation.viewmodel.AirPodsUiState
import com.arsh.pods.services.audioAddress

@Composable
internal fun ListeningProfiles(state: AirPodsUiState, apply: (ListeningProfile) -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val prefix = "profile.${context.audioAddress() ?: state.actualModel}."
    var names by remember(prefix) {
        mutableStateOf(prefs.all.keys.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }.sorted())
    }
    var name by remember { mutableStateOf("") }
    val current = ListeningProfile.capture(state.controlStates, state.capabilities,
        state.customEq.takeIf { state.customEqReported })
    val labelToSave = name.trim()
    val save = {
        if (labelToSave.isNotEmpty() && !current.empty) {
            prefs.edit { putString(prefix + labelToSave, current.encode()) }
            close()
        }
    }
    OneUiDialog("Listening profiles", close,
        action = if (labelToSave in names) "Replace" else "Save",
        secondary = "Cancel", enabled = labelToSave.isNotEmpty() && !current.empty, confirm = save) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Save the current listening settings for this pair. Only available controls are included.")
            if (current.empty) Text("Waiting for settings from your AirPods.")
            DialogField(name, { name = it.take(32) }, "Profile name", done = save)
            names.forEach { label ->
                val profile = ListeningProfile.decode(prefs.getString(prefix + label, "").orEmpty())
                HorizontalDivider()
                Text(label, style = MaterialTheme.typography.titleMedium)
                if (profile != null) {
                    Text(listOfNotNull(
                        profile.mode?.let { listOf("Off", "Noise cancellation", "Transparency", "Adaptive")[it - 1] },
                        profile.strength?.let { "Adaptive audio ${100 - it}%" },
                        profile.conversation?.let { if (it == 1) "Conversation on" else "Conversation off" },
                        profile.eq?.let { if (it.isEnabled()) "EQ ${it.low}/${it.mid}/${it.high}" else "EQ off" }
                    ).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
                Row {
                    TextButton(enabled = profile != null, onClick = { profile?.let(apply); close() }) { Text("Apply") }
                    TextButton(onClick = {
                        prefs.edit { remove(prefix + label) }
                        names = names - label
                    }) { Text("Delete") }
                }
            }
        }
    }
}
