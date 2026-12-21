package com.personal.ledcontrol.ble

import android.content.Context
import android.content.SharedPreferences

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
        sp.edit()
            .putString("sel_addr", address)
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
