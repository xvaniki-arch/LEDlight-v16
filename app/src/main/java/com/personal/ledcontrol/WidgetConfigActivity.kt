package com.personal.ledcontrol

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.ledcontrol.ble.LedPrefs
import com.personal.ledcontrol.ble.LedProtocol
import com.personal.ledcontrol.ui.LedControlTheme

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = LedPrefs(this)

        setContent {
            var style by remember { mutableStateOf(prefs.widgetStyle) }
            var showColor by remember { mutableStateOf(prefs.widgetShowColor) }
            var showFav by remember { mutableStateOf(prefs.widgetShowFavMode) }
            var showSub by remember { mutableStateOf(prefs.widgetShowSub) }
            var favId by remember { mutableStateOf(prefs.widgetFavModeId) }
            var favCode by remember { mutableStateOf(prefs.widgetFavModeCode) }
            var favName by remember { mutableStateOf(prefs.widgetFavModeName) }
            val favOptions = remember { LedProtocol.byId(prefs.protocolId).availableEffects() }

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
                            .padding(horizontal = 22.dp, vertical = 28.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(30.dp))
                            .background(cs.surface)
                            .border(1.dp, cs.outlineVariant, RoundedCornerShape(30.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Настройка виджета", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)

                        // Live style preview bar
                        val previewBg = when (style) {
                            "glass" -> cs.surface.copy(alpha = 0.6f)
                            "clear" -> cs.surface.copy(alpha = 0.18f)
                            else -> cs.surfaceVariant
                        }
                        val previewBorder = when (style) {
                            "glass" -> cs.onSurface.copy(alpha = 0.35f)
                            "clear" -> cs.onSurface.copy(alpha = 0.22f)
                            else -> cs.outlineVariant
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(previewBg)
                                .border(1.dp, previewBorder, RoundedCornerShape(22.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(prefs.selectedName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                if (showSub) {
                                    Text("Превью стиля", fontSize = 11.sp, color = cs.onSurfaceVariant)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (showFav) {
                                    Box(
                                        Modifier.size(28.dp).clip(CircleShape)
                                            .background(cs.background)
                                            .border(1.dp, cs.outlineVariant, CircleShape)
                                    )
                                }
                                if (showColor) {
                                    Box(
                                        Modifier.size(28.dp).clip(CircleShape)
                                            .background(cs.primaryContainer)
                                            .border(1.dp, cs.outlineVariant, CircleShape)
                                    )
                                }
                                Box(Modifier.size(34.dp).clip(CircleShape).background(cs.primary))
                            }
                        }

                        // Category: Style
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Стиль", fontSize = 12.sp, color = cs.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("dark" to "Тёмный", "glass" to "Стекло", "clear" to "Прозрачн.").forEach { (id, label) ->
                                    val active = style == id
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(CircleShape)
                                            .background(if (active) cs.primary else cs.surfaceVariant)
                                            .border(1.dp, if (active) cs.primary else cs.outlineVariant, CircleShape)
                                            .clickable { style = id }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = if (active) cs.onPrimary else cs.onSurface)
                                    }
                                }
                            }
                        }

                        // Category: Buttons
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Кнопки и элементы", fontSize = 12.sp, color = cs.onSurfaceVariant)
                            ConfigToggleRow("Кнопка цвета", showColor) { showColor = it }
                            ConfigToggleRow("Любимый режим", showFav) { showFav = it }
                            ConfigToggleRow("Подпись статуса", showSub) { showSub = it }
                        }

                        if (showFav && favOptions.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Любимый режим для «${prefs.selectedName}»", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                favOptions.chunked(2).forEach { row ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        row.forEach { eff ->
                                            val active = favId == eff.id
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(CircleShape)
                                                    .background(if (active) cs.primaryContainer else cs.surfaceVariant)
                                                    .border(1.dp, if (active) cs.primary else cs.outlineVariant, CircleShape)
                                                    .clickable {
                                                        favId = eff.id
                                                        favCode = eff.code
                                                        favName = eff.title
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    eff.title,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    color = if (active) cs.onPrimaryContainer else cs.onSurface
                                                )
                                            }
                                        }
                                        if (row.size < 2) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                prefs.widgetStyle = style
                                prefs.widgetShowColor = showColor
                                prefs.widgetShowFavMode = showFav
                                prefs.widgetShowSub = showSub
                                prefs.widgetFavModeId = favId
                                prefs.widgetFavModeCode = favCode
                                prefs.widgetFavModeName = favName
                                LedWidgetProvider.updateAll(this@WidgetConfigActivity)
                                finish()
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

@Composable
private fun ConfigToggleRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
