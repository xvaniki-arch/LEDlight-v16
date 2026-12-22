package com.personal.ledcontrol.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import com.personal.ledcontrol.ScheduleReceiver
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
    var groupAddrs by remember { mutableStateOf(prefs.getGroupAddresses()) }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }
    var dragOffsetY by remember { mutableStateOf(0f) }
    var dragTargetIdx by remember { mutableStateOf<Int?>(null) }
    val cardHeights = remember { mutableStateMapOf<String, Int>() }
    var editColorSlot by remember { mutableStateOf<Int?>(null) }
    var editColorDraft by remember { mutableStateOf(prefs.colorHex) }
    var customAnims by remember { mutableStateOf(prefs.customAnimations) }
    var activeCustomAnim by remember { mutableStateOf<CustomAnimation?>(null) }
    var builderExpanded by remember { mutableStateOf(false) }
    var builderName by remember { mutableStateOf("") }
    var builderStyle by remember { mutableStateOf("fade") }
    var builderColors by remember {
        mutableStateOf(listOf(0xFFFF0000.toInt(), 0xFF8000FF.toInt(), 0xFF00FFFF.toInt()))
    }
    var builderSpeedMs by remember { mutableStateOf(200) }
    var builderColorSlot by remember { mutableStateOf<Int?>(null) }
    var builderColorDraft by remember { mutableStateOf(0xFFFF0000.toInt()) }
    val expandedCats = remember { mutableStateMapOf<String, Boolean>() }
    val ctx = LocalContext.current
    var schedExpanded by remember { mutableStateOf(false) }
    var schedEnabled by remember { mutableStateOf(prefs.schedEnabled) }
    var schedAll by remember { mutableStateOf(prefs.schedAll) }
    var schedOnH by remember { mutableStateOf(prefs.schedOnHour) }
    var schedOnM by remember { mutableStateOf(prefs.schedOnMin) }
    var schedOffH by remember { mutableStateOf(prefs.schedOffHour) }
    var schedOffM by remember { mutableStateOf(prefs.schedOffMin) }
    var schedDays by remember { mutableStateOf(prefs.schedDays) }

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
        groupAddrs = prefs.getGroupAddresses()
        customAnims = prefs.customAnimations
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

    // Safe software animation loop (streams pure RGB frames over BLE)
    LaunchedEffect(activeCustomAnim, isOn) {
        val anim = activeCustomAnim ?: return@LaunchedEffect
        if (!isOn || anim.colors.isEmpty()) return@LaunchedEffect
        val colors = anim.colors
        val safeStep = anim.stepMs.coerceAtLeast(120).toLong()
        var idx = 0
        fun blendArgb(c1: Int, c2: Int, t: Float): Int {
            val r1 = (c1 shr 16) and 0xFF
            val g1 = (c1 shr 8) and 0xFF
            val b1 = c1 and 0xFF
            val r2 = (c2 shr 16) and 0xFF
            val g2 = (c2 shr 8) and 0xFF
            val b2 = c2 and 0xFF
            val r = (r1 + (r2 - r1) * t).toInt().coerceIn(0, 255)
            val g = (g1 + (g2 - g1) * t).toInt().coerceIn(0, 255)
            val b = (b1 + (b2 - b1) * t).toInt().coerceIn(0, 255)
            return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        while (true) {
            when (anim.style) {
                "flash" -> {
                    ble.sendColor(colors[idx % colors.size])
                    delay(safeStep * 2L)
                    idx++
                }
                "breath" -> {
                    val col = colors[idx % colors.size]
                    val steps = 8
                    for (s in 0..steps) {
                        ble.sendColor(blendArgb(0xFF000000.toInt(), col, s.toFloat() / steps))
                        delay(safeStep)
                    }
                    for (s in steps downTo 0) {
                        ble.sendColor(blendArgb(0xFF000000.toInt(), col, s.toFloat() / steps))
                        delay(safeStep)
                    }
                    idx++
                }
                else -> {
                    val c1 = colors[idx % colors.size]
                    val c2 = colors[(idx + 1) % colors.size]
                    val steps = 10
                    for (s in 0..steps) {
                        ble.sendColor(blendArgb(c1, c2, s.toFloat() / steps))
                        delay(safeStep)
                    }
                    idx++
                }
            }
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

                        val spacingPx = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }
                        val activeDragIdx = draggingKey?.let { panelOrder.indexOf(it) }?.takeIf { it >= 0 }
                        val draggedHeight = draggingKey?.let { (cardHeights[it] ?: 200).toFloat() } ?: 200f

                        panelOrder.forEachIndexed { idx, cardKey ->
                            key(cardKey) {
                            val isDragging = draggingKey == cardKey
                            // Compute smooth displacement so neighbors dynamically part as you drag past them
                            val targetShiftY = when {
                                isDragging || activeDragIdx == null || dragTargetIdx == null -> 0f
                                activeDragIdx < dragTargetIdx!! && idx in (activeDragIdx + 1)..dragTargetIdx!! -> -(draggedHeight + spacingPx)
                                activeDragIdx > dragTargetIdx!! && idx in dragTargetIdx!! until activeDragIdx -> (draggedHeight + spacingPx)
                                else -> 0f
                            }
                            val animShiftY by animateFloatAsState(
                                targetValue = targetShiftY,
                                animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
                                label = "part_$cardKey"
                            )
                            val animDragX by animateFloatAsState(
                                targetValue = if (isDragging) dragOffsetX * 0.25f else 0f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f),
                                label = "dragX_$cardKey"
                            )
                            val animDragY by animateFloatAsState(
                                targetValue = if (isDragging) dragOffsetY else 0f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
                                label = "dragY_$cardKey"
                            )
                            val animScale by animateFloatAsState(
                                targetValue = if (isDragging) 1.035f else 1f,
                                animationSpec = spring(dampingRatio = 0.76f, stiffness = 440f),
                                label = "scale_$cardKey"
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(if (isDragging) 10f else 0f)
                                    .onSizeChanged { sz -> cardHeights[cardKey] = sz.height }
                                    .graphicsLayer {
                                        translationX = if (isDragging) dragOffsetX * 0.25f else animDragX
                                        translationY = if (isDragging) dragOffsetY else animShiftY + animDragY
                                        scaleX = animScale
                                        scaleY = animScale
                                    }
                                    .pointerInput(cardKey, panelOrder) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggingKey = cardKey
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                                dragTargetIdx = panelOrder.indexOf(cardKey).takeIf { it >= 0 }
                                            },
                                            onDragEnd = {
                                                val from = panelOrder.indexOf(cardKey)
                                                val to = dragTargetIdx
                                                if (from >= 0 && to != null && to != from && to in panelOrder.indices) {
                                                    val copy = panelOrder.toMutableList()
                                                    val item = copy.removeAt(from)
                                                    copy.add(to, item)
                                                    panelOrder = copy
                                                    prefs.panelOrder = copy
                                                }
                                                draggingKey = null
                                                dragTargetIdx = null
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingKey = null
                                                dragTargetIdx = null
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetX += dragAmount.x
                                                dragOffsetY += dragAmount.y
                                                val from = panelOrder.indexOf(cardKey)
                                                if (from >= 0) {
                                                    // Estimate which slot the center of the dragged card overlaps
                                                    var accum = 0f
                                                    val centers = panelOrder.map { k ->
                                                        val h = (cardHeights[k] ?: 200).toFloat()
                                                        val c = accum + h / 2f
                                                        accum += h + spacingPx
                                                        c
                                                    }
                                                    val curCenter = centers[from] + dragOffsetY
                                                    var bestIdx = from
                                                    var bestDist = Float.MAX_VALUE
                                                    centers.forEachIndexed { ci, c ->
                                                        val d = kotlin.math.abs(curCenter - c)
                                                        if (d < bestDist) {
                                                            bestDist = d
                                                            bestIdx = ci
                                                        }
                                                    }
                                                    dragTargetIdx = bestIdx
                                                }
                                            }
                                        )
                                    }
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
                                .shadow(5.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.28f), spotColor = Color.Black.copy(alpha = 0.28f))
                                .clip(RoundedCornerShape(20.dp))
                                .background(cs.surface.copy(alpha = 0.94f))
                                .border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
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
                                    .size(116.dp)
                                    .align(Alignment.CenterEnd)
                                    .offset(x = 26.dp)
                            )

                            val knownList = prefs.getKnownAddresses().sorted()
                            val multiStrips = knownList.size > 1
                            val checkedList = knownList.filter { it in groupAddrs }.ifEmpty { knownList }
                            val groupLabel = when {
                                checkedList.size == 2 -> "Обе сразу"
                                checkedList.size > 2 -> "Все вместе"
                                else -> "Группа"
                            }
                            val onCount = checkedList.count { prefs.getOnFor(it) }
                            val curIdxInKnown = knownList.indexOf(prefs.selectedAddress).coerceAtLeast(0)
                            val nextAddr = if (knownList.size > 1) knownList[(curIdxInKnown + 1) % knownList.size] else null
                            val secondaryName = nextAddr?.let {
                                prefs.getDisplayName(it, prefs.getRawName(it) ?: "Лента")
                            }
                            val extraCount = (knownList.size - 2).coerceAtLeast(0)

                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Статус", fontSize = 11.sp, color = cs.onSurfaceVariant)
                                        if (multiStrips && checkedList.size >= 2) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(if (groupAll) cs.primary else cs.surfaceVariant)
                                                    .border(1.dp, if (groupAll) cs.primary else cs.outlineVariant, CircleShape)
                                                    .clickable {
                                                        val next = !groupAll
                                                        groupAll = next
                                                        prefs.groupControlAll = next
                                                        showNotice(if (next) "Цвет и яркость: $groupLabel" else "Управление одной лентой")
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    if (groupAll) "$groupLabel ✓" else groupLabel,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (groupAll) cs.onPrimary else cs.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    AnimatedContent(
                                        targetState = Triple(selectedName, secondaryName, extraCount),
                                        transitionSpec = {
                                            (slideInVertically(tween(240)) { it / 2 } + fadeIn(tween(220)))
                                                .togetherWith(slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(160)))
                                        },
                                        label = "stripWheel"
                                    ) { (activeN, nextN, moreCount) ->
                                        Column(
                                            modifier = Modifier.clickable(enabled = nextN != null) {
                                                prefs.cycleToNextDevice()
                                                syncFromPrefs()
                                                ble.connectAllKnown()
                                                onStateChanged()
                                            }
                                        ) {
                                            Text(activeN, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = cs.onSurface, maxLines = 1)
                                            if (nextN != null) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        nextN,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = cs.onSurfaceVariant.copy(alpha = 0.85f),
                                                        maxLines = 1
                                                    )
                                                    if (moreCount > 0) {
                                                        Text(
                                                            "· +$moreCount",
                                                            fontSize = 11.sp,
                                                            color = cs.onSurfaceVariant.copy(alpha = 0.55f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    val subLabel = when {
                                        prefs.selectedAddress == null -> "Не подключено"
                                        groupAll && checkedList.size >= 2 -> when {
                                            onCount == checkedList.size -> "Все включены · $brightness%"
                                            onCount == 0 -> "Все выключены"
                                            else -> "Включено $onCount из ${checkedList.size} · $brightness%"
                                        }
                                        !isOn -> "Выключена"
                                        activeEff != null -> "${activeEff.title} · $brightness%"
                                        else -> "Включена · $brightness%"
                                    }
                                    Text(subLabel, fontSize = 12.sp, color = cs.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SoftMorphPowerButton(isOn = isOn, size = 62.dp) {
                                        requireStripAndRun {
                                            val next = if (groupAll && checkedList.size >= 2) (onCount == 0) else !isOn
                                            if (!next) activeCustomAnim = null
                                            isOn = next
                                            ble.sendPower(next) { ok ->
                                                if (!ok) showNotice("Нет ответа от ленты — проверь питание и закрой родное приложение")
                                            }
                                            onStateChanged()
                                        }
                                    }
                                    if (multiStrips) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(cs.surfaceVariant.copy(alpha = 0.9f))
                                                .border(1.dp, cs.outlineVariant, CircleShape)
                                                .clickable {
                                                    prefs.cycleToNextDevice()
                                                    syncFromPrefs()
                                                    ble.connectAllKnown()
                                                    showNotice("Выбрана: ${prefs.selectedName}")
                                                    onStateChanged()
                                                }
                                                .padding(horizontal = 10.dp, vertical = 3.dp)
                                        ) {
                                            Text("⇄", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                        }
                                    }
                                }
                            }
                        }
                                    }
                                    "brightness" -> {

                        Column(
                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp)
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
                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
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
                                            .shadow(if (active) 5.dp else 0.dp, RoundedCornerShape(14.dp), clip = false, ambientColor = cs.primary.copy(alpha = 0.4f), spotColor = cs.primary.copy(alpha = 0.4f))
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (active) cs.primaryContainer else cs.surfaceVariant)
                                            .border(1.dp, if (active) cs.primary.copy(alpha = 0.65f) else cs.outlineVariant, RoundedCornerShape(14.dp))
                                            .clickable {
                                                if (groupAll) {
                                                    showNotice("Режимы нельзя включить на обе сразу — выключи «Обе сразу»")
                                                    return@clickable
                                                }
                                                requireStripAndRun {
                                                    activeCustomAnim = null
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
                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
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
                                                            activeCustomAnim = null
                                                            isOn = true
                                                            mode = "static"
                                                            ble.sendColor(hex) { ok ->
                                                                if (!ok) showNotice("Не удалось отправить цвет")
                                                            }
                                                            onStateChanged()
                                                        }
                                                    },
                                                    onLongClick = {
                                                        editColorSlot = slot
                                                        editColorDraft = hex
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
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                ColorWheel(
                                    selectedColor = Color(colorHex),
                                    onColorChange = {
                                        colorHex = it
                                        requireStripAndRun {
                                            activeCustomAnim = null
                                            isOn = true
                                            mode = "static"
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
                                        val collapsible = category.endsWith(")")
                                        val isExpanded = if (collapsible) (expandedCats[category] ?: false) else true
                                        Column(
                                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (collapsible) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { expandedCats[category] = !isExpanded },
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(category, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                                    Icon(
                                                        if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                                        contentDescription = null,
                                                        tint = cs.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            } else {
                                                Text(category, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                            }
                                            if (isExpanded) list.chunked(3).forEach { row ->
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    row.forEach { eff ->
                                                        val active = mode == eff.id
                                                        Column(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .background(if (active) cs.primaryContainer else cs.surfaceVariant)
                                                                .border(1.dp, if (active) cs.primary.copy(alpha = 0.65f) else cs.outlineVariant, RoundedCornerShape(14.dp))
                                                                .clickable {
                                                                    if (groupAll) {
                                                                        showNotice("Режимы нельзя включить на обе сразу — выключи «Обе сразу»")
                                                                        return@clickable
                                                                    }
                                                                    requireStripAndRun {
                                                                        activeCustomAnim = null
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

                                if (customAnims.isNotEmpty()) {
                                    item {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text("Сохранённые", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                            customAnims.forEach { anim ->
                                                val active = activeCustomAnim?.id == anim.id && isOn
                                                val styleLabel = when (anim.style) {
                                                    "breath" -> "Дыхание"
                                                    "flash" -> "Мигание"
                                                    else -> "Плавный"
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(if (active) cs.primaryContainer else cs.background)
                                                        .clickable {
                                                            requireStripAndRun {
                                                                isOn = true
                                                                mode = "custom:${anim.id}"
                                                                prefs.activeModeId = mode
                                                                activeCustomAnim = anim
                                                                ble.sendPower(true)
                                                                showNotice("Запущена: ${anim.name}")
                                                            }
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(56.dp)
                                                            .height(14.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                Brush.horizontalGradient(
                                                                    if (anim.colors.size >= 2) anim.colors.map { Color(it) }
                                                                    else listOf(Color(anim.colors.first()), Color(anim.colors.first()))
                                                                )
                                                            )
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(anim.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (active) cs.primary else cs.onSurface, maxLines = 1)
                                                        Text(styleLabel, fontSize = 10.sp, color = cs.onSurfaceVariant)
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            val updated = customAnims.filterNot { it.id == anim.id }
                                                            customAnims = updated
                                                            prefs.customAnimations = updated
                                                            if (activeCustomAnim?.id == anim.id) activeCustomAnim = null
                                                        },
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Close, contentDescription = "Удалить", tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { builderExpanded = !builderExpanded },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text("Конструктор анимаций", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                                Text("Своя плавная смена цветов", fontSize = 11.sp, color = cs.onSurfaceVariant)
                                            }
                                            Icon(
                                                if (builderExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = cs.onSurfaceVariant
                                            )
                                        }

                                        AnimatedVisibility(visible = builderExpanded) {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                OutlinedTextField(
                                                    value = builderName,
                                                    onValueChange = { builderName = it },
                                                    singleLine = true,
                                                    placeholder = { Text("Название (например: Закат)", fontSize = 12.sp) },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = RoundedCornerShape(16.dp)
                                                )

                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf("fade" to "Плавный", "breath" to "Дыхание", "flash" to "Мигание").forEach { (id, label) ->
                                                        val sel = builderStyle == id
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(CircleShape)
                                                                .background(if (sel) cs.primary else cs.background)
                                                                .border(1.dp, if (sel) cs.primary else cs.outlineVariant, CircleShape)
                                                                .clickable { builderStyle = id }
                                                                .padding(vertical = 8.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = if (sel) cs.onPrimary else cs.onSurface)
                                                        }
                                                    }
                                                }

                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    builderColors.forEachIndexed { slot, col ->
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .height(34.dp)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .background(Color(col))
                                                                .border(1.dp, cs.outlineVariant, RoundedCornerShape(12.dp))
                                                                .clickable {
                                                                    builderColorSlot = slot
                                                                    builderColorDraft = col
                                                                }
                                                        )
                                                    }
                                                }

                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf(320 to "Медл.", 200 to "Средн.", 130 to "Быстро").forEach { (ms, label) ->
                                                        val sel = builderSpeedMs == ms
                                                        Box(
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .clip(CircleShape)
                                                                .background(if (sel) cs.primaryContainer else cs.background)
                                                                .border(1.dp, if (sel) cs.primary else cs.outlineVariant, CircleShape)
                                                                .clickable { builderSpeedMs = ms }
                                                                .padding(vertical = 7.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(label, fontSize = 11.sp, color = if (sel) cs.primary else cs.onSurface)
                                                        }
                                                    }
                                                }

                                                Button(
                                                    onClick = {
                                                        val cleanName = builderName.trim().ifEmpty { "Своя ${customAnims.size + 1}" }
                                                        val item = CustomAnimation(
                                                            id = System.currentTimeMillis().toString(),
                                                            name = cleanName,
                                                            style = builderStyle,
                                                            colors = builderColors,
                                                            stepMs = builderSpeedMs
                                                        )
                                                        val updated = customAnims + item
                                                        customAnims = updated
                                                        prefs.customAnimations = updated
                                                        builderName = ""
                                                        builderExpanded = false
                                                        showNotice("Анимация сохранена")
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                    shape = CircleShape
                                                ) {
                                                    Text("Сохранить")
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
                        val knownSet = prefs.getKnownAddresses()
                        val myDevices = visible.filter { it.address in knownSet }
                        val nearbyDevices = visible.filter { it.address !in knownSet }
                        val orderedVisible = myDevices + nearbyDevices
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            if (myDevices.isNotEmpty()) {
                                item {
                                    Text(
                                        "Мои ленты (автопереподключение)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.primary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            items(orderedVisible, key = { it.address }) { d ->
                                val isKnown = d.address in knownSet
                                val isFirstNearby = nearbyDevices.isNotEmpty() && d.address == nearbyDevices.first().address
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (isFirstNearby) {
                                        Text(
                                            "Найденные рядом",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
                                        )
                                    }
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
                                    if (d.isLikelyLed) {
                                        Checkbox(
                                            checked = groupAddrs.contains(d.address),
                                            onCheckedChange = { checked ->
                                                prefs.setGroupAddressChecked(d.address, checked)
                                                groupAddrs = prefs.getGroupAddresses()
                                            }
                                        )
                                    }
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
                                        if (isKnown) {
                                            IconButton(
                                                onClick = {
                                                    ble.disconnect(d.address)
                                                    prefs.removeKnownAddress(d.address)
                                                    syncFromPrefs()
                                                    showNotice("Убрана из «Моих лент»")
                                                    onStateChanged()
                                                },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Убрать", tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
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
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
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
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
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
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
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
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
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
                            fun fmtTime(h: Int, m: Int) = "%02d:%02d".format(h, m)
                            fun applySched() {
                                prefs.schedEnabled = schedEnabled
                                prefs.schedAll = schedAll
                                prefs.schedOnHour = schedOnH
                                prefs.schedOnMin = schedOnM
                                prefs.schedOffHour = schedOffH
                                prefs.schedOffMin = schedOffM
                                prefs.schedDays = schedDays
                                ScheduleReceiver.applyAll(ctx)
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { schedExpanded = !schedExpanded },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Расписание (таймер)", fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                        Text(
                                            if (schedEnabled) "${fmtTime(schedOnH, schedOnM)} → ${fmtTime(schedOffH, schedOffM)}" else "Выключено",
                                            fontSize = 12.sp,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Switch(
                                            checked = schedEnabled,
                                            onCheckedChange = {
                                                schedEnabled = it
                                                applySched()
                                                showNotice(if (it) "Расписание включено" else "Расписание выключено")
                                            }
                                        )
                                        Icon(
                                            if (schedExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant
                                        )
                                    }
                                }
                                AnimatedVisibility(visible = schedExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            "Работает с телефона: для срабатывания телефон должен быть рядом с включённым Bluetooth.",
                                            fontSize = 11.sp,
                                            color = cs.onSurfaceVariant
                                        )
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Column(
                                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(cs.surfaceVariant).padding(10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text("Включать", fontSize = 11.sp, color = cs.onSurfaceVariant)
                                                Text(fmtTime(schedOnH, schedOnM), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Box(Modifier.clip(CircleShape).background(cs.surface).clickable { schedOnH = (schedOnH + 23) % 24; applySched() }.padding(horizontal = 9.dp, vertical = 4.dp)) { Text("−ч", fontSize = 11.sp, color = cs.onSurface) }
                                                    Box(Modifier.clip(CircleShape).background(cs.surface).clickable { schedOnH = (schedOnH + 1) % 24; applySched() }.padding(horizontal = 9.dp, vertical = 4.dp)) { Text("+ч", fontSize = 11.sp, color = cs.onSurface) }
                                                    Box(Modifier.clip(CircleShape).background(cs.surface).clickable { schedOnM = (schedOnM + 15) % 60; applySched() }.padding(horizontal = 9.dp, vertical = 4.dp)) { Text("+15м", fontSize = 11.sp, color = cs.onSurface) }
                                                }
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(cs.surfaceVariant).padding(10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text("Выключать", fontSize = 11.sp, color = cs.onSurfaceVariant)
                                                Text(fmtTime(schedOffH, schedOffM), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Box(Modifier.clip(CircleShape).background(cs.surface).clickable { schedOffH = (schedOffH + 23) % 24; applySched() }.padding(horizontal = 9.dp, vertical = 4.dp)) { Text("−ч", fontSize = 11.sp, color = cs.onSurface) }
                                                    Box(Modifier.clip(CircleShape).background(cs.surface).clickable { schedOffH = (schedOffH + 1) % 24; applySched() }.padding(horizontal = 9.dp, vertical = 4.dp)) { Text("+ч", fontSize = 11.sp, color = cs.onSurface) }
                                                    Box(Modifier.clip(CircleShape).background(cs.surface).clickable { schedOffM = (schedOffM + 15) % 60; applySched() }.padding(horizontal = 9.dp, vertical = 4.dp)) { Text("+15м", fontSize = 11.sp, color = cs.onSurface) }
                                                }
                                            }
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            listOf(1 to "Пн", 2 to "Вт", 3 to "Ср", 4 to "Чт", 5 to "Пт", 6 to "Сб", 7 to "Вс").forEach { (d, label) ->
                                                val sel = d in schedDays
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(CircleShape)
                                                        .background(if (sel) cs.primary else cs.surfaceVariant)
                                                        .clickable {
                                                            val next = if (sel) schedDays - d else schedDays + d
                                                            if (next.isNotEmpty()) {
                                                                schedDays = next
                                                                applySched()
                                                            }
                                                        }
                                                        .padding(vertical = 7.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (sel) cs.onPrimary else cs.onSurfaceVariant)
                                                }
                                            }
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(true to "Все ленты", false to "Только выбранная").forEach { (all, label) ->
                                                val sel = schedAll == all
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(CircleShape)
                                                        .background(if (sel) cs.primaryContainer else cs.surfaceVariant)
                                                        .border(1.dp, if (sel) cs.primary else cs.outlineVariant, CircleShape)
                                                        .clickable {
                                                            schedAll = all
                                                            applySched()
                                                        }
                                                        .padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(label, fontSize = 11.sp, color = if (sel) cs.primary else cs.onSurfaceVariant)
                                                }
                                            }
                                        }
                                    }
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
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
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
                                modifier = Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(20.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.24f), spotColor = Color.Black.copy(alpha = 0.24f)).clip(RoundedCornerShape(20.dp)).background(cs.surface.copy(alpha = 0.94f)).border(1.dp, cs.outlineVariant.copy(alpha = 0.85f), RoundedCornerShape(20.dp)).padding(16.dp),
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


        editColorSlot?.let { slot ->
            AlertDialog(
                onDismissRequest = { editColorSlot = null },
                containerColor = cs.surface,
                titleContentColor = cs.onSurface,
                textContentColor = cs.onSurface,
                title = { Text("Цвет для слота ${slot + 1}") },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(editColorDraft))
                                .border(1.dp, cs.outlineVariant, RoundedCornerShape(12.dp))
                        )
                        ColorWheel(
                            selectedColor = Color(editColorDraft),
                            onColorChange = { editColorDraft = it },
                            modifier = Modifier.size(210.dp)
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val updated = favColors.toMutableList()
                        if (slot in updated.indices) {
                            updated[slot] = editColorDraft
                            favColors = updated
                            prefs.favoriteColors = updated
                        }
                        colorHex = editColorDraft
                        editColorSlot = null
                        showNotice("Цвет сохранён в слот ${slot + 1}")
                    }) {
                        Text("Сохранить")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { editColorSlot = null }) {
                        Text("Отмена")
                    }
                }
            )
        }

        builderColorSlot?.let { slot ->
            AlertDialog(
                onDismissRequest = { builderColorSlot = null },
                containerColor = cs.surface,
                titleContentColor = cs.onSurface,
                textContentColor = cs.onSurface,
                title = { Text("Цвет ${slot + 1} для анимации") },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(32.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(builderColorDraft))
                                .border(1.dp, cs.outlineVariant, RoundedCornerShape(12.dp))
                        )
                        ColorWheel(
                            selectedColor = Color(builderColorDraft),
                            onColorChange = { builderColorDraft = it },
                            modifier = Modifier.size(210.dp)
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val updated = builderColors.toMutableList()
                        if (slot in updated.indices) {
                            updated[slot] = builderColorDraft
                            builderColors = updated
                        }
                        builderColorSlot = null
                    }) {
                        Text("Выбрать")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { builderColorSlot = null }) {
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
                        .shadow(if (active) 8.dp else 0.dp, CircleShape, clip = false, ambientColor = cs.primary.copy(alpha = 0.45f), spotColor = cs.primary.copy(alpha = 0.45f))
                        .clip(CircleShape)
                        .background(if (active) cs.primary else Color.Transparent)
                        .border(1.dp, if (active) Color(0x55FFF2E8) else Color.Transparent, CircleShape)
                        .clickable { tab = idx }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, contentDescription = label, tint = if (active) cs.onPrimary else cs.onSurfaceVariant, modifier = Modifier.size(19.dp))
                    Text(label, fontSize = 10.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal, color = if (active) cs.onPrimary else cs.onSurfaceVariant)
                }
            }
        }
    }
}
