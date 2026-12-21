package com.personal.ledcontrol

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.personal.ledcontrol.ble.BleManager
import com.personal.ledcontrol.ble.LedPrefs
import com.personal.ledcontrol.ui.LedControlTheme
import com.personal.ledcontrol.ui.MainScreen

class MainActivity : ComponentActivity() {
    private lateinit var ble: BleManager
    private lateinit var prefs: LedPrefs
    private var btEnabledState = mutableStateOf(false)
    private var syncTickState = mutableStateOf(0)

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        checkBluetoothAndAutoConnect()
    }

    private val btEnableLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        btEnabledState.value = ble.isBluetoothEnabled()
        syncTickState.value++
        if (btEnabledState.value && prefs.autoConnect && prefs.selectedAddress == null) {
            ble.startScan()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ble = BleManager(this, keepAlive = true)
        prefs = LedPrefs(this)
        requestNeededPermissions()

        setContent {
            val btOn by btEnabledState
            val syncTick by syncTickState
            var dynamicColor by remember { mutableStateOf(prefs.useDynamicColor) }
            LedControlTheme(useDynamicColor = dynamicColor) {
                MainScreen(
                    ble = ble,
                    prefs = prefs,
                    btEnabled = btOn,
                    syncTick = syncTick,
                    onRequestBtEnable = { promptEnableBluetooth() },
                    onStateChanged = { LedWidgetProvider.updateAll(this) },
                    onDynamicColorChanged = { dynamicColor = it }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        btEnabledState.value = ble.isBluetoothEnabled()
        if (btEnabledState.value && prefs.autoConnect && prefs.selectedAddress != null) {
            ble.connectAllKnown()
        }
    }

    override fun onStop() {
        super.onStop()
        ble.disconnect()
    }

    private fun requestNeededPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permLauncher.launch(missing.toTypedArray())
        } else {
            checkBluetoothAndAutoConnect()
        }
    }

    private fun checkBluetoothAndAutoConnect() {
        btEnabledState.value = ble.isBluetoothEnabled()
        if (!btEnabledState.value) {
            promptEnableBluetooth()
        } else if (prefs.autoConnect && prefs.selectedAddress == null) {
            ble.startScan()
        }
    }

    private fun promptEnableBluetooth() {
        runCatching {
            btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }
    }
}
