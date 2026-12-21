package com.personal.ledcontrol.ble

import java.util.UUID

enum class ColorOrder(val label: String) {
    RGB("RGB"), GRB("GRB"), RBG("RBG"), BRG("BRG"), GBR("GBR"), BGR("BGR");

    fun reorder(r: Int, g: Int, b: Int): Triple<Int, Int, Int> = when (this) {
        RGB -> Triple(r, g, b)
        GRB -> Triple(g, r, b)
        RBG -> Triple(r, b, g)
        BRG -> Triple(b, r, g)
        GBR -> Triple(g, b, r)
        BGR -> Triple(b, g, r)
    }
}

data class LedEffect(
    val id: String,
    val title: String,
    val category: String,
    val code: Int,
    val previewColors: List<Long>,
    val asyncOnly: Boolean = false
)

enum class LedProtocol(
    val id: String,
    val title: String,
    val serviceUuid: UUID,
    val charUuid: UUID,
    val supportsAsyncEffects: Boolean,
    val supportsEffects: Boolean = true,
    val supportsSpeed: Boolean = true
) {
    ELK_BLEDOB(
        id = "bledob",
        title = "ELK-BLEDDM / DOB",
        serviceUuid = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
        charUuid = UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb"),
        supportsAsyncEffects = false
    ),
    MELK(
        id = "melk",
        title = "MELK-OA (Гирлянда)",
        serviceUuid = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
        charUuid = UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb"),
        supportsAsyncEffects = true
    ),
    ELK_BLEDOM(
        id = "elk",
        title = "ELK-BLEDOM",
        serviceUuid = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
        charUuid = UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb"),
        supportsAsyncEffects = false
    ),
    DUOCO(
        id = "duoco",
        title = "DuoCo Strip",
        serviceUuid = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb"),
        charUuid = UUID.fromString("0000fff3-0000-1000-8000-00805f9b34fb"),
        supportsAsyncEffects = true
    ),
    TRIONES(
        id = "triones",
        title = "Triones / Happy",
        serviceUuid = UUID.fromString("0000ffd5-0000-1000-8000-00805f9b34fb"),
        charUuid = UUID.fromString("0000ffd9-0000-1000-8000-00805f9b34fb"),
        supportsAsyncEffects = false,
        supportsEffects = false,
        supportsSpeed = false
    ),
    MAGIC_HOME(
        id = "magichome",
        title = "Magic Home / LEDnet",
        serviceUuid = UUID.fromString("0000ffe5-0000-1000-8000-00805f9b34fb"),
        charUuid = UUID.fromString("0000ffe9-0000-1000-8000-00805f9b34fb"),
        supportsAsyncEffects = false,
        supportsEffects = false,
        supportsSpeed = false
    ),
    BJ_LED(
        id = "bj_led",
        title = "BJ_LED / iDeal",
        serviceUuid = UUID.fromString("0000ee00-0000-1000-8000-00805f9b34fb"),
        charUuid = UUID.fromString("0000ee01-0000-1000-8000-00805f9b34fb"),
        supportsAsyncEffects = true,
        supportsEffects = false,
        supportsSpeed = false
    ),
    SP110E(
        id = "sp110e",
        title = "SP110E / SP105E",
        serviceUuid = UUID.fromString("0000ffe0-0000-1000-8000-00805f9b34fb"),
        charUuid = UUID.fromString("0000ffe1-0000-1000-8000-00805f9b34fb"),
        supportsAsyncEffects = true,
        supportsEffects = true,
        supportsSpeed = true
    );

    fun powerBytes(on: Boolean): ByteArray = when (this) {
        ELK_BLEDOB, MELK -> if (on) {
            byteArrayOf(0x7E, 0x07, 0x04, 0xFF.toByte(), 0x00, 0x01, 0x02, 0x01, 0xEF.toByte())
        } else {
            byteArrayOf(0x7E, 0x07, 0x04, 0x00, 0x00, 0x00, 0x02, 0x01, 0xEF.toByte())
        }
        ELK_BLEDOM -> byteArrayOf(0x7E, 0x00, 0x04, if (on) 0xF0.toByte() else 0x00, 0x00, if (on) 0x01 else 0x00, 0xFF.toByte(), 0x00, 0xEF.toByte())
        DUOCO -> byteArrayOf(0x7E, 0x04, 0x04, if (on) 0x01 else 0x00, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte())
        TRIONES -> byteArrayOf(0xCC.toByte(), if (on) 0x23 else 0x24, 0x33)
        MAGIC_HOME -> byteArrayOf(0x71, if (on) 0x23 else 0x24, 0x0F, if (on) 0xA3.toByte() else 0xA4.toByte())
        BJ_LED -> byteArrayOf(0x69, 0x96.toByte(), 0x02, 0x01, if (on) 0x01 else 0x00)
        SP110E -> if (on) {
            byteArrayOf(0xFA.toByte(), 0x0E, 0xC7.toByte(), 0xAA.toByte())
        } else {
            byteArrayOf(0xB0.toByte(), 0x4F, 0xC2.toByte(), 0xAB.toByte())
        }
    }

    fun colorBytes(r: Int, g: Int, b: Int, order: ColorOrder): ByteArray {
        val (c1, c2, c3) = order.reorder(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
        return when (this) {
            ELK_BLEDOB, MELK -> byteArrayOf(0x7E, 0x07, 0x05, 0x03, c1.toByte(), c2.toByte(), c3.toByte(), 0x10, 0xEF.toByte())
            ELK_BLEDOM, DUOCO -> byteArrayOf(0x7E, 0x00, 0x05, 0x03, c1.toByte(), c2.toByte(), c3.toByte(), 0x00, 0xEF.toByte())
            TRIONES -> byteArrayOf(0x56, c1.toByte(), c2.toByte(), c3.toByte(), 0x00, 0xF0.toByte(), 0xAA.toByte())
            MAGIC_HOME -> {
                val sum = (0x31 + c1 + c2 + c3 + 0x00 + 0xF0 + 0x0F) and 0xFF
                byteArrayOf(0x31, c1.toByte(), c2.toByte(), c3.toByte(), 0x00, 0xF0.toByte(), 0x0F, sum.toByte())
            }
            BJ_LED -> byteArrayOf(0x69, 0x96.toByte(), 0x05, 0x02, c1.toByte(), c2.toByte(), c3.toByte())
            SP110E -> byteArrayOf(c1.toByte(), c2.toByte(), c3.toByte(), 0x1E)
        }
    }

    fun brightnessBytes(percent: Int): ByteArray {
        val p = percent.coerceIn(1, 100)
        return when (this) {
            ELK_BLEDOB, MELK -> byteArrayOf(0x7E, 0x04, 0x01, p.toByte(), 0x01, 0xFF.toByte(), 0x02, 0x01, 0xEF.toByte())
            ELK_BLEDOM, DUOCO -> byteArrayOf(0x7E, 0x00, 0x01, p.toByte(), 0x00, 0x00, 0x00, 0x00, 0xEF.toByte())
            SP110E -> {
                val v = (p * 255) / 100
                byteArrayOf(v.toByte(), 0xED.toByte(), 0x29, 0x2A)
            }
            TRIONES, MAGIC_HOME, BJ_LED -> {
                val v = (p * 255) / 100
                colorBytes(v, v, v, ColorOrder.RGB)
            }
        }
    }

    // Verified from Lotus Lamp X MELK-OA10 protocol docs: 7E 04 02 <0..100> FF FF FF 00 EF
    fun speedBytes(percent: Int): ByteArray {
        val s = percent.coerceIn(0, 100)
        return when (this) {
            MELK -> byteArrayOf(0x7E, 0x04, 0x02, s.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte())
            ELK_BLEDOB -> byteArrayOf(0x7E, 0x07, 0x02, s.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte())
            ELK_BLEDOM, DUOCO -> byteArrayOf(0x7E, 0x00, 0x02, s.toByte(), 0x00, 0x00, 0x00, 0x00, 0xEF.toByte())
            SP110E -> {
                val v = (s * 255) / 100
                byteArrayOf(v.toByte(), 0x10, 0x34, 0x03)
            }
            else -> byteArrayOf()
        }
    }

    fun effectBytes(code: Int): ByteArray = when (this) {
        MELK -> byteArrayOf(0x7E, 0x07, 0x03, code.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte())
        ELK_BLEDOB -> byteArrayOf(0x7E, 0x07, 0x03, code.toByte(), 0x03, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte())
        ELK_BLEDOM, DUOCO -> byteArrayOf(0x7E, 0x00, 0x03, code.toByte(), 0x03, 0x00, 0x00, 0x00, 0xEF.toByte())
        SP110E -> byteArrayOf(code.coerceIn(1, 200).toByte(), 0x09, 0xFA.toByte(), 0x2C)
        else -> byteArrayOf()
    }

    fun basicEffects(): List<LedEffect> = when (this) {
        MELK -> listOf(
            LedEffect("melk_auto", "Авто-микс", "Гирлянда", 0x00, listOf(0xFFFF7B54, 0xFFB388FF, 0xFF6EE7B7, 0xFF7DD3FC), asyncOnly = true),
            LedEffect("melk_cyan_rainbow", "Голубой + радуга", "Гирлянда", 0x8A, listOf(0xFF64D2FF, 0xFFFF453A, 0xFFFFD60A, 0xFF32D74B, 0xFFBF5AF2), asyncOnly = true),
            LedEffect("melk_wrw_flow", "Волна Б-К-Б", "Гирлянда", 0x8F, listOf(0xFFF5F5F5, 0xFFFF3B30, 0xFFF5F5F5), asyncOnly = true)
        )
        SP110E -> listOf(
            LedEffect("sp_flow", "Перелив", "Плавные", 1, listOf(0xFFFF453A, 0xFFFF9F0A, 0xFF32D74B, 0xFF64D2FF, 0xFFBF5AF2)),
            LedEffect("sp_breath", "Дыхание", "Дыхание", 4, listOf(0xFF441111, 0xFFFF3B30, 0xFF441111)),
            LedEffect("sp_flash", "Мерцание", "Мерцание", 12, listOf(0xFFFFD60A, 0xFF1A1A1A, 0xFF64D2FF, 0xFF1A1A1A))
        )
        else -> listOf(
            LedEffect("cross7", "Перелив", "Плавные", 0x8A, listOf(0xFFFF453A, 0xFFFF9F0A, 0xFF32D74B, 0xFF64D2FF, 0xFFBF5AF2)),
            LedEffect("breath_r", "Дыхание", "Дыхание", 0x8B, listOf(0xFF441111, 0xFFFF3B30, 0xFF441111)),
            LedEffect("strobe7", "Мерцание", "Мерцание", 0x95, listOf(0xFFFFD60A, 0xFF1A1A1A, 0xFF64D2FF, 0xFF1A1A1A))
        )
    }

    fun availableEffects(): List<LedEffect> {
        if (!supportsEffects) return emptyList()
        if (this == MELK) {
            val verified = listOf(
                // Verified multi-pixel & flowing modes -> pinned at top under "Асинхронные"
                LedEffect("melk_cyan_rainbow", "Голубой + радуга", "Асинхронные", 0x8A, listOf(0xFF64D2FF, 0xFFFF453A, 0xFFFFD60A, 0xFF32D74B, 0xFFBF5AF2), asyncOnly = true),
                LedEffect("melk_purple_rainbow", "Фиолет. + радуга", "Асинхронные", 0x8B, listOf(0xFFBF5AF2, 0xFFFF453A, 0xFFFFD60A, 0xFF32D74B, 0xFF64D2FF), asyncOnly = true),
                LedEffect("melk_white_confetti", "Белый + радуга", "Асинхронные", 0x8D, listOf(0xFFF5F5F5, 0xFFFF453A, 0xFF32D74B, 0xFF0A84FF), asyncOnly = true),
                LedEffect("melk_wrw_flow", "Волна Б-К-Б", "Асинхронные", 0x8F, listOf(0xFFF5F5F5, 0xFFFF3B30, 0xFFF5F5F5), asyncOnly = true),
                LedEffect("melk_rwr_flow", "Волна К-Б-К", "Асинхронные", 0x9D, listOf(0xFFFF3B30, 0xFFF5F5F5, 0xFFFF3B30), asyncOnly = true),
                LedEffect("melk_green_white", "Зелёный + белые", "Асинхронные", 0x91, listOf(0xFF34C759, 0xFFF5F5F5, 0xFF1F7A38), asyncOnly = true),
                LedEffect("melk_blue_white", "Синий + белые", "Асинхронные", 0x93, listOf(0xFF0A84FF, 0xFFF5F5F5, 0xFF0A478A), asyncOnly = true),
                LedEffect("melk_cyan_white", "Голубой + белые", "Асинхронные", 0x98, listOf(0xFF64D2FF, 0xFFF5F5F5, 0xFF1F87A8), asyncOnly = true),
                LedEffect("melk_auto", "Авто-микс", "Авто", 0x00, listOf(0xFFFF7B54, 0xFFB388FF, 0xFF6EE7B7, 0xFF7DD3FC), asyncOnly = true)
            )
            val all213 = (0..212).map { code ->
                val (cat, prefix, preview) = when (code) {
                    in 0..2, in 77..88, in 181..212 -> Triple("Базовые (47)", "Базовый", listOf(0xFFFF7B54, 0xFFB388FF, 0xFF7DD3FC))
                    in 3..22 -> Triple("Переходы (20)", "Переход", listOf(0xFFF5F5F5, 0xFFFFB570, 0xFF2D251F))
                    in 23..38 -> Triple("Кометы (16)", "Комета", listOf(0xFF1F1F2E, 0xFF64D2FF, 0xFFF5F5F5))
                    in 39..56 -> Triple("Вода (18)", "Вода", listOf(0xFF0A478A, 0xFF64D2FF, 0xFF6EE7B7))
                    in 57..76 -> Triple("Шторка (20)", "Шторка", listOf(0xFFBF5AF2, 0xFFFF6B8B, 0xFFBF5AF2))
                    in 143..166 -> Triple("Поток (24)", "Поток", listOf(0xFFF5F5F5, 0xFFFF3B30, 0xFFF5F5F5))
                    in 89..142, in 167..180 -> if (code % 2 == 1) {
                        Triple("Бег вперёд (34)", "Бег →", listOf(0xFF34C759, 0xFFFFD60A, 0xFFFF453A, 0xFF0A84FF))
                    } else {
                        Triple("Бег назад (34)", "Бег ←", listOf(0xFF0A84FF, 0xFFBF5AF2, 0xFFFF453A, 0xFFFFD60A))
                    }
                    else -> Triple("Базовые (47)", "Режим", listOf(0xFFFF7B54, 0xFFB388FF, 0xFF7DD3FC))
                }
                LedEffect("melk_c$code", "$prefix #$code", cat, code, preview, asyncOnly = true)
            }
            return verified + all213
        }
        if (this == SP110E) {
            return listOf(
                LedEffect("sp_1", "Поток 1", "Плавные", 1, listOf(0xFFFF3B30, 0xFF34C759, 0xFF0A84FF)),
                LedEffect("sp_2", "Поток 2", "Плавные", 2, listOf(0xFFFF453A, 0xFFFF9F0A, 0xFF32D74B, 0xFF64D2FF, 0xFFBF5AF2)),
                LedEffect("sp_3", "Радуга", "Асинхронные", 3, listOf(0xFFFF3B30, 0xFFFF9F0A, 0xFFFFD60A, 0xFF34C759, 0xFF64D2FF, 0xFFBF5AF2), asyncOnly = true),
                LedEffect("sp_4", "Дыхание", "Дыхание", 4, listOf(0xFF441111, 0xFFFF3B30, 0xFF441111)),
                LedEffect("sp_7", "Волна", "Асинхронные", 7, listOf(0xFF64D2FF, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF375F), asyncOnly = true),
                LedEffect("sp_12", "Мерцание", "Мерцание", 12, listOf(0xFFFFD60A, 0xFF1A1A1A, 0xFF64D2FF, 0xFF1A1A1A)),
                LedEffect("sp_20", "Бегущие огни", "Асинхронные", 20, listOf(0xFFF5F5F5, 0xFFFF3B30, 0xFFF5F5F5), asyncOnly = true),
                LedEffect("sp_35", "Метеор", "Асинхронные", 35, listOf(0xFF64D2FF, 0xFF0A84FF, 0xFF1A1A1A), asyncOnly = true)
            )
        }
        val base = listOf(
            LedEffect("jump3", "Прыжок 3", "Плавные", 0x87, listOf(0xFFFF3B30, 0xFF34C759, 0xFF0A84FF)),
            LedEffect("jump7", "Прыжок 7", "Плавные", 0x88, listOf(0xFFFF3B30, 0xFFFF9F0A, 0xFFFFD60A, 0xFF34C759, 0xFF0A84FF, 0xFFBF5AF2)),
            LedEffect("cross3", "Перелив 3", "Плавные", 0x89, listOf(0xFFFF3B30, 0xFF34C759, 0xFF0A84FF)),
            LedEffect("cross7", "Перелив 7", "Плавные", 0x8A, listOf(0xFFFF453A, 0xFFFF9F0A, 0xFF32D74B, 0xFF64D2FF, 0xFFBF5AF2)),
            LedEffect("rg_fade", "Красн.–Зел.", "Плавные", 0x92, listOf(0xFFFF3B30, 0xFF34C759)),
            LedEffect("rb_fade", "Красн.–Син.", "Плавные", 0x93, listOf(0xFFFF3B30, 0xFF0A84FF)),
            LedEffect("gb_fade", "Син.–Зел.", "Плавные", 0x94, listOf(0xFF34C759, 0xFF0A84FF)),

            LedEffect("breath_r", "Красный", "Дыхание", 0x8B, listOf(0xFF441111, 0xFFFF3B30, 0xFF441111)),
            LedEffect("breath_g", "Зелёный", "Дыхание", 0x8C, listOf(0xFF11381B, 0xFF34C759, 0xFF11381B)),
            LedEffect("breath_b", "Синий", "Дыхание", 0x8D, listOf(0xFF0E2244, 0xFF0A84FF, 0xFF0E2244)),
            LedEffect("breath_y", "Жёлтый", "Дыхание", 0x8E, listOf(0xFF44360E, 0xFFFFD60A, 0xFF44360E)),
            LedEffect("breath_c", "Голубой", "Дыхание", 0x8F, listOf(0xFF0E3844, 0xFF64D2FF, 0xFF0E3844)),
            LedEffect("breath_p", "Фиолет.", "Дыхание", 0x90, listOf(0xFF321844, 0xFFBF5AF2, 0xFF321844)),
            LedEffect("breath_w", "Белый", "Дыхание", 0x91, listOf(0xFF3A3A3A, 0xFFF5F5F5, 0xFF3A3A3A)),

            LedEffect("strobe7", "7 цветов", "Мерцание", 0x95, listOf(0xFFFFD60A, 0xFF1A1A1A, 0xFF64D2FF, 0xFF1A1A1A)),
            LedEffect("strobe_r", "Красный", "Мерцание", 0x96, listOf(0xFFFF3B30, 0xFF1A1A1A, 0xFFFF3B30)),
            LedEffect("strobe_g", "Зелёный", "Мерцание", 0x97, listOf(0xFF34C759, 0xFF1A1A1A, 0xFF34C759)),
            LedEffect("strobe_b", "Синий", "Мерцание", 0x98, listOf(0xFF0A84FF, 0xFF1A1A1A, 0xFF0A84FF)),
            LedEffect("strobe_y", "Жёлтый", "Мерцание", 0x99, listOf(0xFFFFD60A, 0xFF1A1A1A, 0xFFFFD60A)),
            LedEffect("strobe_c", "Голубой", "Мерцание", 0x9A, listOf(0xFF64D2FF, 0xFF1A1A1A, 0xFF64D2FF)),
            LedEffect("strobe_p", "Фиолет.", "Мерцание", 0x9B, listOf(0xFFBF5AF2, 0xFF1A1A1A, 0xFFBF5AF2)),
            LedEffect("strobe_w", "Белый", "Мерцание", 0x9C, listOf(0xFFF5F5F5, 0xFF1A1A1A, 0xFFF5F5F5))
        )
        val asyncExtras = listOf(
            LedEffect("melk_run_back", "Бегущий 7", "Асинхронные", 0x8A, listOf(0xFF64D2FF, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF375F), asyncOnly = true),
            LedEffect("melk_wrw_flow", "Волна Б-К-Б", "Асинхронные", 0x8F, listOf(0xFFF5F5F5, 0xFFFF3B30, 0xFFF5F5F5), asyncOnly = true),
            LedEffect("melk_rainbow", "Радуга-поток", "Асинхронные", 0x98, listOf(0xFFFF3B30, 0xFFFF9F0A, 0xFFFFD60A, 0xFF34C759, 0xFF64D2FF, 0xFFBF5AF2), asyncOnly = true),
            LedEffect("melk_auto", "Авто-микс", "Асинхронные", 0x00, listOf(0xFFFF7B54, 0xFFB388FF, 0xFF6EE7B7, 0xFF7DD3FC), asyncOnly = true)
        )
        return if (supportsAsyncEffects) base + asyncExtras else base
    }

    companion object {
        fun byId(id: String): LedProtocol = entries.firstOrNull { it.id == id } ?: ELK_BLEDOB

        /** Match common Chinese BLE LED controller names. */
        fun detectFromName(name: String?): LedProtocol? {
            val n = name?.uppercase().orEmpty()
            return when {
                "MELK" in n -> MELK
                "BLEDDM" in n || "BLEDOB" in n || "ELK-BLE" in n -> ELK_BLEDOB
                "BLEDOM" in n -> ELK_BLEDOM
                "DUOCO" in n || "LOTUS" in n || "ISTRIP" in n || "KS03" in n || "KS01" in n || "KEEPSMILE" in n -> DUOCO
                "TRIONES" in n || "QHM" in n || "BRG" in n || "LEDBLE" in n || "HAPPY" in n -> TRIONES
                "LEDNET" in n || "AK001" in n || "ZENGGE" in n || "MAGIC" in n || "FLUX" in n -> MAGIC_HOME
                "BJ_LED" in n || n.startsWith("BJ_") || "IDEAL" in n -> BJ_LED
                "SP110" in n || "SP105" in n || "SP108" in n || "SP601" in n || "SP611" in n || "SP621" in n || "HUE" in n -> SP110E
                else -> null
            }
        }

        /** Auto-detect protocol using device name first, then discovered GATT UUIDs. */
        fun detectFromGatt(name: String?, serviceUuids: List<String>, charUuids: List<String>): LedProtocol {
            val byName = detectFromName(name)
            val svc = serviceUuids.map { it.lowercase() }
            val chr = charUuids.map { it.lowercase() }

            if (byName != null) return byName

            return when {
                chr.any { it.startsWith("0000ee01") } || svc.any { it.startsWith("0000ee00") } -> BJ_LED
                chr.any { it.startsWith("0000ffd9") } || svc.any { it.startsWith("0000ffd5") } -> TRIONES
                chr.any { it.startsWith("0000ffe9") } || svc.any { it.startsWith("0000ffe5") } -> MAGIC_HOME
                chr.any { it.startsWith("0000ffe1") } || svc.any { it.startsWith("0000ffe0") } -> SP110E
                chr.any { it.startsWith("0000fff3") } || svc.any { it.startsWith("0000fff0") } -> ELK_BLEDOB
                else -> ELK_BLEDOB
            }
        }
    }
}
