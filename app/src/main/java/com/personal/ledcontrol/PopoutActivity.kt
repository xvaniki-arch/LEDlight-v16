package com.personal.ledcontrol

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.ledcontrol.ble.BleManager
import com.personal.ledcontrol.ble.LedPrefs
import com.personal.ledcontrol.ui.LedControlTheme
import com.personal.ledcontrol.ui.SoftMorphPowerButton

class PopoutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val ble = BleManager(this)
        val prefs = LedPrefs(this)

        setContent {
            var selectedName by remember { mutableStateOf(prefs.selectedName) }
            var groupAll by remember { mutableStateOf(prefs.groupControlAll) }
            var isOn by remember { mutableStateOf(prefs.isOn) }
            var brightness by remember { mutableStateOf(prefs.brightness) }
            val hsv = remember {
                FloatArray(3).also { AndroidColor.colorToHSV(prefs.colorHex, it) }
            }
            var hue by remember { mutableStateOf(hsv[0]) }
            var colorHex by remember { mutableStateOf(prefs.colorHex) }
            val knownCount = remember { prefs.getKnownAddresses().size }

            fun reloadState() {
                selectedName = prefs.selectedName
                groupAll = prefs.groupControlAll
                isOn = prefs.isOn
                brightness = prefs.brightness
                colorHex = prefs.colorHex
                val nextHsv = FloatArray(3).also { AndroidColor.colorToHSV(colorHex, it) }
                hue = nextHsv[0]
            }

            LedControlTheme(useDynamicColor = prefs.useDynamicColor) {
                val cs = MaterialTheme.colorScheme
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { finish() },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(30.dp))
                            .background(cs.surface)
                            .border(1.dp, cs.outlineVariant, RoundedCornerShape(30.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(34.dp).clip(CircleShape)
                                        .background(if (isOn) Color(colorHex) else cs.surfaceVariant)
                                        .border(1.dp, cs.outlineVariant, CircleShape)
                                )
                                Column {
                                    Text(
                                        if (groupAll && knownCount >= 2) "Все ($knownCount)" else selectedName,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        if (isOn) "Вкл · $brightness%" else "Выкл",
                                        fontSize = 12.sp,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                            SoftMorphPowerButton(isOn = isOn, size = 50.dp) {
                                isOn = !isOn
                                ble.sendPower(isOn)
                                LedWidgetProvider.updateAll(this@PopoutActivity)
                            }
                        }

                        if (knownCount >= 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (!groupAll) cs.primaryContainer else cs.surfaceVariant)
                                        .border(1.dp, if (!groupAll) cs.primary else cs.outlineVariant, CircleShape)
                                        .clickable {
                                            groupAll = false
                                            prefs.groupControlAll = false
                                            LedWidgetProvider.updateAll(this@PopoutActivity)
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        selectedName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (!groupAll) cs.primary else cs.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(cs.surfaceVariant)
                                        .border(1.dp, cs.outlineVariant, CircleShape)
                                        .clickable {
                                            prefs.cycleToNextDevice()
                                            reloadState()
                                            ble.connectAllKnown()
                                            LedWidgetProvider.updateAll(this@PopoutActivity)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("⇄", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (groupAll) cs.primaryContainer else cs.surfaceVariant)
                                        .border(1.dp, if (groupAll) cs.primary else cs.outlineVariant, CircleShape)
                                        .clickable {
                                            groupAll = true
                                            prefs.groupControlAll = true
                                            LedWidgetProvider.updateAll(this@PopoutActivity)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "Все",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (groupAll) cs.primary else cs.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Яркость", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                Text("$brightness%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                            }
                            Slider(
                                value = brightness.toFloat(),
                                onValueChange = { brightness = it.toInt() },
                                onValueChangeFinished = {
                                    ble.sendBrightness(brightness)
                                    LedWidgetProvider.updateAll(this@PopoutActivity)
                                },
                                valueRange = 1f..100f
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Цвет", fontSize = 12.sp, color = cs.onSurfaceVariant)
                            val spectrum = remember {
                                (0..360 step 30).map { Color.hsv(it.toFloat() % 360f, 1f, 1f) }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .clip(CircleShape)
                                    .background(Brush.horizontalGradient(spectrum)),
                                contentAlignment = Alignment.Center
                            ) {
                                Slider(
                                    value = hue,
                                    onValueChange = {
                                        hue = it
                                        colorHex = AndroidColor.HSVToColor(floatArrayOf(hue, 0.9f, 1f))
                                    },
                                    onValueChangeFinished = {
                                        isOn = true
                                        ble.sendColor(colorHex)
                                        LedWidgetProvider.updateAll(this@PopoutActivity)
                                    },
                                    valueRange = 0f..360f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.Transparent,
                                        inactiveTrackColor = Color.Transparent
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = { finish() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = cs.surfaceVariant, contentColor = cs.onSurface)
                        ) {
                            Text("Готово")
                        }
                    }
                }
            }
        }
    }
}
