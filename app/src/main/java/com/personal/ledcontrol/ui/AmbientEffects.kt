package com.personal.ledcontrol.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private data class AmbientSeed(
    val baseX: Float,
    val baseY: Float,
    val speed: Float,
    val size: Float,
    val alpha: Float,
    val phase: Float,
    val drift: Float
)

@Composable
fun AmbientBackgroundEffect(
    effect: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    if (effect == "none") return

    val count = when (effect) {
        "embers" -> 24
        "snow" -> 30
        "rain" -> 28
        "constellation" -> 20
        else -> 0
    }

    // Stratified grid jitter guarantees even coverage across edges and corners (no center clustering)
    val seeds = remember(effect) {
        val rng = Random(1337)
        val cols = ceil(sqrt(count.toDouble())).toInt().coerceAtLeast(1)
        val rows = ceil(count.toDouble() / cols).toInt().coerceAtLeast(1)
        List(count) { i ->
            val col = i % cols
            val row = i / cols
            val cellW = 1f / cols
            val cellH = 1f / rows
            AmbientSeed(
                baseX = (col + rng.nextFloat()) * cellW,
                baseY = (row + rng.nextFloat()) * cellH,
                speed = 0.6f + rng.nextFloat() * 0.9f,
                size = 1.6f + rng.nextFloat() * 2.2f,
                alpha = 0.16f + rng.nextFloat() * 0.28f,
                phase = rng.nextFloat() * 6.28318f,
                drift = 0.015f + rng.nextFloat() * 0.025f
            )
        }
    }

    // Pure infinite transition read ONLY inside draw scope -> zero Compose recompositions per frame!
    val transition = rememberInfiniteTransition(label = "ambient")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambientProgress"
    )

    Canvas(modifier = modifier) {
        val p = progress
        val twoPi = 6.28318f
        val w = size.width
        val h = size.height

        if (effect == "constellation") {
            val maxDist = w * 0.28f
            val pts = Array(seeds.size) { i ->
                val s = seeds[i]
                val x = ((s.baseX + sin(p * twoPi + s.phase) * s.drift + 1f) % 1f) * w
                val y = ((s.baseY + kotlin.math.cos(p * twoPi + s.phase) * s.drift + 1f) % 1f) * h
                Offset(x, y)
            }
            for (i in pts.indices) {
                val a = pts[i]
                for (j in i + 1 until pts.size) {
                    val b = pts[j]
                    val d = hypot(a.x - b.x, a.y - b.y)
                    if (d < maxDist) {
                        val lineAlpha = (1f - d / maxDist) * 0.15f
                        drawLine(
                            color = accentColor.copy(alpha = lineAlpha),
                            start = a,
                            end = b,
                            strokeWidth = 1f
                        )
                    }
                }
                drawCircle(
                    color = accentColor.copy(alpha = seeds[i].alpha * 0.9f),
                    radius = seeds[i].size,
                    center = a
                )
            }
        } else {
            for (s in seeds) {
                when (effect) {
                    "embers" -> {
                        val fy = (s.baseY - p * s.speed + 2f) % 1f
                        val fx = (s.baseX + sin(p * twoPi * 2f + s.phase) * s.drift + 1f) % 1f
                        val pulse = 0.65f + 0.35f * sin(p * twoPi * 4f + s.phase)
                        drawCircle(
                            color = Color(0xFFFFB562).copy(alpha = s.alpha * pulse),
                            radius = s.size,
                            center = Offset(fx * w, fy * h)
                        )
                    }
                    "snow" -> {
                        val fy = (s.baseY + p * s.speed) % 1f
                        val fx = (s.baseX + sin(p * twoPi * 2f + s.phase) * s.drift + 1f) % 1f
                        drawCircle(
                            color = Color.White.copy(alpha = s.alpha * 0.72f),
                            radius = s.size * 0.9f,
                            center = Offset(fx * w, fy * h)
                        )
                    }
                    "rain" -> {
                        val fy = (s.baseY + p * s.speed * 5f) % 1f
                        val fx = (s.baseX - p * s.speed * 0.6f + 2f) % 1f
                        val px = fx * w
                        val py = fy * h
                        drawLine(
                            color = accentColor.copy(alpha = s.alpha * 0.5f),
                            start = Offset(px, py),
                            end = Offset(px - 5f, py + 22f),
                            strokeWidth = 1.25f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}
