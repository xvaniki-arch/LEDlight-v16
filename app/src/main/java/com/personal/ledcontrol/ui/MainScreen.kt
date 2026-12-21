package com.personal.ledcontrol.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.content.SharedPreferences
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.ledcontrol.ble.*
import kotlinx.coroutines.delay

private val PRESET_COLORS = listOf(
    "Тёплый" to 0xFFFFB570.toInt(),
    "Закат" to 0xFFFF7B54.toInt(),
    "Неон" to 0xFFB388FF.toInt(),
    "Лёд" to 0xFF7DD3FC.toInt(),
    "Мята" to 0xFF6EE7B7.toInt(),
    "Вишня" to 0xFFFF6B8B.toInt()
)

private val BG_EFFECTS = listOf(
    "none" to "Выкл",
    "embers" to "Угольки",
    "snow" to "Снег",
    "rain" to "Дождь",
    "constellation" to "Созвездия"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    ble: BleManager,
    prefs: LedPrefs,
    btEnabled: Boolean,
    syncTick: Int = 0,
    onRequestBtEnable: () -> Unit,
    onStateChanged: () -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit
) {
    var tab by remember { mutableStateOf(0) }
    var isOn by remember { mutableStateOf(prefs.isOn) }
    var brightness by remember { mutableStateOf(prefs.brightness) }
    var colorHex by remember { mutableStateOf(prefs.colorHex) }
    var selectedName by remember { mutableStateOf(prefs.selectedName) }
    var mode by remember { mutableStateOf(prefs.activeModeId) }
    var autoConnect by remember { mutableStateOf(prefs.autoConnect) }
    var colorOrder by remember { mutableStateOf(prefs.colorOrder) }
    var isAsync by remember { mutableStateOf(prefs.isAsync) }
    var useDynamic by remember { mutableStateOf(prefs.useDynamicColor) }
    var bgEffect by remember { mutableStateOf(prefs.bgEffect) }
    var activeProtoId by remember { mutableStateOf(prefs.protocolId) }
    var showAllBle by remember { mutableStateOf(false) }
    var paletteSubTab by remember { mutableStateOf(0) } // 0=Цвет, 1=Режимы
    var speed by remember { mutableStateOf(prefs.speed) }
    var renameTarget by remember { mutableStateOf<DiscoveredDevice?>(null) }
    var renameText by remember { mutableStateOf("") }
    var panelOrder by remember { mutableStateOf(prefs.panelOrder) }
    var editPanelOrder by remember { mutableStateOf(false) }
    var groupAll by remember { mutableStateOf(prefs.groupControlAll) }
    var favColors by remember { mutableStateOf(prefs.favoriteColors) }

    fun movePanelItem(index: Int, delta: Int) {
        val target = index + delta
        if (target !in panelOrder.indices) return
        val copy = panelOrder.toMutableList()
        val item = copy.removeAt(index)
        copy.add(target, item)
        panelOrder = copy
        prefs.panelOrder = copy
    }

    fun syncFromPrefs() {
        isOn = prefs.isOn
        brightness = prefs.brightness
        colorHex = prefs.colorHex
        speed = prefs.speed
        mode = prefs.activeModeId
        selectedName = prefs.selectedName
        activeProtoId = prefs.protocolId
        isAsync = prefs.isAsync
        colorOrder = prefs.colorOrder
        panelOrder = prefs.panelOrder
        groupAll = prefs.groupControlAll
        favColors = prefs.favoriteColors
    }

    LaunchedEffect(syncTick) {
        syncFromPrefs()
        ble.loadSavedDevices()
    }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            syncFromPrefs()
        }
        prefs.registerListener(listener)
        onDispose { prefs.unregisterListener(listener) }
    }

    LaunchedEffect(ble) {
        ble.onProtocolDetected = { detected ->
            activeProtoId = detected.id
            isAsync = detected.supportsAsyncEffects
        }
    }

    // Subtle in-app pill message
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeKey by remember { mutableStateOf(0) }

    fun showNotice(msg: String) {
        notice = msg
        noticeKey++
    }

    LaunchedEffect(noticeKey) {
        if (notice != null) {
            delay(2800)
            notice = null
        }
    }

    fun requireStripAndRun(action: () -> Unit) {
        if (prefs.selectedAddress == null) {
            showNotice("Сначала подключи ленту во вкладке «Ленты»")
            return
        }
        if (!btEnabled) {
            showNotice("Включи Bluetooth для управления")
            onRequestBtEnable()
            return
        }
        action()
    }

    val connected by ble.connected.collectAsState()
    val scanning by ble.scanning.collectAsState()
    val scanStatus by ble.scanStatus.collectAsState()
    val devices by ble.devices.collectAsState()

    val cs = MaterialTheme.colorScheme
    val titles = listOf("Панель", "Палитра", "Ленты", "Настройки")
    val gradientAlpha by animateFloatAsState(
        targetValue = if (isOn) 0.30f else 0f,
        animationSpec = tween(420),
        label = "statusGrad"
    )
    val lineAlpha by animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = tween(320),
        label = "statusLine"
    )

    Box(modifier = Modifier.fillMaxSize().background(cs.background)) {
        // Minimalist optional ambient background effect
        AmbientBackgroundEffect(
            effect = bgEffect,
            accentColor = cs.primary,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(titles[tab], fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = cs.onBackground)
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(cs.surface.copy(alpha = 0.9f))
                            .border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(7.dp).clip(CircleShape)
                                .background(if (connected || (btEnabled && prefs.selectedAddress != null)) Color(0xFF4ADE80) else cs.onSurfaceVariant)
                        )
                        Text(
                            if (!btEnabled) "BT выкл" else if (prefs.selectedAddress == null) "Не выбрана" else "Готова",
                            fontSize = 11.sp,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                if (!btEnabled) {
                    TextButton(onClick = onRequestBtEnable) {
                        Text("Включить BT", fontSize = 12.sp)
                    }
                }
            }

            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    (fadeIn(tween(160)) + slideInVertically(tween(180)) { it / 28 })
                        .togetherWith(fadeOut(tween(60)))
                },
                label = "tabTransition",
                modifier = Modifier.weight(1f)
            ) { currentTab ->
                when (currentTab) {
                    0 -> Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 96.dp)
                    ) {
                        if (editPanelOrder) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Перестановка карточек", fontSize = 12.sp, color = cs.primary, fontWeight = FontWeight.Medium)
                                TextButton(onClick = { editPanelOrder = false }) {
                                    Text("Готово", fontSize = 12.sp, color = cs.primary)
                                }
                            }
                        }

                        panelOrder.forEachIndexed { idx, cardKey ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {},
                                        onLongClick = { editPanelOrder = true }
                                    )
                            ) {
                                when (cardKey) {
                                    "status" -> {

                        // Compact Status card with smooth gradient (animated when effect is active, no hard bottom bar!)
                        val activeEff = remember(activeProtoId, mode) {
                            if (mode == "static") null
                            else LedProtocol.byId(activeProtoId).availableEffects().firstOrNull { it.id == mode }
                        }
                        val effTransition = rememberInfiniteTransition(label = "effGlow")
                        val effPhase by effTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
                            label = "effPhase"
                        )
                        val glowColor = if (activeEff != null && activeEff.previewColors.size >= 2) {
                            val list = activeEff.previewColors
                            val scaled = effPhase * list.size
                            val idx = scaled.toInt() % list.size
                            val nextIdx = (idx + 1) % list.size
                            val frac = scaled - scaled.toInt()
                            lerp(Color(list[idx]), Color(list[nextIdx]), frac)
                        } else {
                            Color(colorHex)
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(5.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.28f), spotColor = Color.Black.copy(alpha = 0.28f))
                                .clip(RoundedCornerShape(26.dp))
                                .background(cs.surface.copy(alpha = 0.94f))
                                .border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp))
                        ) {
                            // Smooth dissolving vertical gradient from bottom edge upward (melts gently into card)
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colorStops = arrayOf(
                                                0.0f to Color.Transparent,
                                                0.35f to glowColor.copy(alpha = gradientAlpha * 0.08f),
                                                0.68f to glowColor.copy(alpha = gradientAlpha * 0.24f),
                                                0.88f to glowColor.copy(alpha = gradientAlpha * 0.48f),
                                                1.0f to glowColor.copy(alpha = gradientAlpha * 0.72f)
                                            )
                                        )
                                    )
                            )

                            // Soft translucent rotating shape behind button
                            SoftBackdropShape(
                                isOn = isOn,
                                color = if (isOn) glowColor else cs.primary,
                                modifier = Modifier
                                    .size(168.dp)
                                    .align(Alignment.CenterEnd)
                                    .offset(x = 34.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Статус", fontSize = 11.sp, color = cs.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Text(selectedName, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                    Spacer(Modifier.height(2.dp))
                                    val multiStrips = prefs.getKnownAddresses().size > 1
                                    val subLabel = when {
                                        groupAll && multiStrips -> "Обе ленты · $brightness%"
                                        prefs.selectedAddress == null -> "Не подключено"
                                        !isOn -> "Выключена"
                                        activeEff != null -> "${activeEff.title} · $brightness%"
                                        else -> "Включена · $brightness%"
                                    }
                                    Text(subLabel, fontSize = 12.sp, color = cs.onSurfaceVariant)
                                    if (multiStrips) {
                                        Spacer(Modifier.height(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (groupAll) cs.primary else cs.surfaceVariant)
                                                .border(1.dp, if (groupAll) cs.primary else cs.outlineVariant, CircleShape)
                                                .clickable {
                                                    val next = !groupAll
                                                    groupAll = next
                                                    prefs.groupControlAll = next
                                                    showNotice(if (next) "Цвет и яркость — для обеих лент" else "Управление одной лентой")
                                                }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                if (groupAll) "Обе сразу ✓" else "Обе сразу",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (groupAll) cs.onPrimary else cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                SoftMorphPowerButton(isOn = isOn, size = 64.dp) {
                                    requireStripAndRun {
                                        val next = !isOn
                                        isOn = next
                                        ble.sendPower(next) { ok ->
                                            if (!ok) showNotice("Нет ответа от ленты — проверь питание и закрой родное приложение")
                                        }
                                        onStateChanged()
                                    }
                                }
                            }
                        }
                                    }
                                    "brightness" -> {

                        Column(
                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Яркость", fontSize = 13.sp, color = cs.onSurfaceVariant)
                                Text("$brightness%", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                            }
                            Slider(
                                value = brightness.toFloat(),
                                onValueChange = { brightness = it.toInt() },
                                onValueChangeFinished = {
                                    requireStripAndRun {
                                        ble.sendBrightness(brightness) { ok ->
                                            if (!ok) showNotice("Не удалось изменить яркость")
                                        }
                                        onStateChanged()
                                    }
                                },
                                valueRange = 1f..100f
                            )
                        }
                                    }
                                    "modes" -> {

                        val activeProto = LedProtocol.byId(activeProtoId)
                        val quickEffects = activeProto.basicEffects()
                        Column(
                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Базовые режимы", fontSize = 13.sp, color = cs.onSurfaceVariant)
                                Text(
                                    "Все режимы →",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = cs.primary,
                                    modifier = Modifier.clickable {
                                        paletteSubTab = 1
                                        tab = 1
                                    }
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                quickEffects.forEach { eff ->
                                    val active = mode == eff.id
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (active) cs.primaryContainer else cs.background)
                                            .clickable {
                                                if (groupAll) {
                                                    showNotice("Режимы нельзя включить на обе сразу — выключи «Обе сразу»")
                                                    return@clickable
                                                }
                                                requireStripAndRun {
                                                    mode = eff.id
                                                                prefs.activeModeId = eff.id
                                                    isOn = true
                                                    ble.sendEffect(eff.code) { ok ->
                                                        if (!ok) showNotice("Не удалось включить режим")
                                                    }
                                                }
                                            }
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(CircleShape)
                                                .background(Brush.horizontalGradient(eff.previewColors.map { Color(it) }))
                                        )
                                        Text(
                                            eff.title,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            color = if (active) cs.primary else cs.onSurface
                                        )
                                    }
                                }
                            }
                        }
                                    }
                                    "colors" -> {

                        Column(
                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Любимые цвета", fontSize = 13.sp, color = cs.onSurfaceVariant)
                                Text("Зажми, чтобы заменить", fontSize = 10.sp, color = cs.onSurfaceVariant.copy(alpha = 0.75f))
                            }
                            favColors.chunked(6).forEachIndexed { rowIdx, rowColors ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowColors.forEachIndexed { colIdx, hex ->
                                        val slot = rowIdx * 6 + colIdx
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(hex))
                                                .border(1.dp, cs.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                                                .combinedClickable(
                                                    onClick = {
                                                        colorHex = hex
                                                        requireStripAndRun {
                                                            isOn = true
                                                            mode = "static"
                                                            ble.sendColor(hex) { ok ->
                                                                if (!ok) showNotice("Не удалось отправить цвет")
                                                            }
                                                            onStateChanged()
                                                        }
                                                    },
                                                    onLongClick = {
                                                        val updated = favColors.toMutableList()
                                                        updated[slot] = colorHex
                                                        favColors = updated
                                                        prefs.favoriteColors = updated
                                                        showNotice("Цвет сохранён в слот ${slot + 1}")
                                                    }
                                                )
                                        )
                                    }
                                    if (rowColors.size < 6) {
                                        repeat(6 - rowColors.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                                    }
                                }
                                if (editPanelOrder) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .clip(CircleShape)
                                            .background(cs.surfaceVariant.copy(alpha = 0.96f))
                                            .border(1.dp, cs.outlineVariant, CircleShape)
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = { movePanelItem(idx, -1) },
                                            enabled = idx > 0,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Вверх", tint = if (idx > 0) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f), modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { movePanelItem(idx, 1) },
                                            enabled = idx < panelOrder.lastIndex,
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Вниз", tint = if (idx < panelOrder.lastIndex) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Segmented switcher: Цвет | Режимы
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(CircleShape).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), CircleShape).padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("Цвет", "Режимы").forEachIndexed { idx, label ->
                                val active = paletteSubTab == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (active) cs.primary else Color.Transparent)
                                        .clickable { paletteSubTab = idx }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (active) cs.onPrimary else cs.onSurfaceVariant)
                                }
                            }
                        }

                        if (paletteSubTab == 0) {
                            Column(
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                ColorWheel(
                                    selectedColor = Color(colorHex),
                                    onColorChange = {
                                        colorHex = it
                                        requireStripAndRun {
                                            isOn = true
                                            ble.sendColor(it)
                                            onStateChanged()
                                        }
                                    }
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Яркость тона", fontSize = 13.sp, color = cs.onSurfaceVariant)
                                    Text("$brightness%", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                }
                                Slider(
                                    value = brightness.toFloat(),
                                    onValueChange = { brightness = it.toInt() },
                                    onValueChangeFinished = {
                                        requireStripAndRun {
                                            ble.sendBrightness(brightness)
                                            onStateChanged()
                                        }
                                    },
                                    valueRange = 1f..100f
                                )
                            }
                        } else {
                            val activeProto = LedProtocol.byId(activeProtoId)
                            val grouped = activeProto.availableEffects().groupBy { it.category }
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(bottom = 96.dp)
                            ) {
                                item {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(24.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.20f), spotColor = Color.Black.copy(alpha = 0.20f)).clip(RoundedCornerShape(24.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(24.dp)).padding(14.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Скорость эффектов", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                            Text("$speed%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                        }
                                        Slider(
                                            value = speed.toFloat(),
                                            onValueChange = { speed = it.toInt() },
                                            onValueChangeFinished = { requireStripAndRun { ble.sendSpeed(speed) } },
                                            valueRange = 0f..100f
                                        )
                                    }
                                }
                                grouped.forEach { (category, list) ->
                                    item {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(category, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                            list.chunked(3).forEach { row ->
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    row.forEach { eff ->
                                                        val active = mode == eff.id
                                                        Column(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(16.dp))
                                                                .background(if (active) cs.primaryContainer else cs.background)
                                                                .clickable {
                                                                    if (groupAll) {
                                                                        showNotice("Режимы нельзя включить на обе сразу — выключи «Обе сразу»")
                                                                        return@clickable
                                                                    }
                                                                    requireStripAndRun {
                                                                        mode = eff.id
                                                                prefs.activeModeId = eff.id
                                                                        isOn = true
                                                                        ble.sendEffect(eff.code) { ok ->
                                                                            if (!ok) showNotice("Не удалось включить режим")
                                                                        }
                                                                    }
                                                                }
                                                                .padding(8.dp),
                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(10.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Brush.horizontalGradient(eff.previewColors.map { Color(it) }))
                                                            )
                                                            Text(
                                                                eff.title,
                                                                fontSize = 10.sp,
                                                                maxLines = 1,
                                                                color = if (active) cs.primary else cs.onSurface
                                                            )
                                                        }
                                                    }
                                                    if (row.size < 3) {
                                                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { if (btEnabled) ble.startScan() else onRequestBtEnable() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape
                        ) {
                            Text(if (scanning) "Поиск устройств…" else "Найти ленты по Bluetooth")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Показывать все BLE-устройства", fontSize = 12.sp, color = cs.onSurfaceVariant)
                            Switch(checked = showAllBle, onCheckedChange = { showAllBle = it })
                        }

                        if (scanStatus.isNotBlank()) {
                            Text(scanStatus, fontSize = 12.sp, color = cs.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                        }

                        val visible = if (showAllBle) devices else devices.filter { it.isLikelyLed }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            items(visible, key = { it.address }) { d ->
                                val active = prefs.selectedAddress == d.address
                                val displayName = prefs.getDisplayName(d.address, d.name)
                                val signalLabel = when {
                                    d.rssi >= -62 -> "Рядом"
                                    d.rssi >= -76 -> "Близко"
                                    else -> "Далеко"
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(3.dp, RoundedCornerShape(22.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.20f), spotColor = Color.Black.copy(alpha = 0.20f))
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(cs.surface.copy(alpha = 0.94f))
                                        .border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                                        .clickable {
                                            prefs.groupControlAll = false
                                            groupAll = false
                                            prefs.activateDeviceState(d.address, d.name, d.protocol)
                                            syncFromPrefs()
                                            ble.connectAllKnown()
                                            showNotice("Подключена: $displayName")
                                            onStateChanged()
                                            tab = 0
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(displayName, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                        Text(signalLabel, fontSize = 11.sp, color = cs.onSurfaceVariant)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        IconButton(
                                            onClick = {
                                                renameTarget = d
                                                renameText = displayName
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Переименовать", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        }
                                        Text(if (active) "Выбрана" else "Выбрать", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cs.primary)
                                    }
                                }
                            }
                        }
                    }

                    else -> LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Цвета системы", fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                    Text("Подстраивать под обои Android", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                }
                                Switch(checked = useDynamic, onCheckedChange = {
                                    useDynamic = it
                                    prefs.useDynamicColor = it
                                    onDynamicColorChanged(it)
                                })
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Автоподключение", fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                    Text("Без уведомлений при открытии", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                }
                                Switch(checked = autoConnect, onCheckedChange = {
                                    autoConnect = it
                                    prefs.autoConnect = it
                                })
                            }
                        }

                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Эффект фона", fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                BG_EFFECTS.chunked(3).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { (id, label) ->
                                            val active = bgEffect == id
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(if (active) cs.primary else cs.surfaceVariant)
                                                    .clickable {
                                                        bgEffect = id
                                                        prefs.bgEffect = id
                                                    }
                                                    .padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (active) cs.onPrimary else cs.onSurface)
                                            }
                                        }
                                        if (row.size < 3) {
                                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Тип контроллера", fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                Text("Запоминается отдельно для каждой ленты", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                LedProtocol.entries.chunked(2).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { proto ->
                                            val active = activeProtoId == proto.id
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (active) cs.primary else cs.surfaceVariant)
                                                    .clickable {
                                                        activeProtoId = proto.id
                                                        prefs.protocolId = proto.id
                                                        prefs.selectedAddress?.let { addr ->
                                                            prefs.setProtocolFor(addr, proto.id, manual = true)
                                                        }
                                                        prefs.isAsync = proto.supportsAsyncEffects
                                                        isAsync = proto.supportsAsyncEffects
                                                        showNotice("Для этой ленты: ${proto.title}")
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(proto.title, fontSize = 10.sp, maxLines = 1, color = if (active) cs.onPrimary else cs.onSurface)
                                            }
                                        }
                                        if (row.size < 2) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        val addr = prefs.selectedAddress
                                        if (addr != null) {
                                            prefs.clearManualProtocol(addr)
                                            ble.disconnect()
                                            ble.connectCurrent()
                                            showNotice("Автоопределение включено")
                                        } else {
                                            showNotice("Сначала выбери ленту")
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Определить автоматически", fontSize = 12.sp, color = cs.primary)
                                }
                            }
                        }

                        item {
                            val labels = mapOf(
                                "status" to "Статус",
                                "brightness" to "Яркость",
                                "modes" to "Базовые режимы",
                                "colors" to "Любимые цвета"
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Порядок карточек на главной", fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                Text("Также можно зажать любую карточку на главной", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                panelOrder.forEachIndexed { idx, key ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.surfaceVariant).padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(labels[key] ?: key, fontSize = 13.sp, color = cs.onSurface)
                                        Row {
                                            IconButton(onClick = { movePanelItem(idx, -1) }, enabled = idx > 0, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Вверх", tint = if (idx > 0) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f), modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { movePanelItem(idx, 1) }, enabled = idx < panelOrder.lastIndex, modifier = Modifier.size(30.dp)) {
                                                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Вниз", tint = if (idx < panelOrder.lastIndex) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.35f), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Column(
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(26.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(26.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(26.dp)).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Порядок цветов", fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                Text("Если перепутаны красный, зелёный и синий", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                ColorOrder.entries.chunked(3).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        row.forEach { ord ->
                                            val active = colorOrder == ord
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(if (active) cs.primary else cs.surfaceVariant)
                                                    .clickable {
                                                        colorOrder = ord
                                                        prefs.colorOrder = ord
                                                        prefs.selectedAddress?.let { addr ->
                                                            prefs.setColorOrderFor(addr, ord)
                                                        }
                                                    }
                                                    .padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(ord.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) cs.onPrimary else cs.onSurface)
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = { requireStripAndRun { ble.runColorCalibration() } },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = CircleShape,
                                    colors = ButtonDefaults.buttonColors(containerColor = cs.primaryContainer, contentColor = cs.onPrimaryContainer)
                                ) {
                                    Text("Проверить цвета (К → З → С)")
                                }
                            }
                        }
                    }
                }
            }
        }


        renameTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { renameTarget = null },
                containerColor = cs.surface,
                titleContentColor = cs.onSurface,
                textContentColor = cs.onSurface,
                title = { Text("Переименовать") },
                text = {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        label = { Text("Название") }
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        prefs.setCustomName(target.address, renameText)
                        if (prefs.selectedAddress == target.address) {
                            selectedName = prefs.getDisplayName(target.address, target.name)
                            onStateChanged()
                        }
                        renameTarget = null
                    }) {
                        Text("Сохранить")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { renameTarget = null }) {
                        Text("Отмена")
                    }
                }
            )
        }

        // Subtle in-app micro-notification pill
        AnimatedVisibility(
            visible = notice != null,
            enter = fadeIn(tween(200)) + slideInVertically { -it },
            exit = fadeOut(tween(180)) + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 60.dp, start = 20.dp, end = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(cs.surfaceVariant)
                    .border(1.dp, cs.outlineVariant, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(notice.orEmpty(), fontSize = 12.sp, color = cs.onSurface)
            }
        }

        // Floating Bottom Pill Navigation
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .fillMaxWidth()
                .clip(CircleShape)
                .background(cs.surface.copy(alpha = 0.96f))
                .border(1.dp, cs.outlineVariant.copy(alpha = 0.9f), CircleShape)
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            val items = listOf(
                Icons.Rounded.GridView to "Панель",
                Icons.Rounded.Palette to "Палитра",
                Icons.Rounded.Lightbulb to "Ленты",
                Icons.Rounded.Settings to "Настройки"
            )
            items.forEachIndexed { idx, (icon, label) ->
                val active = tab == idx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (active) cs.primaryContainer else Color.Transparent)
                        .clickable { tab = idx }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, contentDescription = label, tint = if (active) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    Text(label, fontSize = 10.sp, color = if (active) cs.primary else cs.onSurfaceVariant)
                }
            }
        }
    }
}
