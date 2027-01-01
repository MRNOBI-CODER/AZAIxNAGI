package com.azai.commander.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.BatteryManager
import android.widget.Toast
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azai.commander.AzaiApp
import com.azai.commander.R
import com.azai.commander.data.AzaiConfig
import com.azai.commander.data.AzaiState
import com.azai.commander.data.AzaiStateBus
import com.azai.commander.services.AzaiAccessibilityService
import com.azai.commander.ui.theme.CharcoalBg
import com.azai.commander.ui.theme.ElectricCyan
import com.azai.commander.ui.theme.EmeraldOk
import com.azai.commander.ui.theme.GlassBorder
import com.azai.commander.ui.theme.NeonCrimson
import com.azai.commander.ui.theme.SapphireAura
import com.azai.commander.ui.theme.SilverMist
import com.azai.commander.ui.theme.SolarGold
import com.azai.commander.ui.theme.SurfaceCard
import com.azai.commander.ui.theme.TextMuted
import com.azai.commander.ui.theme.TextPrimary
import com.azai.commander.ui.theme.VelvetCrimson
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val CrimsonFlow = Color(0xFFFF1E42)
private val DeepVoid = Color(0xFF040508)
private val DeepCrimsonVoid = Color(0xFF140308)

private data class OrbitNodeSpec(
    val id: String,
    val label: String,
    val angleDeg: Double,
    val icon: ImageVector,
    val isActive: Boolean,
    val onClick: () -> Unit
)

