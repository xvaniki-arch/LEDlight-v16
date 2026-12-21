package com.personal.ledcontrol.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.graphics.Color
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class DiscoveredDevice(
    val name: String,
    val address: String,
    val rssi: Int,
    val isLikelyLed: Boolean,
    val protocol: LedProtocol
)

class BleManager(
    private val context: Context,
    private val keepAlive: Boolean = false
) {
    private val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? get() = btManager.adapter
    private val handler = Handler(Looper.getMainLooper())
    private val prefs = LedPrefs(context)

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private val _scanStatus = MutableStateFlow("")
    val scanStatus: StateFlow<String> = _scanStatus

    private val _devices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredDevice>> = _devices

    var onProtocolDetected: ((LedProtocol) -> Unit)? = null

    private var activeGatt: BluetoothGatt? = null
    private var activeAddr: String? = null
    private var writeChar: BluetoothGattCharacteristic? = null
    private var pendingBytes: ByteArray? = null
    private var pendingCallback: ((Boolean) -> Unit)? = null
    private var lastWriteMs = 0L

    private val foundMap = linkedMapOf<String, DiscoveredDevice>()

    private val ledKeywords = listOf(
        "ELK", "LED", "BLEDOM", "BLEDOB", "BLEDDM", "TRIONES", "QHM", "BRG", "MELK",
        "BJ_", "IDEAL", "DUOCO", "MAGIC", "ZENGGE", "FLUX", "LOTUS", "ISTRIP", "HAPPY",
        "KEEPSMILE", "KS01", "KS03", "SP105", "SP108", "SP110", "SP601", "SP611", "SP621",
        "SMART", "LIGHT", "LAMP", "RGB", "STRIP", "AK001", "DMX", "H61"
    )
    private val ledServicePrefixes = listOf(
        "0000fff0", "0000ffe0", "0000ffe5", "0000ffd5", "0000ee00",
        "0000ffb0", "0000fee9", "0000ae00", "0000ae30"
    )

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val d = result.device ?: return
            val addr = d.address ?: return
            val recName = runCatching { result.scanRecord?.deviceName }.getOrNull()
            val devName = runCatching { d.name }.getOrNull()
            val displayName = listOfNotNull(recName, devName).firstOrNull { it.isNotBlank() } ?: "Без имени ($addr)"

            val uuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString().lowercase() }.orEmpty()
            val upper = displayName.uppercase()
            val likely = ledKeywords.any { it in upper } || uuids.any { u -> ledServicePrefixes.any { u.startsWith(it) } }

            val detected = LedProtocol.detectFromGatt(displayName, uuids, emptyList())
            val savedId = prefs.getProtocolFor(addr)
            val proto = if (savedId != null && prefs.isManualProtocol(addr)) LedProtocol.byId(savedId) else detected

            foundMap[addr] = DiscoveredDevice(
                name = displayName,
                address = addr,
                rssi = result.rssi,
                isLikelyLed = likely,
                protocol = proto
            )
            _devices.value = foundMap.values
                .sortedWith(compareByDescending<DiscoveredDevice> { it.isLikelyLed }.thenByDescending { it.rssi })
        }

        override fun onScanFailed(errorCode: Int) {
            _scanning.value = false
            _scanStatus.value = "Ошибка сканирования (код $errorCode)"
        }
    }

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun startScan(timeoutMs: Long = 8000L) {
        val bt = adapter ?: return
        if (!bt.isEnabled) {
            _scanStatus.value = "Сначала включи Bluetooth"
            return
        }
        val scanner = bt.bluetoothLeScanner ?: return
        if (_scanning.value) return
        foundMap.clear()
        _devices.value = emptyList()
        _scanning.value = true
        _scanStatus.value = "Ищу устройства рядом…"

        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        runCatching { scanner.startScan(null, settings, scanCallback) }
            .onFailure {
                _scanning.value = false
                _scanStatus.value = "Нет прав для поиска Bluetooth"
                return
            }

        handler.postDelayed({
            stopScan()
            if (_devices.value.isEmpty()) {
                _scanStatus.value = if (!isLocationEnabled()) {
                    "Ничего не найдено. Включи Геолокацию и закрой LotusLamp X."
                } else {
                    "Ничего не найдено. Полностью закрой LotusLamp X."
                }
            } else {
                val leds = _devices.value.count { it.isLikelyLed }
                _scanStatus.value = "Найдено: ${_devices.value.size} (похожих на ленту: $leds)"
            }
        }, timeoutMs)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!_scanning.value) return
        _scanning.value = false
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        runCatching { activeGatt?.disconnect() }
        runCatching { activeGatt?.close() }
        activeGatt = null
        activeAddr = null
        writeChar = null
        _connected.value = false
    }

    @SuppressLint("MissingPermission")
    fun connectCurrent() {
        val addr = prefs.selectedAddress ?: return
        if (activeGatt != null && activeAddr == addr && writeChar != null) return
        ensureConnected(addr)
    }

    @SuppressLint("MissingPermission")
    private fun ensureConnected(addr: String) {
        val bt = adapter ?: return
        if (!bt.isEnabled) return
        if (activeAddr != addr) disconnect()
        val device = runCatching { bt.getRemoteDevice(addr) }.getOrNull() ?: return
        activeAddr = addr
        activeGatt = device.connectGatt(context, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    _connected.value = true
                    gatt.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    _connected.value = false
                    writeChar = null
                    runCatching { gatt.close() }
                    if (activeGatt == gatt) activeGatt = null
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                val allServiceUuids = gatt.services.map { it.uuid.toString() }
                val writableChars = gatt.services.flatMap { it.characteristics }.filter {
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 ||
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                }
                val allCharUuids = writableChars.map { it.uuid.toString() }

                val proto = if (prefs.isManualProtocol(addr)) {
                    LedProtocol.byId(prefs.getProtocolFor(addr) ?: prefs.protocolId)
                } else {
                    val detected = LedProtocol.detectFromGatt(prefs.selectedName, allServiceUuids, allCharUuids)
                    prefs.setProtocolFor(addr, detected.id, manual = false)
                    prefs.protocolId = detected.id
                    prefs.isAsync = detected.supportsAsyncEffects
                    handler.post { onProtocolDetected?.invoke(detected) }
                    detected
                }

                writeChar = gatt.getService(proto.serviceUuid)?.getCharacteristic(proto.charUuid)
                    ?: writableChars.firstOrNull { it.uuid == proto.charUuid }
                    ?: writableChars.firstOrNull()

                val bytes = pendingBytes
                val cb = pendingCallback
                pendingBytes = null
                pendingCallback = null
                if (bytes != null) {
                    writeNow(gatt, bytes, cb)
                }
            }
        }, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    private fun writeNow(gatt: BluetoothGatt, bytes: ByteArray, onDone: ((Boolean) -> Unit)?) {
        val char = writeChar
        if (char == null) {
            onDone?.invoke(false)
            return
        }
        val writeType = if ((char.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        val ok = if (Build.VERSION.SDK_INT >= 33) {
            gatt.writeCharacteristic(char, bytes, writeType) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            char.value = bytes
            char.writeType = writeType
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(char)
        }
        lastWriteMs = System.currentTimeMillis()
        handler.post { onDone?.invoke(ok) }

        if (!keepAlive) {
            handler.postDelayed({ disconnect() }, 240)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendCommand(bytes: ByteArray, onDone: ((Boolean) -> Unit)? = null) {
        val addr = prefs.selectedAddress
        val bt = adapter
        if (addr == null || bt == null || !bt.isEnabled || bytes.isEmpty()) {
            onDone?.invoke(false)
            return
        }
        val gatt = activeGatt
        if (gatt != null && activeAddr == addr && writeChar != null) {
            writeNow(gatt, bytes, onDone)
        } else {
            pendingBytes = bytes
            pendingCallback = onDone
            ensureConnected(addr)
        }
    }

    private fun currentProtocol(): LedProtocol {
        val addr = prefs.selectedAddress
        val id = if (addr != null) prefs.getProtocolFor(addr) ?: prefs.protocolId else prefs.protocolId
        return LedProtocol.byId(id)
    }

    fun sendPower(on: Boolean, onDone: ((Boolean) -> Unit)? = null) {
        prefs.isOn = on
        sendCommand(currentProtocol().powerBytes(on), onDone)
    }

    fun sendColor(argb: Int, onDone: ((Boolean) -> Unit)? = null) {
        prefs.colorHex = argb
        prefs.isOn = true
        prefs.activeModeId = "static"
        val now = System.currentTimeMillis()
        if (now - lastWriteMs < 75L && activeGatt != null) return
        val addr = prefs.selectedAddress
        val order = if (addr != null) prefs.getColorOrderFor(addr) else prefs.colorOrder
        sendCommand(currentProtocol().colorBytes(Color.red(argb), Color.green(argb), Color.blue(argb), order), onDone)
    }

    fun sendBrightness(percent: Int, onDone: ((Boolean) -> Unit)? = null) {
        prefs.brightness = percent
        sendCommand(currentProtocol().brightnessBytes(percent), onDone)
    }

    fun sendEffect(code: Int, onDone: ((Boolean) -> Unit)? = null) {
        val bytes = currentProtocol().effectBytes(code)
        if (bytes.isNotEmpty()) sendCommand(bytes, onDone) else onDone?.invoke(false)
    }

    fun sendSpeed(percent: Int, onDone: ((Boolean) -> Unit)? = null) {
        prefs.speed = percent
        val bytes = currentProtocol().speedBytes(percent)
        if (bytes.isNotEmpty()) sendCommand(bytes, onDone) else onDone?.invoke(true)
    }

    fun runColorCalibration() {
        val seq = listOf(Color.RED, Color.GREEN, Color.BLUE)
        val addr = prefs.selectedAddress
        val order = if (addr != null) prefs.getColorOrderFor(addr) else prefs.colorOrder
        seq.forEachIndexed { idx, c ->
            handler.postDelayed({
                sendCommand(currentProtocol().colorBytes(Color.red(c), Color.green(c), Color.blue(c), order))
            }, idx * 750L)
        }
    }
}
