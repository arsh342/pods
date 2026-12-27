package com.arsh.pods.services

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.arsh.pods.bluetooth.BluetoothConnectionManager

internal fun Context.audioAddress(): String? =
    getSharedPreferences("settings", Context.MODE_PRIVATE).getString("mac_address", null)
        ?.takeIf(BluetoothAdapter::checkBluetoothAddress)

internal fun Context.associationId(address: String): Int? {
    if (Build.VERSION.SDK_INT < 37) return null
    return runCatching {
        getSystemService(CompanionDeviceManager::class.java)?.myAssociations
            ?.firstOrNull { it.deviceMacAddress?.toString().equals(address, true) }?.id
    }.getOrNull()
}

/** One explicit user request at a time. A successful request still needs a profile transition. */
internal class CompanionAudio(private val service: AirPodsService) {
    private val handler = Handler(Looper.getMainLooper())
    private var pending = false
    private var cancel: (() -> Unit)? = null
    @Volatile private var pausedAddress: String? = null
    fun pauses(address: String) = address == pausedAddress
    fun close() = cancel?.invoke()

    fun request(connect: Boolean): Boolean {
        if (Build.VERSION.SDK_INT < 37) return false
        val address = service.audioAddress() ?: return false
        if (service.associationId(address) == null) return false
        if (pending) return true
        if (service.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            service.sendToast("Allow Nearby devices to control Bluetooth audio.")
            return true
        }
        val audio = service.getSystemService(AudioManager::class.java)
        if (audio.mode != AudioManager.MODE_NORMAL) {
            service.sendToast("End the call or recording before switching Bluetooth audio.")
            return true
        }
        runCatching { start(address, connect) }.onFailure {
            close()
            service.sendToast("Bluetooth control unavailable. Use Android Bluetooth settings.")
        }
        return true
    }

    @RequiresApi(37)
    @SuppressLint("MissingPermission")
    private fun start(address: String, connect: Boolean) {
        val adapter = service.getSystemService(BluetoothManager::class.java).adapter
        val target = adapter.getRemoteDevice(address)
        if (!adapter.isEnabled || target.bondState != BluetoothDevice.BOND_BONDED ||
            service.device?.let { it.address != address } == true) {
            service.sendToast("Check Bluetooth and pair these AirPods in Android settings.")
            return
        }
        val profiles = mutableMapOf<Int, BluetoothProfile>()
        var active = true
        val poll = object : Runnable {
            override fun run() {
                if (!active) return
                val done = runCatching {
                    val media = profiles[BluetoothProfile.A2DP]?.getConnectionState(target)
                    val calls = profiles[BluetoothProfile.HEADSET]?.getConnectionState(target)
                    if (connect) media == BluetoothProfile.STATE_CONNECTED
                    else media == BluetoothProfile.STATE_DISCONNECTED && calls == BluetoothProfile.STATE_DISCONNECTED
                }.getOrDefault(false)
                if (done) {
                    close()
                    service.sendToast(if (connect) "Bluetooth audio connected" else "Bluetooth audio disconnected")
                    if (connect && service.audioAddress() == address && BluetoothConnectionManager.aacpSocket?.isConnected != true) {
                        service.reconnectFromSavedMac()
                    }
                } else handler.postDelayed(this, 500)
            }
        }
        val timeout = Runnable {
            close()
            service.sendToast("Couldn’t confirm the audio change. Check Android Bluetooth settings.")
        }
        pending = true
        cancel = {
            active = false
            pending = false
            pausedAddress = null
            cancel = null
            handler.removeCallbacks(poll)
            handler.removeCallbacks(timeout)
            profiles.forEach { (id, proxy) -> adapter.closeProfileProxy(id, proxy) }
        }
        if (!connect) pausedAddress = address
        val status = if (connect) target.connect() else target.disconnect()
        if (status != BluetoothStatusCodes.SUCCESS) {
            close()
            service.sendToast("Android declined the request. Check Bluetooth settings.")
            return
        }
        if (!connect) service.disconnectAirPods()
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (active) profiles[profile] = proxy else adapter.closeProfileProxy(profile, proxy)
            }
            override fun onServiceDisconnected(profile: Int) { profiles.remove(profile) }
        }
        adapter.getProfileProxy(service, listener, BluetoothProfile.A2DP)
        adapter.getProfileProxy(service, listener, BluetoothProfile.HEADSET)
        handler.postDelayed(timeout, 12000)
        handler.postDelayed(poll, 1000)
    }
}
