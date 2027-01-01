package com.azai.commander.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.azai.commander.R
import com.azai.commander.data.AzaiState
import com.azai.commander.ui.theme.CyberViolet
import com.azai.commander.ui.theme.ElectricCyan
import com.azai.commander.ui.theme.NeonCrimson
import com.azai.commander.ui.theme.SapphireAura
import com.azai.commander.ui.theme.SilverMist
import com.azai.commander.ui.theme.SolarGold
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val EgoistCrimson = Color(0xFFFF1E42)
private val EgoistIceWhite = Color(0xFFF1F5F9)

@Composable
fun AzaiCoreVisualizer(
    state: AzaiState,
    audioLevel: Float,
    visualStyle: String,
    isEgoistMode: Boolean = false,
    size: Dp = 236.dp,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val targetPrimary = if (isEgoistMode) {
        when (state) {
            AzaiState.LISTENING -> EgoistIceWhite
            AzaiState.SPEAKING -> EgoistCrimson
            AzaiState.THINKING -> Color(0xFFE11D48)
            AzaiState.EXECUTING -> SolarGold
            AzaiState.ERROR -> Color(0xFFFF4D4D)
            else -> EgoistCrimson
        }
    } else {
        when (state) {
            AzaiState.LISTENING -> ElectricCyan
            AzaiState.SPEAKING -> NeonCrimson
            AzaiState.THINKING -> CyberViolet
            AzaiState.EXECUTING -> SolarGold
            AzaiState.ERROR -> Color(0xFFFF4D4D)
            else -> SapphireAura
        }
    }
    val targetSecondary = if (isEgoistMode) {
        EgoistIceWhite
    } else {
        ElectricCyan
    }

    val primaryColor by animateColorAsState(targetPrimary, tween(420), label = "primary")
    val secondaryColor by animateColorAsState(targetSecondary, tween(420), label = "secondary")
    val smoothAudio by animateFloatAsState(audioLevel, spring(stiffness = 320f), label = "audio")

    val infinite = rememberInfiniteTransition(label = "egoist_network_core")
    val rotFast by infinite.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (isEgoistMode) 2800 else 3800, easing = LinearEasing)),
        label = "rotFast"
    )
    val rotSlow by infinite.animateFloat(
        initialValue = 360f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(if (isEgoistMode) 6500 else 8400, easing = LinearEasing)),
        label = "rotSlow"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe"
    )
    val shockwave by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (isEgoistMode) 1900 else 2500, easing = LinearEasing)),
        label = "shockwave"
    )
    val emberPhase by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (isEgoistMode) 2400 else 3200, easing = LinearEasing)),
        label = "emberPhase"
    )

    val isActive = state != AzaiState.IDLE || isEgoistMode

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(size)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // 60fps EGOIST NETWORK Neural Core: Synapse Nodes + Shockwaves + Rising Smoke/Motes + Flow Lightning
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val baseR = this.size.minDimension * 0.295f
                val reactiveR = baseR * (1f + smoothAudio * 0.22f + breathe * 0.045f)

                // 1. Deep Ambient Core Aura Glow (Sapphire/Cyan in Normal, Crimson/Ice in Egoist Flow)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.58f + smoothAudio * 0.26f),
                            secondaryColor.copy(alpha = if (isEgoistMode) 0.26f else 0.18f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = reactiveR * 1.88f
                    ),
                    radius = reactiveR * 1.88f,
                    center = Offset(cx, cy)
                )

                // 2. Orbiting EGOIST NETWORK Neural Synapses (8 glowing spokes + traveling data packets)
                val spokeCount = 8
                for (s in 0 until spokeCount) {
                    val spokeAngle = Math.toRadians((s * (360f / spokeCount) + rotSlow * 0.12f).toDouble())
                    val endR = baseR * 1.62f
                    val ex = cx + cos(spokeAngle).toFloat() * endR
                    val ey = cy + sin(spokeAngle).toFloat() * endR

                    // Subtle synapse line
                    drawLine(
                        color = primaryColor.copy(alpha = if (isEgoistMode) 0.34f else 0.22f),
                        start = Offset(cx, cy),
                        end = Offset(ex, ey),
                        strokeWidth = 1.6f
                    )

                    // Traveling neural light packet
                    val packetT = (emberPhase + s * 0.125f) % 1f
                    val px = cx + (ex - cx) * packetT
                    val py = cy + (ey - cy) * packetT
                    drawCircle(
                        color = if (s % 2 == 0) Color.White.copy(alpha = 0.85f) else primaryColor.copy(alpha = 0.9f),
                        radius = 3.2f,
                        center = Offset(px, py)
                    )

                    // Outer neural node dot
                    drawCircle(
                        color = Color(0xFF0A0E17),
                        radius = 6.5f,
                        center = Offset(ex, ey)
                    )
                    drawCircle(
                        color = primaryColor.copy(alpha = if (s % 2 == 0) 0.88f else 0.48f),
                        radius = 6.5f,
                        center = Offset(ex, ey),
                        style = Stroke(width = 1.8f)
                    )
                }

                // 3. Dual Expanding Sonar / Flow Shockwaves
                for (waveIdx in 0..1) {
                    val p = (shockwave + waveIdx * 0.5f) % 1f
                    val pulseR = baseR * (1.05f + p * 0.72f)
                    val pulseAlpha = ((1f - p) * (if (isActive) 0.54f else 0.25f)).coerceIn(0f, 1f)
                    drawCircle(
                        color = if (waveIdx == 0) primaryColor.copy(alpha = pulseAlpha) else secondaryColor.copy(alpha = pulseAlpha * 0.75f),
                        radius = pulseR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.6f * (1f - p * 0.5f))
                    )
                }

                // 4. Rising Flow Motes / Smoke Sparks (16 particles)
                for (m in 0 until 16) {
                    val life = (emberPhase + m * 0.0625f) % 1f
                    val angleSeed = (m * 137.5f + rotSlow * 0.35f) * (PI / 180.0)
                    val spreadR = baseR * (0.82f + (m % 4) * 0.20f)
                    val driftX = sin(life * 2.0 * PI + m).toFloat() * 11f
                    val mx = cx + cos(angleSeed).toFloat() * spreadR + driftX
                    val my = cy + sin(angleSeed).toFloat() * (spreadR * 0.75f) - life * baseR * 0.96f
                    val alpha = (sin(life * PI).toFloat() * (if (isActive) 0.94f else 0.52f)).coerceIn(0f, 1f)
                    val moteRadius = (2.2f + (m % 3) * 1.15f + smoothAudio * 2.2f) * (1f - life * 0.35f)
                    drawCircle(
                        color = when (m % 3) {
                            0 -> primaryColor.copy(alpha = alpha)
                            1 -> secondaryColor.copy(alpha = alpha * 0.88f)
                            else -> Color.White.copy(alpha = alpha * 0.85f)
                        },
                        radius = moteRadius,
                        center = Offset(mx, my)
                    )
                }

                // 5. 72-Point Dual-Layer Harmonic Audio-Reactive Halo
                val wavePath = Path()
                val points = 72
                for (i in 0..points) {
                    val angle = (i.toFloat() / points) * (2.0 * PI)
                    val wave1 = sin(angle * 7.0 + Math.toRadians(rotFast.toDouble() * 2.4)).toFloat()
                    val wave2 = cos(angle * 4.0 - Math.toRadians(rotSlow.toDouble() * 1.8)).toFloat()
                    val r = reactiveR * 1.18f + (wave1 * 0.65f + wave2 * 0.35f) * (5f + smoothAudio * 34f)
                    val x = cx + cos(angle).toFloat() * r
                    val y = cy + sin(angle).toFloat() * r
                    if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                }
                wavePath.close()
                drawPath(wavePath, color = primaryColor.copy(alpha = 0.25f), style = Stroke(width = 7.5f))
                drawPath(wavePath, color = primaryColor.copy(alpha = 0.82f), style = Stroke(width = 2.6f))

                // 6. Crackling Flow Lightning Arcs (Always vivid in Egoist Mode or Active Voice)
                if (isActive || smoothAudio > 0.08f) {
                    val boltCount = if (isEgoistMode || smoothAudio > 0.25f) 5 else 3
                    for (b in 0 until boltCount) {
                        val startDeg = rotFast * (1.45f + b * 0.25f) + b * (360f / boltCount)
                        val boltPath = Path()
                        val segments = 5
                        for (s in 0..segments) {
                            val t = s.toFloat() / segments
                            val deg = startDeg + t * 44f
                            val rad = Math.toRadians(deg.toDouble())
                            val jitter = if (s == 0 || s == segments) 0f else {
                                sin((rotFast * 0.16f + b * 3.1f + s * 2.7f).toDouble()).toFloat() * (10f + smoothAudio * 18f)
                            }
                            val br = baseR * 1.28f + jitter
                            val bx = cx + cos(rad).toFloat() * br
                            val by = cy + sin(rad).toFloat() * br
                            if (s == 0) boltPath.moveTo(bx, by) else boltPath.lineTo(bx, by)
                        }
                        drawPath(boltPath, color = primaryColor.copy(alpha = 0.48f), style = Stroke(width = 5f, cap = StrokeCap.Round))
                        drawPath(boltPath, color = Color.White.copy(alpha = 0.90f), style = Stroke(width = 1.7f, cap = StrokeCap.Round))
                    }
                }

                // 7. Triple Counter-Rotating Cyber Energy Rings
                val outerArcR = baseR * 1.38f
                drawArc(
                    color = primaryColor.copy(alpha = 0.92f),
                    startAngle = rotFast,
                    sweepAngle = 118f,
                    useCenter = false,
                    topLeft = Offset(cx - outerArcR, cy - outerArcR),
                    size = Size(outerArcR * 2f, outerArcR * 2f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = secondaryColor.copy(alpha = 0.80f),
                    startAngle = rotFast + 185f,
                    sweepAngle = 86f,
                    useCenter = false,
                    topLeft = Offset(cx - outerArcR, cy - outerArcR),
                    size = Size(outerArcR * 2f, outerArcR * 2f),
                    style = Stroke(width = 3.6f, cap = StrokeCap.Round)
                )

                val innerArcR = baseR * 1.11f
                drawArc(
                    color = SilverMist.copy(alpha = 0.72f),
                    startAngle = rotSlow + 40f,
                    sweepAngle = 84f,
                    useCenter = false,
                    topLeft = Offset(cx - innerArcR, cy - innerArcR),
                    size = Size(innerArcR * 2f, innerArcR * 2f),
                    style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                )

                // 8. Pure Plasma Core mode if user switches to ORB
                if (visualStyle == "ORB") {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, primaryColor, secondaryColor.copy(alpha = 0.75f), Color(0xFF05060A)),
                            center = Offset(cx, cy),
                            radius = reactiveR
                        ),
                        radius = reactiveR,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.95f),
                        radius = reactiveR * (0.25f + smoothAudio * 0.15f),
                        center = Offset(cx, cy)
                    )
                }
            }

            // Live Morphing Nagi Mood Portrait (OG Nagi in Normal Mode <-> Awakened Flow Nagi in Egoist Mode!)
            if (visualStyle != "ORB") {
                val portraitScale = 1f + smoothAudio * 0.08f + breathe * 0.026f
                val avatarRes = if (isEgoistMode) R.drawable.azai_nagi_egoist else R.drawable.azai_nagi_avatar
                Image(
                    painter = painterResource(id = avatarRes),
                    contentDescription = if (isEgoistMode) "AZAI Egoist Flow Core" else "AZAI Nagi Core",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(size * 0.59f)
                        .scale(portraitScale)
                        .clip(CircleShape)
                        .border(
                            width = 2.6.dp,
                            brush = Brush.sweepGradient(listOf(primaryColor, Color.White, secondaryColor, primaryColor)),
                            shape = CircleShape
                        )
                )
            }
        }

        // 20-Bar Mirrored Neon Audio Spectrum Equalizer
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .height(22.dp)
        ) {
            val bars = 20
            val gap = 4.5f
            val barW = (this.size.width - gap * (bars - 1)) / bars
            val midY = this.size.height / 2f
            for (i in 0 until bars) {
                val centerWeight = 1f - (abs(i - (bars - 1) / 2f) / (bars / 2f)) * 0.52f
                val wave = abs(sin(Math.toRadians((rotFast * 2.8f + i * 24f).toDouble()))).toFloat()
                val level = if (state == AzaiState.IDLE && !isEgoistMode) {
                    (0.16f + 0.10f * wave) * centerWeight
                } else {
                    (0.24f + (smoothAudio.coerceAtLeast(if (isEgoistMode) 0.30f else 0f)) * 0.85f * wave) * centerWeight
                }
                val h = (this.size.height * level).coerceIn(4f, this.size.height)
                val x = i * (barW + gap)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.88f),
                            if (i % 2 == 0) primaryColor else secondaryColor
                        ),
                        startY = midY - h / 2f,
                        endY = midY + h / 2f
                    ),
                    topLeft = Offset(x, midY - h / 2f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
    }
}
