package com.kabirinvents.kabirlauncher

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.core.content.ContextCompat

/** Foreground listeners give Wi-Fi and Bluetooth rules a quick response while KabirUI is open. */
internal class SmartHomeTriggerMonitor(private val context: Context) {
    private val connectivity by lazy { context.getSystemService(ConnectivityManager::class.java) }
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var receiverRegistered = false

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == BluetoothDevice.ACTION_ACL_CONNECTED || intent.action == BluetoothDevice.ACTION_ACL_DISCONNECTED) {
                requestEvaluation(SmartHomeTriggerKind.BLUETOOTH)
            }
        }
    }

    fun start() {
        if (networkCallback == null) runCatching {
            val manager = connectivity ?: return@runCatching
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = requestEvaluation(SmartHomeTriggerKind.WIFI)
                override fun onLost(network: Network) = requestEvaluation(SmartHomeTriggerKind.WIFI)
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) =
                    requestEvaluation(SmartHomeTriggerKind.WIFI)
            }
            manager.registerNetworkCallback(
                NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),
                callback
            )
            networkCallback = callback
        }
        if (!receiverRegistered) runCatching {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            }
            ContextCompat.registerReceiver(context, bluetoothReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            receiverRegistered = true
        }
        SmartHomeTriggerScheduler.sync(context)
    }

    fun stop() {
        networkCallback?.let { callback -> runCatching { connectivity?.unregisterNetworkCallback(callback) } }
        networkCallback = null
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(bluetoothReceiver) }
            receiverRegistered = false
        }
    }

    private fun requestEvaluation(kind: SmartHomeTriggerKind) {
        if (SmartHomeTriggerStore.read(context).any { it.enabled && it.kind == kind }) {
            SmartHomeTriggerScheduler.evaluateSoon(context)
        }
    }
}
