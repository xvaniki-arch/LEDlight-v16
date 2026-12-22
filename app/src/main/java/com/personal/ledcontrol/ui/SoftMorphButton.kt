package com.personal.ledcontrol.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun buildSoftContourPath(cx: Float, cy: Float, baseR: Float, amp: Float, lobes: Int, morph: Float): Path {
    val path = Path()
    val steps = 108
    val a = amp * morph
    for (i in 0..steps) {
        val theta = (i.toDouble() / steps) * 2.0 * PI
        val r = baseR + a * cos(lobes * theta).toFloat()
        val x = cx + r * cos(theta).toFloat()
        val y = cy + r * sin(theta).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

@Composable
fun SoftMorphPowerButton(
    isOn: Boolean,
    size: Dp = 78.dp,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val morph by animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 220f),
        label = "morph"
    )
    val inf = rememberInfiniteTransition(label = "spin")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing)),
        label = "angle"
    )
    val cs = MaterialTheme.colorScheme
    val bgColor = if (isOn) cs.primary else cs.surfaceVariant
    val fgColor = if (isOn) cs.onPrimary else cs.onSurface
    val borderColor = if (isOn) Color(0x66FFF2E8) else cs.outlineVariant

    Box(
        modifier = Modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            if (isOn) {
                val glowPath = buildSoftContourPath(r, r, r * 0.96f, r * 0.06f, 9, morph)
                rotate(spin) {
                    drawPath(glowPath, color = cs.primary.copy(alpha = 0.22f))
                }
            }
            val path = buildSoftContourPath(r, r, r * 0.85f, r * 0.055f, 9, morph)
            rotate(if (isOn) spin else 0f) {
                drawPath(path, color = bgColor)
                drawPath(path, color = borderColor, style = Stroke(width = 2f))
            }
        }
        Icon(
            imageVector = if (isOn) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isOn) "Выключить" else "Включить",
            tint = fgColor,
            modifier = Modifier.size(size * 0.36f)
        )
    }
}

@Composable
fun SoftBackdropShape(
    isOn: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val alpha by animateFloatAsState(if (isOn) 0.14f else 0f, tween(500), label = "bgAlpha")
    val morph by animateFloatAsState(
        targetValue = if (isOn) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 140f),
        label = "bgMorph"
    )
    val inf = rememberInfiniteTransition(label = "bgSpin")
    val spin by inf.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(42000, easing = LinearEasing)),
        label = "bgAngle"
    )
    Canvas(modifier = modifier) {
        if (alpha > 0.01f) {
            val r = size.minDimension / 2f
            val path = buildSoftContourPath(size.width / 2f, size.height / 2f, r * 0.88f, r * 0.07f, 9, morph)
            rotate(spin) {
                drawPath(path, color = color.copy(alpha = alpha))
            }
        }
    }
}
