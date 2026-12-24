package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.JarvisCoreState
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.ReactorBlue
import com.example.ui.theme.ReactorTeal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun JarvisCoreOrb(
    state: JarvisCoreState,
    rmsLevel: Float,
    size: Dp,
    contentDescriptionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "jarvis_core_orb"
) {
    val primaryColor by animateColorAsState(
        targetValue = when (state) {
            JarvisCoreState.IDLE -> ArcCyan
            JarvisCoreState.LISTENING -> ReactorTeal
            JarvisCoreState.THINKING -> PulseAmber
            JarvisCoreState.SPEAKING -> ArcCyanSoft
            JarvisCoreState.ERROR -> AlertCoral
        },
        animationSpec = tween(durationMillis = 360),
        label = "orb_primary_color"
    )

    val secondaryColor by animateColorAsState(
        targetValue = when (state) {
            JarvisCoreState.IDLE -> ReactorBlue
            JarvisCoreState.LISTENING -> ArcCyan
            JarvisCoreState.THINKING -> ArcCyan
            JarvisCoreState.SPEAKING -> ReactorBlue
            JarvisCoreState.ERROR -> PulseAmber
        },
        animationSpec = tween(durationMillis = 360),
        label = "orb_secondary_color"
    )

    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "orb_rms"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_orb_transition")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    JarvisCoreState.THINKING -> 2600
                    JarvisCoreState.LISTENING -> 6500
                    JarvisCoreState.SPEAKING -> 4800
                    else -> 14000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_rotation"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    JarvisCoreState.THINKING -> 1900
                    JarvisCoreState.LISTENING -> 4200
                    JarvisCoreState.SPEAKING -> 3200
                    else -> 9800
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_rotation"
    )

    val breathe by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    JarvisCoreState.SPEAKING -> 620
                    JarvisCoreState.LISTENING -> 900
                    JarvisCoreState.THINKING -> 750
                    else -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_breathe"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .testTag(testTag)
            .semantics {
                contentDescription = contentDescriptionText
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = primaryColor),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val minDim = this.size.minDimension
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseRadius = minDim * 0.46f
            val voiceBoost = if (state == JarvisCoreState.LISTENING) smoothRms * 0.14f else 0f
            val speakBoost = if (state == JarvisCoreState.SPEAKING) breathe * 0.09f else 0f
            val idleBoost = if (state == JarvisCoreState.IDLE) breathe * 0.04f else 0f
            val dynamicScale = 1f + voiceBoost + speakBoost + idleBoost

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f + breathe * 0.12f),
                        secondaryColor.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = minDim * 0.50f
                ),
                radius = minDim * 0.50f,
                center = center
            )

            // Outer telemetry ticks ring
            rotate(degrees = outerRotation * 0.5f, pivot = center) {
                val tickOuter = baseRadius * 0.99f
                val tickCount = 36
                for (i in 0 until tickCount) {
                    val angleRad = (i * (360.0 / tickCount)) * (PI / 180.0)
                    val isMajor = i % 3 == 0
                    val innerR = if (isMajor) tickOuter - minDim * 0.04f else tickOuter - minDim * 0.018f
                    val start = Offset(
                        x = center.x + (cos(angleRad) * innerR).toFloat(),
                        y = center.y + (sin(angleRad) * innerR).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (cos(angleRad) * tickOuter).toFloat(),
                        y = center.y + (sin(angleRad) * tickOuter).toFloat()
                    )
                    drawLine(
                        color = primaryColor.copy(alpha = if (isMajor) 0.72f else 0.26f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) minDim * 0.010f else minDim * 0.005f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Primary segmented arc ring
            rotate(degrees = outerRotation, pivot = center) {
                val r = baseRadius * 0.82f
                val stroke = Stroke(width = minDim * 0.022f, cap = StrokeCap.Round)
                val topLeft = Offset(center.x - r, center.y - r)
                val arcSize = Size(r * 2f, r * 2f)
                val sweeps = listOf(0f to 68f, 96f to 52f, 180f to 74f, 282f to 48f)
                sweeps.forEachIndexed { idx, (start, sweep) ->
                    drawArc(
                        color = if (idx % 2 == 0) primaryColor else secondaryColor.copy(alpha = 0.82f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke
                    )
                }
            }

            // Counter-rotating inner precision arcs
            rotate(degrees = innerRotation, pivot = center) {
                val r = baseRadius * 0.63f * (0.96f + (voiceBoost + speakBoost) * 0.35f)
                val stroke = Stroke(width = minDim * 0.015f, cap = StrokeCap.Round)
                val topLeft = Offset(center.x - r, center.y - r)
                val arcSize = Size(r * 2f, r * 2f)
                for (i in 0 until 3) {
                    drawArc(
                        color = primaryColor.copy(alpha = 0.85f),
                        startAngle = i * 120f + 12f,
                        sweepAngle = 72f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = stroke
                    )
                }
            }

            // Thin glass containment circle
            drawCircle(
                color = primaryColor.copy(alpha = 0.35f),
                radius = baseRadius * 0.50f * dynamicScale,
                center = center,
                style = Stroke(width = minDim * 0.008f)
            )

            // Reactive energy equalizer ring while speaking or listening
            if (state == JarvisCoreState.LISTENING || state == JarvisCoreState.SPEAKING) {
                val pulseBars = 24
                val innerBase = baseRadius * 0.50f
                for (i in 0 until pulseBars) {
                    val angle = i * (360.0 / pulseBars) * (PI / 180.0)
                    val wave = ((sin(angle * 4.0 + outerRotation * 0.08) + 1.0) * 0.5).toFloat()
                    val amplitude = if (state == JarvisCoreState.LISTENING) {
                        0.03f + (smoothRms * 0.14f * (0.5f + wave * 0.7f))
                    } else {
                        0.03f + (breathe * 0.11f * (0.4f + wave * 0.8f))
                    }
                    val outerBar = innerBase + minDim * amplitude
                    drawLine(
                        color = primaryColor.copy(alpha = 0.78f),
                        start = Offset(
                            center.x + (cos(angle) * innerBase).toFloat(),
                            center.y + (sin(angle) * innerBase).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(angle) * outerBar).toFloat(),
                            center.y + (sin(angle) * outerBar).toFloat()
                        ),
                        strokeWidth = minDim * 0.014f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Luminous reactor core sphere
            val coreRadius = baseRadius * 0.38f * dynamicScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White,
                        primaryColor,
                        secondaryColor.copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius * 1.15f
                ),
                radius = coreRadius * 1.15f,
                center = center
            )

            // Crisp 4-point diamond energy spark at center
            val sparkR = coreRadius * 0.52f
            val innerSparkR = sparkR * 0.28f
            val diamondPath = Path().apply {
                moveTo(center.x, center.y - sparkR)
                lineTo(center.x + innerSparkR, center.y - innerSparkR)
                lineTo(center.x + sparkR, center.y)
                lineTo(center.x + innerSparkR, center.y + innerSparkR)
                lineTo(center.x, center.y + sparkR)
                lineTo(center.x - innerSparkR, center.y + innerSparkR)
                lineTo(center.x - sparkR, center.y)
                lineTo(center.x - innerSparkR, center.y - innerSparkR)
                close()
            }
            drawPath(
                path = diamondPath,
                color = Color.White.copy(alpha = 0.94f)
            )
        }
    }
}
