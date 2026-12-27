package com.arsh.pods.presentation.screens

import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.arsh.pods.presentation.components.StyledList
import com.arsh.pods.presentation.components.StyledListItem
import com.arsh.pods.services.associationId
import com.arsh.pods.services.audioAddress

@Composable
internal fun CompanionSetup() {
    val context = LocalContext.current
    if (Build.VERSION.SDK_INT < 37 ||
        !context.packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP)) return
    val manager = context.getSystemService(CompanionDeviceManager::class.java) ?: return
    val address = context.audioAddress()
    var association by remember(address) { mutableStateOf(address?.let(context::associationId)) }
    var busy by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        association = address?.let(context::associationId)
        busy = false
    }
    fun failed() {
        busy = false
        Toast.makeText(context, "Couldn’t link AirPods. Check pairing and keep them nearby.", Toast.LENGTH_LONG).show()
    }
    StyledList(title = "Bluetooth audio") {
        StyledListItem(
            name = if (association == null) "Link AirPods with Android" else "Unlink audio controls",
            enabled = address != null && !busy,
            description = when {
                address == null -> "Connect AirPods to Pods first."
                association != null -> "Stop controlling Android audio connections. Pairing stays intact."
                else -> "Let Connect and Disconnect control calls and media as well as Pods."
            },
            onClick = {
                if (address != null && !busy) {
                    val id = association
                    if (id != null) {
                        runCatching { manager.disassociate(id) }.onFailure { failed() }
                        association = context.associationId(address)
                    } else {
                        busy = true
                        val request = AssociationRequest.Builder().setSingleDevice(true)
                            .addDeviceFilter(BluetoothDeviceFilter.Builder().setAddress(address).build()).build()
                        runCatching {
                            manager.associate(request, context.mainExecutor, object : CompanionDeviceManager.Callback() {
                                override fun onAssociationPending(intentSender: IntentSender) {
                                    runCatching { launcher.launch(IntentSenderRequest.Builder(intentSender).build()) }
                                        .onFailure { failed() }
                                }
                                override fun onAssociationCreated(info: AssociationInfo) {
                                    association = context.associationId(address)
                                    busy = false
                                }
                                override fun onFailure(error: CharSequence?) = failed()
                            })
                        }.onFailure { failed() }
                    }
                }
            }
        )
        StyledListItem(name = "Android Bluetooth settings", onClick = {
            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        })
    }
}
