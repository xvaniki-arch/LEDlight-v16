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

    // Multi-device GATT connection pool: keeps ALL saved strips connected simultaneously!
    private val gattPool = linkedMapOf<String, BluetoothGatt>()
    private val charPool = linkedMapOf<String, BluetoothGattCharacteristic>()
    private val pendingQueues = hashMapOf<String, ArrayDeque<Pair<ByteArray, ((Boolean) -> Unit)?>>>()
    private val writeInFlight = hashSetOf<String>()
    private val writeUnlockMap = hashMapOf<String, Runnable>()
    private val retryMap = hashMapOf<String, Int>()
    private val timeoutMap = hashMapOf<String, Runnable>()
    private val lastWriteMap = hashMapOf<String, Long>()
    private val backoffDelaysMs = longArrayOf(300L, 700L, 1200L)

    private fun enqueueCommand(addr: String, cmd: Pair<ByteArray, ((Boolean) -> Unit)?>) {
        val q = pendingQueues.getOrPut(addr) { ArrayDeque() }
        if (q.size >= 10) {
            val dropped = q.removeFirst()
            handler.post { dropped.second?.invoke(false) }
        }
        q.addLast(cmd)
    }

    private fun failQueue(addr: String) {
        val q = pendingQueues.remove(addr) ?: return
        retryMap.remove(addr)
        clearTimeout(addr)
        writeInFlight.remove(addr)
        writeUnlockMap.remove(addr)?.let { handler.removeCallbacks(it) }
        while (q.isNotEmpty()) {
            val item = q.removeFirst()
            handler.post { item.second?.invoke(false) }
        }
    }

    private fun clearTimeout(addr: String) {
        timeoutMap.remove(addr)?.let { handler.removeCallbacks(it) }
    }

    private fun scheduleTimeout(addr: String, timeoutMs: Long = 6500L) {
        clearTimeout(addr)
        val r = Runnable {
            if (!pendingQueues[addr].isNullOrEmpty()) {
                runCatching { gattPool.remove(addr)?.apply { disconnect(); close() } }
                charPool.remove(addr)
                _connected.value = charPool.isNotEmpty()
                failQueue(addr)
            }
        }
        timeoutMap[addr] = r
        handler.postDelayed(r, timeoutMs)
    }

    private fun drainNext(addr: String) {
        if (writeInFlight.contains(addr)) return
        val gatt = gattPool[addr] ?: return
        if (!charPool.containsKey(addr)) return
        val q = pendingQueues[addr] ?: return
        val next = q.removeFirstOrNull() ?: run {
            pendingQueues.remove(addr)
            clearTimeout(addr)
            retryMap.remove(addr)
            return
        }
        writeNow(addr, gatt, next.first, next.second)
    }

    private val foundMap = linkedMapOf<String, DiscoveredDevice>()
    private val rssiSmooth = hashMapOf<String, Float>()
    private var lastEmitMs = 0L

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

    init {
        loadSavedDevices()
    }

    fun loadSavedDevices() {
        prefs.getKnownAddresses().forEach { addr ->
            if (!foundMap.containsKey(addr)) {
                val raw = prefs.getRawName(addr) ?: prefs.getCustomName(addr) ?: "Лента"
                val proto = LedProtocol.byId(
                    prefs.getProtocolFor(addr)
                        ?: LedProtocol.detectFromName(raw)?.id
                        ?: LedProtocol.ELK_BLEDOB.id
                )
                foundMap[addr] = DiscoveredDevice(
                    name = raw,
                    address = addr,
                    rssi = -70,
                    isLikelyLed = true,
                    protocol = proto
                )
            }
        }
        emitSortedDevices(force = true)
    }

    private fun emitSortedDevices(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastEmitMs < 400L) return
        lastEmitMs = now
        _devices.value = foundMap.values.sortedWith(
            compareByDescending<DiscoveredDevice> { it.isLikelyLed }
                .thenBy { prefs.getDisplayName(it.address, it.name).lowercase() }
        )
    }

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

            if (likely) {
                prefs.setRawName(addr, displayName)
            }
            val detected = LedProtocol.detectFromGatt(displayName, uuids, emptyList())
            val savedId = prefs.getProtocolFor(addr)
            val proto = when {
                savedId != null && prefs.isManualProtocol(addr) -> LedProtocol.byId(savedId)
                LedProtocol.detectFromName(displayName) != null -> detected
                savedId != null -> LedProtocol.byId(savedId)
                else -> detected
            }

            val prevSmooth = rssiSmooth[addr]
            val smooth = if (prevSmooth == null) result.rssi.toFloat() else (prevSmooth * 0.75f + result.rssi * 0.25f)
            rssiSmooth[addr] = smooth

            foundMap[addr] = DiscoveredDevice(
                name = displayName,
                address = addr,
                rssi = smooth.toInt(),
                isLikelyLed = likely || prefs.getKnownAddresses().contains(addr),
                protocol = proto
            )
            emitSortedDevices()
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
        loadSavedDevices()
        disconnect()
        _scanning.value = true
        _scanStatus.value = "Ищу устройства рядом…"

        handler.postDelayed({
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            runCatching { scanner.startScan(null, settings, scanCallback) }
                .onFailure {
                    _scanning.value = false
                    _scanStatus.value = "Нет прав для поиска Bluetooth"
                    return@postDelayed
                }

            handler.postDelayed({
                stopScan()
                emitSortedDevices(force = true)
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
                if (keepAlive && prefs.autoConnect) {
                    connectAllKnown()
                }
            }, timeoutMs)
        }, 160L)
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!_scanning.value) return
        _scanning.value = false
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }

    @SuppressLint("MissingPermission")
    fun disconnect(address: String? = null) {
        if (address != null) {
            runCatching { gattPool.remove(address)?.apply { disconnect(); close() } }
            charPool.remove(address)
            pendingQueues.remove(address)
            writeInFlight.remove(address)
            writeUnlockMap.remove(address)?.let { handler.removeCallbacks(it) }
            retryMap.remove(address)
            clearTimeout(address)
        } else {
            gattPool.values.forEach { g ->
                runCatching { g.disconnect() }
                runCatching { g.close() }
            }
            gattPool.clear()
            charPool.clear()
            pendingQueues.clear()
            writeInFlight.clear()
            writeUnlockMap.values.forEach { handler.removeCallbacks(it) }
            writeUnlockMap.clear()
            retryMap.clear()
            timeoutMap.values.forEach { handler.removeCallbacks(it) }
            timeoutMap.clear()
        }
        _connected.value = charPool.isNotEmpty()
    }

    @SuppressLint("MissingPermission")
    fun connectCurrent() {
        val addr = prefs.selectedAddress ?: return
        ensureConnected(addr)
    }

    @SuppressLint("MissingPermission")
    fun connectAllKnown() {
        val addrs = prefs.getKnownAddresses().toList()
        addrs.forEachIndexed { idx, addr ->
            handler.postDelayed({ ensureConnected(addr) }, idx * 240L)
        }
    }

    @SuppressLint("MissingPermission")
    private fun ensureConnected(addr: String) {
        val bt = adapter ?: return
        if (!bt.isEnabled) return
        if (gattPool.containsKey(addr) && charPool.containsKey(addr)) return
        // Clean up any stale half-open GATT handle so Android doesn't hit status=133
        gattPool.remove(addr)?.let { stale ->
            runCatching { stale.disconnect() }
            runCatching { stale.close() }
        }
        charPool.remove(addr)
        val device = runCatching { bt.getRemoteDevice(addr) }.getOrNull() ?: run {
            failQueue(addr)
            return
        }
        val gatt = device.connectGatt(context, false, object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    gattPool[addr] = g
                    _connected.value = true
                    runCatching { g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }
                    g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                    charPool.remove(addr)
                    writeInFlight.remove(addr)
                    writeUnlockMap.remove(addr)?.let { handler.removeCallbacks(it) }
                    if (gattPool[addr] == g) gattPool.remove(addr)
                    runCatching { g.close() }
                    _connected.value = charPool.isNotEmpty()

                    if (!pendingQueues[addr].isNullOrEmpty()) {
                        val attempt = retryMap[addr] ?: 0
                        if (attempt < backoffDelaysMs.size) {
                            retryMap[addr] = attempt + 1
                            handler.postDelayed({ ensureConnected(addr) }, backoffDelaysMs[attempt])
                        } else {
                            failQueue(addr)
                        }
                    }
                }
            }

            override fun onCharacteristicWrite(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                writeInFlight.remove(addr)
                writeUnlockMap.remove(addr)?.let { handler.removeCallbacks(it) }
                handler.post { drainNext(addr) }
            }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val allServiceUuids = g.services.map { it.uuid.toString() }
                val writableChars = g.services.flatMap { it.characteristics }.filter {
                    (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 ||
                        (it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                }
                val allCharUuids = writableChars.map { it.uuid.toString() }

                val rawName = prefs.getRawName(addr) ?: prefs.selectedName
                val savedId = prefs.getProtocolFor(addr)
                val proto = when {
                    prefs.isManualProtocol(addr) && savedId != null -> LedProtocol.byId(savedId)
                    else -> {
                        val byName = LedProtocol.detectFromName(rawName)
                        val detected = byName
                            ?: if (savedId != null) LedProtocol.byId(savedId)
                            else LedProtocol.detectFromGatt(rawName, allServiceUuids, allCharUuids)
                        prefs.setProtocolFor(addr, detected.id, manual = false)
                        if (prefs.selectedAddress == addr) {
                            prefs.protocolId = detected.id
                            prefs.isAsync = detected.supportsAsyncEffects
                            handler.post { onProtocolDetected?.invoke(detected) }
                        }
                        detected
                    }
                }

                val ch = g.getService(proto.serviceUuid)?.getCharacteristic(proto.charUuid)
                    ?: writableChars.firstOrNull { it.uuid == proto.charUuid }
                    ?: writableChars.firstOrNull()
                if (ch != null) {
                    charPool[addr] = ch
                    _connected.value = true
                }

                retryMap.remove(addr)
                clearTimeout(addr)
                handler.post { drainNext(addr) }
            }
        }, BluetoothDevice.TRANSPORT_LE)
        if (gatt != null) {
            gattPool[addr] = gatt
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeNow(addr: String, gatt: BluetoothGatt, bytes: ByteArray, onDone: ((Boolean) -> Unit)?) {
        val char = charPool[addr]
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
        lastWriteMap[addr] = System.currentTimeMillis()
        writeInFlight.add(addr)
        writeUnlockMap.remove(addr)?.let { handler.removeCallbacks(it) }
        val unlock = Runnable {
            writeInFlight.remove(addr)
            drainNext(addr)
        }
        writeUnlockMap[addr] = unlock
        handler.postDelayed(unlock, 500L)

        handler.post { onDone?.invoke(ok) }

        if (!keepAlive) {
            handler.postDelayed({
                if (pendingQueues[addr].isNullOrEmpty()) disconnect(addr)
            }, 260L)
        }
    }

    private fun protocolFor(addr: String): LedProtocol =
        LedProtocol.byId(prefs.getProtocolFor(addr) ?: prefs.protocolId)

    private fun sendToAddress(addr: String, bytes: ByteArray, onDone: ((Boolean) -> Unit)? = null) {
        val bt = adapter
        if (bt == null || !bt.isEnabled || bytes.isEmpty()) {
            onDone?.invoke(false)
            return
        }
        val gatt = gattPool[addr]
        if (gatt != null && charPool.containsKey(addr)) {
            if (writeInFlight.contains(addr)) {
                enqueueCommand(addr, bytes to onDone)
                scheduleTimeout(addr)
                return
            }
            writeNow(addr, gatt, bytes) { ok ->
                if (ok) {
                    onDone?.invoke(true)
                } else {
                    // Cached GATT handle went stale after BT hiccup: reconnect & retry via backoff
                    disconnect(addr)
                    enqueueCommand(addr, bytes to onDone)
                    retryMap[addr] = 0
                    scheduleTimeout(addr)
                    ensureConnected(addr)
                }
            }
        } else {
            enqueueCommand(addr, bytes to onDone)
            if (!retryMap.containsKey(addr)) retryMap[addr] = 0
            scheduleTimeout(addr)
            ensureConnected(addr)
        }
    }

    fun sendCommand(bytes: ByteArray, onDone: ((Boolean) -> Unit)? = null) {
        val addr = prefs.selectedAddress
        if (addr == null) {
            onDone?.invoke(false)
            return
        }
        sendToAddress(addr, bytes, onDone)
    }

    private fun targetAddresses(forceAll: Boolean): List<String> {
        return when {
            forceAll -> prefs.getKnownAddresses().toList()
            prefs.groupControlAll -> prefs.getGroupAddresses().toList().ifEmpty { listOfNotNull(prefs.selectedAddress) }
            else -> listOfNotNull(prefs.selectedAddress)
        }
    }

    fun sendPower(on: Boolean, onDone: ((Boolean) -> Unit)? = null) {
        if (prefs.groupControlAll) {
            sendPowerGroup(on, prefs.getGroupAddresses().toList()) { anyOk -> onDone?.invoke(anyOk) }
            return
        }
        val addr = prefs.selectedAddress ?: run { onDone?.invoke(false); return }
        prefs.setOnFor(addr, on)
        sendToAddress(addr, protocolFor(addr).powerBytes(on), onDone)
    }

    @SuppressLint("MissingPermission")
    fun sendPowerAll(on: Boolean, onDone: ((Boolean) -> Unit)? = null) {
        prefs.setAllOn(on)
        sendPowerGroup(on, prefs.getKnownAddresses().toList(), onDone)
    }

    @SuppressLint("MissingPermission")
    fun sendPowerGroup(on: Boolean, addrs: List<String>, onDone: ((Boolean) -> Unit)? = null) {
        addrs.forEach { prefs.setOnFor(it, on) }
        val bt = adapter
        if (addrs.isEmpty() || bt == null || !bt.isEnabled) {
            handler.post { onDone?.invoke(false) }
            return
        }
        var remaining = addrs.size
        var anyOk = false
        val markDone = { ok: Boolean ->
            if (ok) anyOk = true
            remaining--
            if (remaining <= 0) handler.post { onDone?.invoke(anyOk) }
        }
        addrs.forEachIndexed { idx, addr ->
            val bytes = protocolFor(addr).powerBytes(on)
            handler.postDelayed({
                sendToAddress(addr, bytes) { ok ->
                    if (!keepAlive) handler.postDelayed({ disconnect(addr) }, 220L)
                    markDone(ok)
                }
            }, idx * 140L)
        }
    }

    fun sendColor(argb: Int, onDone: ((Boolean) -> Unit)? = null) {
        val targets = targetAddresses(forceAll = false)
        if (targets.isEmpty()) {
            onDone?.invoke(false)
            return
        }
        val now = System.currentTimeMillis()
        targets.forEachIndexed { idx, addr ->
            val last = lastWriteMap[addr] ?: 0L
            if (now - last < 75L && gattPool.containsKey(addr)) return@forEachIndexed
            val order = prefs.getColorOrderFor(addr)
            val bytes = protocolFor(addr).colorBytes(Color.red(argb), Color.green(argb), Color.blue(argb), order)
            prefs.setOnFor(addr, true)
            if (addr == prefs.selectedAddress) {
                prefs.colorHex = argb
                prefs.activeModeId = "static"
            }
            sendToAddress(addr, bytes, if (idx == 0) onDone else null)
        }
    }

    fun sendBrightness(percent: Int, onDone: ((Boolean) -> Unit)? = null) {
        val targets = targetAddresses(forceAll = false)
        if (targets.isEmpty()) {
            onDone?.invoke(false)
            return
        }
        prefs.brightness = percent
        targets.forEachIndexed { idx, addr ->
            val bytes = protocolFor(addr).brightnessBytes(percent)
            sendToAddress(addr, bytes, if (idx == 0) onDone else null)
        }
    }

    fun sendEffect(code: Int, onDone: ((Boolean) -> Unit)? = null) {
        if (prefs.groupControlAll) {
            onDone?.invoke(false)
            return
        }
        val addr = prefs.selectedAddress ?: run { onDone?.invoke(false); return }
        val bytes = protocolFor(addr).effectBytes(code)
        if (bytes.isNotEmpty()) sendToAddress(addr, bytes, onDone) else onDone?.invoke(false)
    }

    fun sendSpeed(percent: Int, onDone: ((Boolean) -> Unit)? = null) {
        prefs.speed = percent
        val addr = prefs.selectedAddress ?: run { onDone?.invoke(false); return }
        val bytes = protocolFor(addr).speedBytes(percent)
        if (bytes.isNotEmpty()) sendToAddress(addr, bytes, onDone) else onDone?.invoke(true)
    }

    fun runColorCalibration() {
        val addr = prefs.selectedAddress ?: return
        val order = prefs.getColorOrderFor(addr)
        val proto = protocolFor(addr)
        listOf(Color.RED, Color.GREEN, Color.BLUE).forEachIndexed { idx, c ->
            handler.postDelayed({
                sendToAddress(addr, proto.colorBytes(Color.red(c), Color.green(c), Color.blue(c), order))
            }, idx * 750L)
        }
    }
}
