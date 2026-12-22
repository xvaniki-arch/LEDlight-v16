package com.personal.ledcontrol.ui

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable
fun ColorWheel(
    selectedColor: Color,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier.size(180.dp)
) {
    var knobPos by remember { mutableStateOf<Offset?>(null) }

    fun pickAt(pos: Offset, size: Float) {
        val cx = size / 2f
        val cy = size / 2f
        val dx = pos.x - cx
        val dy = pos.y - cy
        val maxR = cx - 6f
        val dist = min(maxR, hypot(dx, dy))
        val angle = ((atan2(dy, dx) * 180f / PI.toFloat()) + 360f) % 360f
        val sat = (dist / maxR).coerceIn(0f, 1f)
        val argb = AndroidColor.HSVToColor(floatArrayOf(angle, sat, 1f))
        val rad = angle * PI.toFloat() / 180f
        knobPos = Offset(cx + dist * cos(rad), cy + dist * sin(rad))
        onColorChange(argb)
    }

    val sweepColors = remember {
        (0..360 step 30).map { Color.hsv(it.toFloat() % 360f, 1f, 1f) }
    }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                detectTapGestures { pickAt(it, size.width.toFloat()) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    pickAt(change.position, size.width.toFloat())
                }
            }
    ) {
        val r = size.minDimension / 2f
        drawCircle(brush = Brush.sweepGradient(sweepColors), radius = r)
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, Color.Transparent), radius = r),
            radius = r
        )
        val p = knobPos ?: Offset(size.width * 0.65f, size.height * 0.44f)
        drawCircle(color = selectedColor, radius = 14.dp.toPx() / 2f, center = p)
        drawCircle(color = Color.White, radius = 14.dp.toPx() / 2f, center = p, style = Stroke(3.dp.toPx()))
    }
}
