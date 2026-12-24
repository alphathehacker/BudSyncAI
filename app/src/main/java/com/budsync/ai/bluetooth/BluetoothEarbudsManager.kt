package com.budsync.ai.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.budsync.ai.model.EarbudsState
import com.budsync.ai.model.PairedEarbuds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BluetoothEarbudsManager(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _state = MutableStateFlow(EarbudsState())
    val state: StateFlow<EarbudsState> = _state.asStateFlow()

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private var receiverRegistered = false
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as? BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as? BluetoothHeadset
            }
            refreshDevices(triggerPopupOnNewConnection = false)
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
            refreshDevices(triggerPopupOnNewConnection = false)
        }
    }

    private val btReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }

            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED,
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED,
                BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED -> {
                    val connState = intent.getIntExtra(
                        BluetoothProfile.EXTRA_STATE,
                        BluetoothProfile.STATE_CONNECTED
                    )
                    if (connState == BluetoothProfile.STATE_CONNECTED) {
                        refreshDevices(triggerPopupOnNewConnection = true)
                    } else if (connState == BluetoothProfile.STATE_DISCONNECTED) {
                        refreshDevices(triggerPopupOnNewConnection = false)
                    }
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    refreshDevices(triggerPopupOnNewConnection = false)
                }

                ACTION_BATTERY_LEVEL_CHANGED -> {
                    val level = intent.getIntExtra(EXTRA_BATTERY_LEVEL, -1)
                    if (level in 0..100 && device != null && hasBluetoothPermission()) {
                        _state.update { current ->
                            val matchesCurrent = current.deviceAddress.isEmpty() ||
                                current.deviceAddress == device.address
                            if (matchesCurrent) {
                                current.copy(
                                    batteryLevel = level,
                                    lastUpdatedLabel = timeFormat.format(Date())
                                )
                            } else {
                                current
                            }
                        }
                    }
                }

                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    refreshDevices(triggerPopupOnNewConnection = false)
                }
            }
        }
    }

    fun start() {
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
                addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
                addAction(ACTION_BATTERY_LEVEL_CHANGED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(btReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(btReceiver, filter)
            }
            receiverRegistered = true
        }

        if (hasBluetoothPermission() && bluetoothAdapter != null) {
            try {
                bluetoothAdapter.getProfileProxy(context, profileListener, BluetoothProfile.A2DP)
                bluetoothAdapter.getProfileProxy(context, profileListener, BluetoothProfile.HEADSET)
            } catch (_: SecurityException) {
            }
        }
        refreshDevices(triggerPopupOnNewConnection = false)
    }

    fun stop() {
        if (receiverRegistered) {
            try {
                context.unregisterReceiver(btReceiver)
            } catch (_: IllegalArgumentException) {
            }
            receiverRegistered = false
        }
        try {
            a2dpProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
            headsetProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        } catch (_: Throwable) {
        }
        a2dpProxy = null
        headsetProxy = null
    }

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshDevices(triggerPopupOnNewConnection: Boolean = false) {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _state.update {
                it.copy(
                    isBluetoothEnabled = false,
                    isConnected = false,
                    deviceName = "Bluetooth unavailable",
                    connectionNote = "Use Demo Preview to explore all features"
                )
            }
            return
        }

        if (!hasBluetoothPermission()) {
            if (_state.value.isDemoMode) return
            _state.update {
                it.copy(
                    isBluetoothEnabled = adapter.isEnabled,
                    isConnected = false,
                    deviceName = "Permission needed",
                    connectionNote = "Allow Bluetooth permission to detect your earbuds"
                )
            }
            return
        }

        val btEnabled = try {
            adapter.isEnabled
        } catch (_: SecurityException) {
            false
        }

        if (!btEnabled) {
            if (_state.value.isDemoMode) return
            _state.update {
                it.copy(
                    isBluetoothEnabled = false,
                    isConnected = false,
                    deviceName = "Bluetooth is turned off",
                    batteryLevel = null,
                    pairedDevices = emptyList(),
                    connectionNote = "Turn on Bluetooth and connect your earbuds"
                )
            }
            return
        }

        val connectedAddresses = mutableSetOf<String>()
        try {
            a2dpProxy?.connectedDevices?.forEach { connectedAddresses.add(it.address) }
            headsetProxy?.connectedDevices?.forEach { connectedAddresses.add(it.address) }
        } catch (_: SecurityException) {
        }

        val pairedList = mutableListOf<PairedEarbuds>()
        try {
            adapter.bondedDevices?.forEach { device ->
                val isAudio = isAudioDevice(device)
                val isConn = connectedAddresses.contains(device.address) || isDeviceConnectedReflect(device)
                if (isAudio || isConn) {
                    pairedList.add(
                        PairedEarbuds(
                            name = device.name ?: "Bluetooth Earbuds",
                            address = device.address,
                            isConnected = isConn,
                            batteryLevel = getBatteryLevelReflect(device)
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
        }

        val activeDevice = pairedList.firstOrNull { it.isConnected }
        if (activeDevice != null) {
            val wasDisconnected = !_state.value.isConnected || _state.value.isDemoMode
            _state.update {
                it.copy(
                    isBluetoothEnabled = true,
                    isConnected = true,
                    isDemoMode = false,
                    deviceName = activeDevice.name,
                    deviceAddress = activeDevice.address,
                    batteryLevel = activeDevice.batteryLevel,
                    pairedDevices = pairedList.sortedByDescending { d -> d.isConnected },
                    connectionNote = if (activeDevice.batteryLevel != null) {
                        "Connected • Live battery synced"
                    } else {
                        "Connected • Earbuds don't report battery over HFP"
                    },
                    showConnectionPopup = it.showConnectionPopup || (triggerPopupOnNewConnection && wasDisconnected),
                    lastUpdatedLabel = timeFormat.format(Date())
                )
            }
        } else if (!_state.value.isDemoMode) {
            _state.update {
                it.copy(
                    isBluetoothEnabled = true,
                    isConnected = false,
                    deviceName = "No earbuds connected",
                    deviceAddress = "",
                    batteryLevel = null,
                    pairedDevices = pairedList,
                    connectionNote = if (pairedList.isNotEmpty()) {
                        "Connect one of your paired earbuds in Android Settings"
                    } else {
                        "Pair your earbuds or tap Demo Preview to test"
                    },
                    lastUpdatedLabel = timeFormat.format(Date())
                )
            }
        }
    }

    fun enableDemoMode() {
        _state.update {
            it.copy(
                isBluetoothEnabled = true,
                isConnected = true,
                isDemoMode = true,
                deviceName = "My TWS Earbuds",
                deviceAddress = "DEMO:BE:42:99:1A",
                batteryLevel = 84,
                connectionNote = "Demo Preview active • Live UI simulation",
                pairedDevices = listOf(
                    PairedEarbuds("My TWS Earbuds", "DEMO:BE:42:99:1A", true, 84),
                    PairedEarbuds("Studio Neckband", "DEMO:88:11:3C:0F", false, null)
                ),
                showConnectionPopup = true,
                lastUpdatedLabel = timeFormat.format(Date())
            )
        }
    }

    fun disableDemoMode() {
        _state.update { it.copy(isDemoMode = false, showConnectionPopup = false) }
        refreshDevices(triggerPopupOnNewConnection = false)
    }

    fun triggerConnectionPopup() {
        _state.update { it.copy(showConnectionPopup = true) }
    }

    fun dismissConnectionPopup() {
        _state.update { it.copy(showConnectionPopup = false) }
    }

    @SuppressLint("MissingPermission")
    private fun isAudioDevice(device: BluetoothDevice): Boolean {
        return try {
            val major = device.bluetoothClass?.majorDeviceClass
            major == BluetoothClass.Device.Major.AUDIO_VIDEO
        } catch (_: SecurityException) {
            false
        }
    }

    private fun getBatteryLevelReflect(device: BluetoothDevice): Int? {
        return try {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val result = method.invoke(device) as? Int ?: -1
            if (result in 0..100) result else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun isDeviceConnectedReflect(device: BluetoothDevice): Boolean {
        return try {
            val method = device.javaClass.getMethod("isConnected")
            (method.invoke(device) as? Boolean) == true
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        const val ACTION_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        const val EXTRA_BATTERY_LEVEL =
            "android.bluetooth.device.extra.BATTERY_LEVEL"
    }
}
