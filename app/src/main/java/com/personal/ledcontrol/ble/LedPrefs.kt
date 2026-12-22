package com.personal.ledcontrol.ble

import android.content.Context
import android.content.SharedPreferences

data class CustomAnimation(
    val id: String,
    val name: String,
    val style: String, // "fade" | "breath" | "flash"
    val colors: List<Int>,
    val stepMs: Int
)

class LedPrefs(context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("led_control_prefs", Context.MODE_PRIVATE)

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sp.unregisterOnSharedPreferenceChangeListener(listener)
    }

    var selectedAddress: String?
        get() = sp.getString("sel_addr", null)
        set(v) { sp.edit().putString("sel_addr", v).apply() }

    var selectedName: String
        get() = sp.getString("sel_name", "Комната") ?: "Комната"
        set(v) { sp.edit().putString("sel_name", v).apply() }

    var protocolId: String
        get() = sp.getString("protocol_id", LedProtocol.ELK_BLEDOB.id) ?: LedProtocol.ELK_BLEDOB.id
        set(v) { sp.edit().putString("protocol_id", v).apply() }

    var colorOrder: ColorOrder
        get() = runCatching {
            ColorOrder.valueOf(sp.getString("color_order", "RGB") ?: "RGB")
        }.getOrDefault(ColorOrder.RGB)
        set(v) { sp.edit().putString("color_order", v.name).apply() }

    var isOn: Boolean
        get() = sp.getBoolean("is_on", false)
        set(v) {
            val e = sp.edit().putBoolean("is_on", v)
            selectedAddress?.let { e.putBoolean("on_$it", v) }
            e.apply()
        }

    var brightness: Int
        get() = sp.getInt("brightness", 80).coerceIn(1, 100)
        set(v) {
            val c = v.coerceIn(1, 100)
            val e = sp.edit().putInt("brightness", c)
            selectedAddress?.let { e.putInt("bri_$it", c) }
            e.apply()
        }

    var colorHex: Int
        get() = sp.getInt("color_hex", 0xFFEAB08C.toInt())
        set(v) {
            val e = sp.edit().putInt("color_hex", v)
            selectedAddress?.let { e.putInt("col_$it", v) }
            e.apply()
        }

    var speed: Int
        get() = sp.getInt("speed", 65).coerceIn(0, 100)
        set(v) {
            val c = v.coerceIn(0, 100)
            val e = sp.edit().putInt("speed", c)
            selectedAddress?.let { e.putInt("spd_$it", c) }
            e.apply()
        }

    var activeModeId: String
        get() = sp.getString("active_mode", "static") ?: "static"
        set(v) {
            val e = sp.edit().putString("active_mode", v)
            selectedAddress?.let { e.putString("mode_$it", v) }
            e.apply()
        }

    // Per-device getters/setters for full state sync
    fun getCustomName(address: String): String? = sp.getString("cname_$address", null)

    fun setCustomName(address: String, name: String) {
        val clean = name.trim()
        val e = sp.edit()
        if (clean.isEmpty()) e.remove("cname_$address") else e.putString("cname_$address", clean)
        if (selectedAddress == address && clean.isNotEmpty()) e.putString("sel_name", clean)
        e.apply()
    }

    fun getDisplayName(address: String, rawBleName: String): String =
        getCustomName(address)?.takeIf { it.isNotBlank() } ?: rawBleName

    fun getRawName(address: String): String? = sp.getString("raw_name_$address", null)

    fun setRawName(address: String, rawBleName: String) {
        if (rawBleName.isNotBlank() && !rawBleName.startsWith("Без имени")) {
            sp.edit().putString("raw_name_$address", rawBleName).apply()
        }
    }

    fun getKnownAddresses(): Set<String> {
        val saved = sp.getStringSet("known_addrs", emptySet())?.toMutableSet() ?: mutableSetOf()
        selectedAddress?.let { saved.add(it) }
        return saved
    }

    fun addKnownAddress(address: String) {
        val set = sp.getStringSet("known_addrs", emptySet())?.toMutableSet() ?: mutableSetOf()
        if (set.add(address)) {
            sp.edit().putStringSet("known_addrs", set).apply()
        }
    }

    fun removeKnownAddress(address: String) {
        val set = sp.getStringSet("known_addrs", emptySet())?.toMutableSet() ?: mutableSetOf()
        set.remove(address)
        val grp = sp.getStringSet("group_addrs", null)?.toMutableSet()
        grp?.remove(address)
        val e = sp.edit().putStringSet("known_addrs", set)
        if (grp != null) e.putStringSet("group_addrs", grp)
        if (selectedAddress == address) {
            val next = set.firstOrNull()
            e.putString("sel_addr", next)
        }
        e.apply()
    }

    fun setOnFor(address: String, on: Boolean) {
        val e = sp.edit().putBoolean("on_$address", on)
        if (selectedAddress == address) e.putBoolean("is_on", on)
        e.apply()
    }

    fun setAllOn(on: Boolean) {
        val e = sp.edit().putBoolean("is_on", on)
        getKnownAddresses().forEach { e.putBoolean("on_$it", on) }
        e.apply()
    }

    fun isAnyOn(): Boolean {
        val addrs = getKnownAddresses()
        return if (addrs.isEmpty()) isOn else addrs.any { getOnFor(it) }
    }

    fun getGroupAddresses(): Set<String> {
        val known = getKnownAddresses()
        val saved = sp.getStringSet("group_addrs", null)
        return if (saved == null) known else saved.intersect(known).ifEmpty { known }
    }

    fun setGroupAddressChecked(address: String, checked: Boolean) {
        val cur = getGroupAddresses().toMutableSet()
        if (checked) cur.add(address) else cur.remove(address)
        sp.edit().putStringSet("group_addrs", cur).apply()
    }

    var schedEnabled: Boolean
        get() = sp.getBoolean("sched_enabled", false)
        set(v) { sp.edit().putBoolean("sched_enabled", v).apply() }

    var schedAll: Boolean
        get() = sp.getBoolean("sched_all", true)
        set(v) { sp.edit().putBoolean("sched_all", v).apply() }

    var schedOnHour: Int
        get() = sp.getInt("sched_on_h", 19).coerceIn(0, 23)
        set(v) { sp.edit().putInt("sched_on_h", v.coerceIn(0, 23)).apply() }

    var schedOnMin: Int
        get() = sp.getInt("sched_on_m", 0).coerceIn(0, 59)
        set(v) { sp.edit().putInt("sched_on_m", v.coerceIn(0, 59)).apply() }

    var schedOffHour: Int
        get() = sp.getInt("sched_off_h", 23).coerceIn(0, 23)
        set(v) { sp.edit().putInt("sched_off_h", v.coerceIn(0, 23)).apply() }

    var schedOffMin: Int
        get() = sp.getInt("sched_off_m", 30).coerceIn(0, 59)
        set(v) { sp.edit().putInt("sched_off_m", v.coerceIn(0, 59)).apply() }

    var schedDays: Set<Int>
        get() {
            val raw = sp.getString("sched_days", "1,2,3,4,5,6,7") ?: "1,2,3,4,5,6,7"
            return raw.split(",").mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet()
                .ifEmpty { setOf(1, 2, 3, 4, 5, 6, 7) }
        }
        set(v) { sp.edit().putString("sched_days", v.sorted().joinToString(",")).apply() }

    var groupControlAll: Boolean
        get() = sp.getBoolean("group_control_all", false)
        set(v) { sp.edit().putBoolean("group_control_all", v).apply() }

    var customAnimations: List<CustomAnimation>
        get() {
            val raw = sp.getString("custom_anims_v1", "").orEmpty()
            if (raw.isBlank()) return emptyList()
            return raw.split("\n").mapNotNull { line ->
                val parts = line.split("|")
                if (parts.size < 5) return@mapNotNull null
                val cols = parts[3].split(",").mapNotNull { it.toIntOrNull() }
                if (cols.isEmpty()) return@mapNotNull null
                CustomAnimation(
                    id = parts[0],
                    name = parts[1],
                    style = parts[2],
                    colors = cols,
                    stepMs = parts[4].toIntOrNull() ?: 220
                )
            }
        }
        set(list) {
            val encoded = list.joinToString("\n") { a ->
                val safeName = a.name.replace("|", " ").replace("\n", " ").trim().ifEmpty { "Своя" }
                "${a.id}|$safeName|${a.style}|${a.colors.joinToString(",")}|${a.stepMs}"
            }
            sp.edit().putString("custom_anims_v1", encoded).apply()
        }

    var favoriteColors: List<Int>
        get() {
            val defaults = listOf(
                0xFFFF0000.toInt(), // Pure Red
                0xFFFF4000.toInt(), // Rich Orange
                0xFFFFB000.toInt(), // Warm Yellow
                0xFF00FF00.toInt(), // Pure Green
                0xFF00FFFF.toInt(), // Pure Cyan
                0xFF0000FF.toInt(), // Pure Blue
                0xFF8000FF.toInt(), // Violet
                0xFFFF00FF.toInt(), // Magenta
                0xFFFF0080.toInt(), // Hot Pink
                0xFFFF7000.toInt(), // Amber
                0xFFFFD296.toInt(), // Warm White
                0xFFFFFFFF.toInt()  // Pure White
            )
            val raw = sp.getString("fav_colors_12_v2", null) ?: return defaults
            val parsed = raw.split(",").mapNotNull { it.trim().toIntOrNull() }
            return if (parsed.size == 12) parsed else defaults
        }
        set(v) {
            sp.edit().putString("fav_colors_12_v2", v.take(12).joinToString(",")).apply()
        }

    var panelOrder: List<String>
        get() {
            val raw = sp.getString("panel_order", "status,brightness,modes,colors") ?: "status,brightness,modes,colors"
            val parsed = raw.split(",").filter { it in listOf("status", "brightness", "modes", "colors") }
            val defaults = listOf("status", "brightness", "modes", "colors")
            return (parsed + defaults.filter { it !in parsed }).distinct()
        }
        set(v) {
            sp.edit().putString("panel_order", v.joinToString(",")).apply()
        }

    fun cycleToNextDevice(): String? {
        val addrs = getKnownAddresses().sorted()
        if (addrs.isEmpty()) return null
        if (addrs.size == 1) return addrs.first()
        val cur = selectedAddress
        val nextIdx = (addrs.indexOf(cur) + 1) % addrs.size
        val nextAddr = addrs[nextIdx]
        val raw = getRawName(nextAddr) ?: getCustomName(nextAddr) ?: "Лента"
        val proto = LedProtocol.byId(getProtocolFor(nextAddr) ?: LedProtocol.detectFromName(raw)?.id ?: LedProtocol.ELK_BLEDOB.id)
        activateDeviceState(nextAddr, raw, proto)
        return nextAddr
    }

    var lastWidgetTapMs: Long
        get() = sp.getLong("w_last_tap_ms", 0L)
        set(v) { sp.edit().putLong("w_last_tap_ms", v).apply() }

    var lastWidgetTapTarget: Boolean
        get() = sp.getBoolean("w_last_tap_target", true)
        set(v) { sp.edit().putBoolean("w_last_tap_target", v).apply() }

    fun getOnFor(address: String): Boolean = sp.getBoolean("on_$address", isOn)
    fun getBrightnessFor(address: String): Int = sp.getInt("bri_$address", brightness).coerceIn(1, 100)
    fun getColorFor(address: String): Int = sp.getInt("col_$address", colorHex)
    fun getSpeedFor(address: String): Int = sp.getInt("spd_$address", speed).coerceIn(0, 100)
    fun getModeFor(address: String): String = sp.getString("mode_$address", "static") ?: "static"

    fun getProtocolFor(address: String): String? = sp.getString("proto_$address", null)

    fun setProtocolFor(address: String, protoId: String, manual: Boolean) {
        sp.edit()
            .putString("proto_$address", protoId)
            .putBoolean("manual_proto_$address", manual)
            .apply()
    }

    fun isManualProtocol(address: String): Boolean = sp.getBoolean("manual_proto_$address", false)

    fun clearManualProtocol(address: String) {
        sp.edit().putBoolean("manual_proto_$address", false).apply()
    }

    fun getColorOrderFor(address: String): ColorOrder = runCatching {
        ColorOrder.valueOf(sp.getString("order_$address", "RGB") ?: "RGB")
    }.getOrDefault(ColorOrder.RGB)

    fun setColorOrderFor(address: String, order: ColorOrder) {
        sp.edit().putString("order_$address", order.name).apply()
    }

    /** Load all saved state for the specified device into active global keys. */
    fun activateDeviceState(address: String, rawBleName: String, defaultProto: LedProtocol) {
        val savedProto = getProtocolFor(address)
        val proto = if (savedProto != null && isManualProtocol(address)) {
            LedProtocol.byId(savedProto)
        } else {
            defaultProto
        }
        val order = getColorOrderFor(address)
        val disp = getDisplayName(address, rawBleName)
        val known = getKnownAddresses().toMutableSet().apply { add(address) }
        val e = sp.edit()
            .putStringSet("known_addrs", known)
            .putString("sel_addr", address)
        if (rawBleName.isNotBlank() && !rawBleName.startsWith("Без имени")) {
            e.putString("raw_name_$address", rawBleName)
        }
        e
            .putString("sel_name", disp)
            .putString("protocol_id", proto.id)
            .putString("proto_$address", proto.id)
            .putBoolean("is_async", proto.supportsAsyncEffects)
            .putString("color_order", order.name)
            .putBoolean("is_on", getOnFor(address))
            .putInt("brightness", getBrightnessFor(address))
            .putInt("color_hex", getColorFor(address))
            .putInt("speed", getSpeedFor(address))
            .putString("active_mode", getModeFor(address))
            .apply()
    }

    var autoConnect: Boolean
        get() = sp.getBoolean("auto_connect", true)
        set(v) { sp.edit().putBoolean("auto_connect", v).apply() }

    var isAsync: Boolean
        get() = sp.getBoolean("is_async", false)
        set(v) { sp.edit().putBoolean("is_async", v).apply() }

    var useDynamicColor: Boolean
        get() = sp.getBoolean("use_dynamic", true)
        set(v) { sp.edit().putBoolean("use_dynamic", v).apply() }

    var bgEffect: String
        get() = sp.getString("bg_effect", "none") ?: "none"
        set(v) { sp.edit().putString("bg_effect", v).apply() }

    var widgetStyle: String
        get() = sp.getString("w_style", "dark") ?: "dark" // dark | glass | clear
        set(v) { sp.edit().putString("w_style", v).apply() }

    var widgetShowColor: Boolean
        get() = sp.getBoolean("w_show_color", true)
        set(v) { sp.edit().putBoolean("w_show_color", v).apply() }

    var widgetShowFavMode: Boolean
        get() = sp.getBoolean("w_show_fav", false)
        set(v) { sp.edit().putBoolean("w_show_fav", v).apply() }

    var widgetShowSub: Boolean
        get() = sp.getBoolean("w_show_sub", true)
        set(v) { sp.edit().putBoolean("w_show_sub", v).apply() }

    var widgetFavModeCode: Int
        get() {
            val addr = selectedAddress
            return if (addr != null && sp.contains("w_fav_code_$addr")) sp.getInt("w_fav_code_$addr", 0x8A)
            else sp.getInt("w_fav_code", 0x8A)
        }
        set(v) {
            val e = sp.edit().putInt("w_fav_code", v)
            selectedAddress?.let { e.putInt("w_fav_code_$it", v) }
            e.apply()
        }

    var widgetFavModeName: String
        get() {
            val addr = selectedAddress
            return if (addr != null && sp.contains("w_fav_name_$addr")) {
                sp.getString("w_fav_name_$addr", "Перелив") ?: "Перелив"
            } else {
                sp.getString("w_fav_name", "Перелив") ?: "Перелив"
            }
        }
        set(v) {
            val e = sp.edit().putString("w_fav_name", v)
            selectedAddress?.let { e.putString("w_fav_name_$it", v) }
            e.apply()
        }

    var widgetFavModeId: String
        get() {
            val addr = selectedAddress
            return if (addr != null && sp.contains("w_fav_id_$addr")) {
                sp.getString("w_fav_id_$addr", "cross7") ?: "cross7"
            } else {
                sp.getString("w_fav_id", "cross7") ?: "cross7"
            }
        }
        set(v) {
            val e = sp.edit().putString("w_fav_id", v)
            selectedAddress?.let { e.putString("w_fav_id_$it", v) }
            e.apply()
        }
}