@Composable
fun HomeHudScreen(
    onToggleLive: () -> Unit,
    onToggleVision: () -> Unit,
    onToggleOverlay: () -> Unit,
    onSendText: (String) -> Unit
) {
    val state by AzaiStateBus.state.collectAsState()
    val subtitle by AzaiStateBus.statusSubtitle.collectAsState()
    val audioLevel by AzaiStateBus.audioLevel.collectAsState()
    val isLive by AzaiStateBus.isLiveConnected.collectAsState()
    val isVision by AzaiStateBus.isScreenVisionOn.collectAsState()
    val isOverlay by AzaiStateBus.isOverlayShowing.collectAsState()
    val isEgoistMode by AzaiStateBus.isEgoistMode.collectAsState()
    val pendingConfirm by AzaiStateBus.pendingConfirmation.collectAsState()
    val config by AzaiApp.instance.preferences.configFlow.collectAsState(initial = AzaiConfig())
    val messages by AzaiApp.instance.database.dao().observeMessages().collectAsState(initial = emptyList())

    val scope = rememberCoroutineScope()
    val activityCtx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var inputText by remember { mutableStateOf("") }
    var showChatDrawer by remember { mutableStateOf(false) }
    var showThoughtsDrawer by remember { mutableStateOf(false) }
    var chatSearchQuery by remember { mutableStateOf("") }
    val thinkDeeper by AzaiStateBus.thinkDeeperMode.collectAsState()
    val pttMode by AzaiStateBus.pushToTalkMode.collectAsState()
    val pttPressed by AzaiStateBus.pttPressed.collectAsState()
    val thoughtsLog by AzaiStateBus.thoughtsLog.collectAsState()
    val batteryPct = remember(state) {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 1..100 }
    }

    val primaryAccent by animateColorAsState(
        targetValue = if (isEgoistMode) CrimsonFlow else ElectricCyan,
        animationSpec = tween(420),
        label = "primaryAccent"
    )
    val secondaryAccent by animateColorAsState(
        targetValue = if (isEgoistMode) Color(0xFFF1F5F9) else SapphireAura,
        animationSpec = tween(420),
        label = "secondaryAccent"
    )
    val bgTop by animateColorAsState(
        targetValue = if (isEgoistMode) DeepCrimsonVoid else Color(0xFF071020),
        animationSpec = tween(550),
        label = "bgTop"
    )

    val smoothAudio by animateFloatAsState(audioLevel, spring(stiffness = 280f), label = "audio")
    val infinite = rememberInfiniteTransition(label = "egoist_neural_os")
    val rotFast by infinite.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (isEgoistMode) 3000 else 4400, easing = LinearEasing)),
        label = "rotFast"
    )
    val rotSlow by infinite.animateFloat(
        initialValue = 360f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "rotSlow"
    )
    val pulsePhase by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (isEgoistMode) 1800 else 2500, easing = LinearEasing)),
        label = "pulsePhase"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe"
    )

    val orbitNodes = listOf(
        OrbitNodeSpec("voice", if (isLive) "Live On" else "Voice", -142.0, if (isLive) Icons.Default.Mic else Icons.Default.MicOff, isLive, onToggleLive),
        OrbitNodeSpec("vision", "Vision", -104.0, Icons.Default.RemoveRedEye, isVision, onToggleVision),
        OrbitNodeSpec("focus", "Focus", -66.0, Icons.Default.Bolt, isEgoistMode, {
            onSendText("25 minute egoist focus lock in start kar aur silent kar de")
        }),
        OrbitNodeSpec("egoist", "Egoist", -28.0, Icons.Default.Whatshot, isEgoistMode, {
            AzaiStateBus.setEgoistMode(!isEgoistMode)
        }),
        OrbitNodeSpec("power", "Power", 24.0, Icons.Default.PowerSettingsNew, false, {
            val acc = AzaiAccessibilityService.instance
            if (acc != null) {
                acc.performNav("POWER_MENU")
                AzaiStateBus.setState(AzaiState.EXECUTING, "Power Off / Restart menu opened")
            } else {
                AzaiStateBus.setState(AzaiState.ERROR, "Enable Accessibility in Powers tab for Power Control")
            }
        }),
        OrbitNodeSpec("lock", "Lock", 156.0, Icons.Default.Lock, false, {
            val acc = AzaiAccessibilityService.instance
            if (acc != null) {
                acc.performNav("LOCK_SCREEN")
            } else {
                AzaiStateBus.setState(AzaiState.ERROR, "Enable Accessibility in Powers tab for Screen Lock")
            }
        }),
        OrbitNodeSpec("float", "Minimize", 122.0, Icons.Default.PictureInPictureAlt, isOverlay, {
            onToggleOverlay()
            if (!isOverlay) {
                (activityCtx as? Activity)?.moveTaskToBack(true)
            }
        }),
        OrbitNodeSpec("wake", "Wake", 58.0, Icons.Default.Hearing, config.wakeWordEnabled, {
            scope.launch {
                AzaiApp.instance.preferences.update { it.copy(wakeWordEnabled = !it.wakeWordEnabled) }
            }
        })
    )

    val latestUserMsg = messages.firstOrNull { it.sender == "USER" }?.text
    val latestAiMsg = messages.firstOrNull { it.sender != "USER" }?.text

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(bgTop, DeepVoid, Color.Black),
                    radius = 1200f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. ULTRA-MINIMAL EGOIST NETWORK TELEMETRY HEADER (Zero Emojis)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "𝐄ɢᴏɪsᴛ 𝐍ᴇᴛᴡᴏʀᴋ",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp,
                            color = if (isEgoistMode) CrimsonFlow else SilverMist
                        )
                        Text(
                            text = "  /  ",
                            fontSize = 11.sp,
                            color = TextMuted.copy(alpha = 0.5f)
                        )
                        Text(
                            text = "𝐀ᴢᴀɪ",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isLive) EmeraldOk else primaryAccent)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = (if (isEgoistMode) "8 nodes active • EGOIST FLOW" else "8 nodes active • LIVE") + (batteryPct?.let { " • $it%" } ?: ""),
                            fontSize = 10.sp,
                            color = TextMuted
                        )
                    }
                }

                // Right Controls: Normal/Egoist Pill + Orb Toggle + History Drawer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF0E1118).copy(alpha = 0.88f))
                            .border(1.dp, primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                AzaiStateBus.setEgoistMode(!isEgoistMode)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Mode Switch",
                            tint = primaryAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (isEgoistMode) "𝐄ɢᴏɪsᴛ" else "𝐍ᴏʀᴍᴀʟ",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0E1118).copy(alpha = 0.88f))
                            .border(1.dp, GlassBorder, CircleShape)
                            .clickable {
                                scope.launch {
                                    AzaiApp.instance.preferences.update {
                                        it.copy(visualStyle = if (it.visualStyle == "ORB") "NAGI" else "ORB")
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (config.visualStyle == "ORB") Icons.Default.AutoAwesome else Icons.Default.Face,
                            contentDescription = "Core Mode",
                            tint = primaryAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0E1118).copy(alpha = 0.88f))
                            .border(1.dp, GlassBorder, CircleShape)
                            .clickable { showChatDrawer = !showChatDrawer },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Chat History",
                            tint = SilverMist,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            // 2. MASSIVE FULL-STAGE INTERACTIVE EGOIST NETWORK ORBITAL DASHBOARD
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val density = LocalDensity.current
                val stageW = with(density) { maxWidth.toPx() }
                val stageH = with(density) { maxHeight.toPx() }
                val cx = stageW / 2f
                val cy = stageH / 2f
                val rx = (stageW * 0.345f).coerceIn(102f, stageW * 0.36f)
                val ry = (stageH * 0.345f).coerceIn(105f, stageH * 0.37f)
                val coreRadiusPx = (minOf(stageW, stageH) * 0.165f).coerceIn(90f, 148f)
                val isActive = state != AzaiState.IDLE || isEgoistMode

                // 60fps Living Neural Particle Core + Curved Synapses + Traveling Packets + Flow Lightning
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Ambient Volumetric Core Glow
                    val glowR = coreRadiusPx * (2.25f + smoothAudio * 0.55f + breathe * 0.12f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryAccent.copy(alpha = 0.42f + smoothAudio * 0.28f),
                                secondaryAccent.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = glowR
                        ),
                        radius = glowR,
                        center = Offset(cx, cy)
                    )

                    // Curved Glowing Neural Synapses to Every Orbiting Node
                    orbitNodes.forEachIndexed { idx, node ->
                        val rad = Math.toRadians(node.angleDeg)
                        val nx = cx + cos(rad).toFloat() * rx
                        val ny = cy + sin(rad).toFloat() * ry
                        val wobble = sin(Math.toRadians((rotFast * 0.6f + idx * 45f).toDouble())).toFloat() * 18f
                        val midX = (cx + nx) / 2f + wobble
                        val midY = (cy + ny) / 2f - wobble * 0.6f

                        val synapsePath = Path().apply {
                            moveTo(cx, cy)
                            quadraticTo(midX, midY, nx, ny)
                        }
                        drawPath(
                            path = synapsePath,
                            color = primaryAccent.copy(alpha = if (node.isActive) 0.58f else 0.18f),
                            style = Stroke(width = if (node.isActive) 2.6f else 1.4f)
                        )

                        // Traveling glowing data packet along the Bezier synapse
                        val t = (pulsePhase + idx * 0.125f) % 1f
                        val inv = 1f - t
                        val px = inv * inv * cx + 2f * inv * t * midX + t * t * nx
                        val py = inv * inv * cy + 2f * inv * t * midY + t * t * ny
                        drawCircle(
                            color = if (node.isActive) Color.White else primaryAccent.copy(alpha = 0.78f),
                            radius = if (node.isActive) 4.2f else 2.6f,
                            center = Offset(px, py)
                        )
                    }

                    // Dual Expanding Sonar / Flow Shockwaves
                    for (w in 0..1) {
                        val p = (pulsePhase + w * 0.5f) % 1f
                        val wr = coreRadiusPx * (1.05f + p * 0.95f)
                        val alpha = ((1f - p) * (if (isActive) 0.45f else 0.22f)).coerceIn(0f, 1f)
                        drawCircle(
                            color = if (w == 0) primaryAccent.copy(alpha = alpha) else secondaryAccent.copy(alpha = alpha * 0.7f),
                            radius = wr,
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.2f * (1f - p * 0.5f))
                        )
                    }

                    // 90 Living 3D-Projected Spherical Core Particles (Just like the reference video!)
                    val rotYRad = Math.toRadians(rotFast.toDouble())
                    for (i in 0 until 90) {
                        val phi = ((i * 137.508) % 180.0) * (PI / 180.0)
                        val theta = ((i * 29.0) % 360.0) * (PI / 180.0) + rotYRad * (if (i % 2 == 0) 1.0 else -0.65)
                        val r = coreRadiusPx * (0.86f + (i % 5) * 0.085f + smoothAudio * 0.24f)
                        val x0 = r * sin(phi).toFloat() * cos(theta).toFloat()
                        val y0 = r * cos(phi).toFloat()
                        val z0 = r * sin(phi).toFloat() * sin(theta).toFloat()
                        val depth = ((z0 + coreRadiusPx * 1.4f) / (coreRadiusPx * 2.8f)).coerceIn(0.15f, 1f)
                        drawCircle(
                            color = if (depth > 0.74f) Color.White.copy(alpha = depth * 0.85f)
                            else primaryAccent.copy(alpha = depth * 0.82f),
                            radius = (1.6f + depth * 2.4f),
                            center = Offset(cx + x0, cy + y0)
                        )
                    }

                    // Crackling Flow Lightning Arcs (Active or Egoist Mode)
                    if (isActive || smoothAudio > 0.08f) {
                        val bolts = if (isEgoistMode) 5 else 3
                        for (b in 0 until bolts) {
                            val startDeg = rotFast * (1.35f + b * 0.22f) + b * (360f / bolts)
                            val boltPath = Path()
                            for (s in 0..5) {
                                val rad = Math.toRadians((startDeg + s * 9f).toDouble())
                                val jitter = if (s == 0 || s == 5) 0f else {
                                    sin((rotFast * 0.16f + b * 3.1f + s * 2.7f).toDouble()).toFloat() * (10f + smoothAudio * 18f)
                                }
                                val rr = coreRadiusPx * 1.15f + jitter
                                val bx = cx + cos(rad).toFloat() * rr
                                val by = cy + sin(rad).toFloat() * rr
                                if (s == 0) boltPath.moveTo(bx, by) else boltPath.lineTo(bx, by)
                            }
                            drawPath(boltPath, color = primaryAccent.copy(alpha = 0.45f), style = Stroke(width = 4.5f, cap = StrokeCap.Round))
                            drawPath(boltPath, color = Color.White.copy(alpha = 0.90f), style = Stroke(width = 1.6f, cap = StrokeCap.Round))
                        }
                    }

                    // Pure Plasma Orb Core if ORB selected
                    if (config.visualStyle == "ORB") {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White, primaryAccent, secondaryAccent.copy(alpha = 0.65f), DeepVoid),
                                center = Offset(cx, cy),
                                radius = coreRadiusPx * (0.95f + smoothAudio * 0.16f)
                            ),
                            radius = coreRadiusPx * (0.95f + smoothAudio * 0.16f),
                            center = Offset(cx, cy)
                        )
                    }
                }

                // 8 REAL CLICKABLE ORBITING GLASS TOOL NODES
                val nodeSizePx = with(density) { 46.dp.toPx() }
                orbitNodes.forEach { node ->
                    val rad = Math.toRadians(node.angleDeg)
                    val nx = cx + cos(rad).toFloat() * rx
                    val ny = cy + sin(rad).toFloat() * ry

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    (nx - nodeSizePx / 2f).roundToInt(),
                                    (ny - nodeSizePx / 2f).roundToInt()
                                )
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    node.onClick()
                                }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (node.isActive) primaryAccent.copy(alpha = 0.18f)
                                    else Color(0xFF0C1018).copy(alpha = 0.90f)
                                )
                                .border(
                                    width = if (node.isActive) 1.4.dp else 1.dp,
                                    color = if (node.isActive) primaryAccent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = node.icon,
                                contentDescription = node.label,
                                tint = if (node.isActive) Color.White else SilverMist.copy(alpha = 0.78f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = node.label,
                            fontSize = 9.5.sp,
                            fontWeight = if (node.isActive) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (node.isActive) Color.White else TextMuted
                        )
                    }
                }

                // CENTRAL MORPHING NAGI CORE (OG Nagi <-> Awakened Flow Nagi)
                val coreDp = with(density) { (coreRadiusPx * 1.62f).toDp() }
                val portraitScale = 1f + smoothAudio * 0.08f + breathe * 0.025f
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box(
                        modifier = Modifier
                            .size(coreDp)
                            .scale(portraitScale)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleLive()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (config.visualStyle != "ORB") {
                            Crossfade(targetState = isEgoistMode, animationSpec = tween(420), label = "nagi_morph") { ego ->
                                val avatarRes = if (ego) R.drawable.azai_nagi_egoist else R.drawable.azai_nagi_avatar
                                Image(
                                    painter = painterResource(id = avatarRes),
                                    contentDescription = "AZAI Core",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .border(
                                            width = (2.2f + smoothAudio * 2.2f).dp,
                                            color = primaryAccent.copy(alpha = 0.85f),
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ObsidianBg.copy(alpha = 0.84f))
                            .border(
                                width = 1.dp,
                                color = if (isLive) primaryAccent.copy(alpha = 0.55f) else SilverMist.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(50)
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isLive) "LISTENING..." else "TAP TO TALK",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.6.sp,
                            color = if (isLive) primaryAccent else SilverMist.copy(alpha = 0.82f)
                        )
                    }
                }
            }

            // Optional Pending Confirmation Card
            pendingConfirm?.let { req ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .border(1.dp, SolarGold.copy(alpha = 0.7f), RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = SolarGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(req.title, color = SolarGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(req.description, color = TextPrimary, fontSize = 11.5.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { AzaiStateBus.resolveConfirmation(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldOk),
                                modifier = Modifier.weight(1f)
                            ) { Text("Confirm", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = { AzaiStateBus.resolveConfirmation(false) },
                                modifier = Modifier.weight(1f)
                            ) { Text("Cancel", color = NeonCrimson, fontSize = 12.sp) }
                        }
                    }
                }
            }

            // 2.5 ULTRA-COMPACT TACTICAL STRIP (Think Deeper | Noisy-Room PTT | Live Thoughts)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Think Deeper Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (thinkDeeper) primaryAccent.copy(alpha = 0.22f) else Color(0xFF0E1118).copy(alpha = 0.85f))
                        .border(1.dp, if (thinkDeeper) primaryAccent else GlassBorder, RoundedCornerShape(50))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            AzaiStateBus.setThinkDeeperMode(!thinkDeeper)
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (thinkDeeper) "DEEP • ON" else "DEEP",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = if (thinkDeeper) Color.White else TextMuted
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Push-to-Talk (Noisy Room) Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (pttMode) SolarGold.copy(alpha = 0.20f) else Color(0xFF0E1118).copy(alpha = 0.85f))
                        .border(1.dp, if (pttMode) SolarGold else GlassBorder, RoundedCornerShape(50))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            AzaiStateBus.setPushToTalkMode(!pttMode)
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (pttMode) "PTT • ON" else "HANDS-FREE",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = if (pttMode) SolarGold else TextMuted
                    )
                }

                Spacer(Modifier.width(8.dp))

                // Live Thoughts / Reminders Sheet Button
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF0E1118).copy(alpha = 0.85f))
                        .border(1.dp, if (thoughtsLog.isNotEmpty()) primaryAccent.copy(alpha = 0.45f) else GlassBorder, RoundedCornerShape(50))
                        .clickable { showThoughtsDrawer = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "THOUGHTS (${thoughtsLog.size})",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = SilverMist
                    )
                }
            }

            // Hold-to-Speak PTT Bar (only visible when PTT Mode is ON)
            if (pttMode) {
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .clip(RoundedCornerShape(50))
                        .background(if (pttPressed) primaryAccent.copy(alpha = 0.35f) else CharcoalBg)
                        .border(1.2.dp, if (pttPressed) Color.White else primaryAccent.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    AzaiStateBus.setPttPressed(true)
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        AzaiStateBus.setPttPressed(false)
                                    }
                                }
                            )
                        }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (pttPressed) "SPEAKING • RELEASE TO MUTE" else "HOLD TO SPEAK (NOISY ROOM MODE)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = if (pttPressed) Color.White else primaryAccent
                    )
                }
            }

            // 3. CENTERED CINEMATIC LIVE SUBTITLE TRANSCRIPT (Reference Video Style)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showChatDrawer = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (!latestUserMsg.isNullOrBlank()) {
                    Text(
                        text = "You: $latestUserMsg",
                        fontSize = 11.sp,
                        color = TextMuted.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(3.dp))
                }
                Text(
                    text = latestAiMsg ?: subtitle,
                    fontSize = 13.sp,
                    color = TextPrimary,
                    lineHeight = 18.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(4.dp))

            // 4. SLEEK FLOATING PILL COMMAND DOCK (Reference Video Style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0E121B).copy(alpha = 0.92f))
                    .border(
                        1.dp,
                        if (isEgoistMode) CrimsonFlow.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.12f),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleLive,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = if (isLive) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = "Voice",
                        tint = if (isLive) primaryAccent else SilverMist,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = if (isEgoistMode) "EGOIST FLOW command bol ya likh..." else "Type or say 'Egoist mode on'...",
                            color = TextMuted.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        cursorBrush = SolidColor(primaryAccent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                IconButton(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            onSendText(inputText)
                            inputText = ""
                        }
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                if (isEgoistMode) listOf(CrimsonFlow, VelvetCrimson)
                                else listOf(ElectricCyan, SapphireAura)
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send",
                        tint = if (isEgoistMode) Color.White else Color.Black,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        // SLIDE-OVER FULL CHAT HISTORY OVERLAY (Tap History icon or Subtitle to open)
        AnimatedVisibility(
            visible = showChatDrawer,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .clickable { showChatDrawer = false }
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(480.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF0A0D14))
                        .border(1.dp, primaryAccent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "𝐄ɢᴏɪsᴛ 𝐍ᴇᴛᴡᴏʀᴋ • Conversation Log",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(onClick = { showChatDrawer = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = SilverMist, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CharcoalBg)
                            .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.weight(1f)) {
                            if (chatSearchQuery.isEmpty()) {
                                Text("Search conversation...", color = TextMuted.copy(alpha = 0.7f), fontSize = 12.sp)
                            }
                            BasicTextField(
                                value = chatSearchQuery,
                                onValueChange = { chatSearchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                                cursorBrush = SolidColor(primaryAccent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val filteredMsgs = if (chatSearchQuery.isBlank()) messages else messages.filter {
                        it.text.contains(chatSearchQuery, ignoreCase = true)
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        reverseLayout = true,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredMsgs, key = { it.id }) { msg ->
                            val isUser = msg.sender == "USER"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (isUser) primaryAccent.copy(alpha = 0.22f) else CharcoalBg
                                        )
                                        .border(
                                            1.dp,
                                            if (isUser) primaryAccent.copy(alpha = 0.48f) else GlassBorder,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(msg.text, color = TextPrimary, fontSize = 12.5.sp, modifier = Modifier.weight(1f, fill = false))
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy",
                                            tint = TextMuted.copy(alpha = 0.7f),
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText("AZAI", msg.text))
                                                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // SLIDE-OVER LIVE AWARENESS / THOUGHTS & REMINDERS OVERLAY
        AnimatedVisibility(
            visible = showThoughtsDrawer,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val activeReminders = remember(showThoughtsDrawer) {
                com.azai.commander.services.AzaiReminderManager.getActiveReminders(context)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .clickable { showThoughtsDrawer = false }
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(440.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF0A0D14))
                        .border(1.dp, primaryAccent.copy(alpha = 0.40f), RoundedCornerShape(22.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = primaryAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("𝐀ᴡᴀʀᴇɴᴇss & 𝐑ᴇᴍɪɴᴅᴇʀs", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        IconButton(onClick = { showThoughtsDrawer = false }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = SilverMist, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (activeReminders.isNotEmpty()) {
                        Text("ACTIVE VOICE REMINDERS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = SolarGold, letterSpacing = 1.sp)
                        Spacer(Modifier.height(4.dp))
                        val fmt = remember { java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()) }
                        activeReminders.forEach { rem ->
                            Text(
                                text = "• ${rem.message} (${fmt.format(java.util.Date(rem.triggerAtMs))})",
                                color = Color.White,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Text("LIVE SYSTEM THOUGHTS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = primaryAccent, letterSpacing = 1.sp)
                    Spacer(Modifier.height(6.dp))
                    if (thoughtsLog.isEmpty()) {
                        Text("Abhi koi live thought log nahi hai. Voice command ya Deep Mode use kar.", color = TextMuted, fontSize = 12.sp)
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            reverseLayout = true,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(thoughtsLog.reversed()) { line ->
                                Text(line, color = SilverMist, fontSize = 11.5.sp, lineHeight = 16.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
