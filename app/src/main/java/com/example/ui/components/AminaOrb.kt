package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AminaTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class OrbVisualState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

@Composable
fun AminaOrb(
    state: OrbVisualState,
    modifier: Modifier = Modifier,
    size: Dp = 200.dp,
    amplitude: Float = 0f,
    onClick: (() -> Unit)? = null
) {
    val colors = AminaTheme.colors
    val infinite = rememberInfiniteTransition(label = "amina_orb_transition")

    val breath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbVisualState.IDLE -> 2800
                    OrbVisualState.LISTENING -> 900
                    OrbVisualState.THINKING -> 1200
                    OrbVisualState.SPEAKING -> 680
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_breath"
    )

    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    OrbVisualState.IDLE -> 11000
                    OrbVisualState.LISTENING -> 4200
                    OrbVisualState.THINKING -> 2200
                    OrbVisualState.SPEAKING -> 5000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_orbit"
    )

    val ripplePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_ripple"
    )

    val smoothAmp by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 260f),
        label = "orb_amp"
    )

    val desc = stringResource(R.string.cd_amina_orb)
    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    } else Modifier

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = desc }
            .then(clickMod),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val baseRadius = minOf(w, h) * 0.27f
            val dynamicBoost = when (state) {
                OrbVisualState.LISTENING -> smoothAmp * baseRadius * 0.26f
                OrbVisualState.SPEAKING -> (0.06f + smoothAmp * 0.2f) * baseRadius
                OrbVisualState.THINKING -> baseRadius * 0.06f
                OrbVisualState.IDLE -> 0f
            }
            val coreRadius = baseRadius * breath + dynamicBoost

            // 1. Deep outer atmospheric bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.accentCyan.copy(alpha = if (state == OrbVisualState.IDLE) 0.28f else 0.42f),
                        colors.accentBlue.copy(alpha = 0.20f),
                        colors.accentPurple.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minOf(w, h) * 0.50f
                ),
                radius = minOf(w, h) * 0.50f,
                center = center
            )

            // 2. Reactive sonar / pulse halos
            if (state != OrbVisualState.IDLE) {
                val r1 = coreRadius * (1.22f + ripplePhase * 0.58f)
                val r2 = coreRadius * (1.22f + ((ripplePhase + 0.5f) % 1f) * 0.58f)
                drawCircle(
                    color = colors.accentCyan.copy(alpha = (1f - ripplePhase) * 0.48f),
                    radius = r1,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = colors.accentPurple.copy(alpha = (1f - ((ripplePhase + 0.5f) % 1f)) * 0.38f),
                    radius = r2,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            // 3. Tilted gyroscopic orbital rings
            rotate(degrees = orbitAngle, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            colors.accentCyan.copy(alpha = 0.85f),
                            colors.accentBlue.copy(alpha = 0.7f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 210f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius * 1.48f, center.y - baseRadius * 1.15f),
                    size = Size(baseRadius * 2.96f, baseRadius * 2.30f),
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            rotate(degrees = -orbitAngle * 1.3f + 58f, pivot = center) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            colors.accentPurple.copy(alpha = 0.9f),
                            colors.accentMagenta.copy(alpha = 0.65f),
                            Color.Transparent
                        ),
                        center = center
                    ),
                    startAngle = 20f,
                    sweepAngle = 190f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseRadius * 1.36f, center.y - baseRadius * 1.56f),
                    size = Size(baseRadius * 2.72f, baseRadius * 3.12f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 4. Orbiting luminous nodes
            val particleCount = if (state == OrbVisualState.THINKING) 6 else 4
            for (i in 0 until particleCount) {
                val angleRad = ((orbitAngle + i * (360f / particleCount)) * PI / 180.0).toFloat()
                val px = center.x + cos(angleRad) * baseRadius * 1.44f
                val py = center.y + sin(angleRad) * baseRadius * 1.44f
                drawCircle(
                    color = if (i % 2 == 0) colors.accentCyan else colors.accentPurple,
                    radius = (3.0f + if (state == OrbVisualState.THINKING) 1.2f else 0f).dp.toPx(),
                    center = Offset(px, py)
                )
            }

            // 5. 3D Core Sphere with layered cyan -> blue -> purple shading
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFE0FCFF),
                        colors.accentCyan,
                        colors.accentBlue,
                        colors.accentPurple,
                        Color(0xFF1A0F4D)
                    ),
                    center = Offset(center.x - coreRadius * 0.28f, center.y - coreRadius * 0.28f),
                    radius = coreRadius * 1.32f
                ),
                radius = coreRadius,
                center = center
            )

            // 6. Specular energy swirl inside the glass sphere
            rotate(degrees = orbitAngle * 0.6f, pivot = center) {
                drawArc(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.65f),
                            colors.accentCyan.copy(alpha = 0.1f),
                            Color.Transparent
                        )
                    ),
                    startAngle = 195f,
                    sweepAngle = 115f,
                    useCenter = false,
                    topLeft = Offset(center.x - coreRadius * 0.78f, center.y - coreRadius * 0.78f),
                    size = Size(coreRadius * 1.56f, coreRadius * 1.56f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // 7. Crisp rim highlight
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.75f),
                        colors.accentCyan.copy(alpha = 0.35f),
                        colors.accentPurple.copy(alpha = 0.65f)
                    ),
                    start = Offset(center.x - coreRadius, center.y - coreRadius),
                    end = Offset(center.x + coreRadius, center.y + coreRadius)
                ),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
            )

            // 8. Top-left glossy dot reflection
            drawCircle(
                color = Color.White.copy(alpha = 0.65f),
                radius = coreRadius * 0.16f,
                center = Offset(center.x - coreRadius * 0.32f, center.y - coreRadius * 0.34f)
            )
        }
    }
}
