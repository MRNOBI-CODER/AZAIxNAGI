package com.azai.commander.ui.screens

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.azai.commander.AzaiApp
import com.azai.commander.data.AzaiConfig
import com.azai.commander.data.AzaiStateBus
import com.azai.commander.services.AzaiAccessibilityService
import com.azai.commander.services.AzaiNotificationService
import com.azai.commander.ui.theme.CharcoalBg
import com.azai.commander.ui.theme.ElectricCyan
import com.azai.commander.ui.theme.EmeraldOk
import com.azai.commander.ui.theme.GlassBorder
import com.azai.commander.ui.theme.NeonCrimson
import com.azai.commander.ui.theme.ObsidianBg
import com.azai.commander.ui.theme.SapphireAura
import com.azai.commander.ui.theme.SolarGold
import com.azai.commander.ui.theme.SurfaceCard
import com.azai.commander.ui.theme.TextMuted
import com.azai.commander.ui.theme.TextPrimary
import kotlinx.coroutines.launch

@Composable
fun PowersScreen(
    onRequestRuntimePermissions: () -> Unit,
    onRequestCallScreeningRole: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val config by AzaiApp.instance.preferences.configFlow.collectAsState(initial = AzaiConfig())
    val reelsMin by AzaiStateBus.reelsMinutesToday.collectAsState()

    var refreshTick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshTick++
    }

    val hasMic = remember(refreshTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    val hasOverlay = remember(refreshTick) { Settings.canDrawOverlays(context) }
    val hasAcc = remember(refreshTick) { AzaiAccessibilityService.instance != null }
    val hasNotif = remember(refreshTick) { AzaiNotificationService.instance != null }
    val hasCallRole = remember(refreshTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            rm?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        } else false
    }
    val ignoringBattery = remember(refreshTick) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A0F1F), ObsidianBg)))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("𝐀ᴢᴀɪ 𝐏ʜᴏɴᴇ 𝐏ᴏᴡᴇʀs", fontSize = 22.sp, fontWeight = FontWeight.Black, color = TextPrimary)
        Text("Yeh permissions on karte hi AZAI aapka poora phone control kar payega.", fontSize = 12.sp, color = TextMuted)

        // Android 15 1-Tap Restricted Settings Helper
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, SolarGold.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CharcoalBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("𝐔ɴʟᴏᴄᴋ 𝐑ᴇsᴛʀɪᴄᴛᴇᴅ 𝐒ᴇᴛᴛɪɴɢs", color = SolarGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Android 15 me Overlay/Accessibility block dikhaye toh yahan tap karo → top-right ⋮ (ya bilkul neeche) → Allow restricted settings ON karo.",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SolarGold),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("𝐀ᴘᴘ 𝐈ɴғᴏ", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        PermissionCard(
            title = "1. 𝐌ɪᴄ, 𝐂ᴀʟʟs, 𝐒ᴍs & 𝐂ᴀʟᴇɴᴅᴀʀ",
            desc = "Live voice baat karne, call lagane, SMS aur Calendar meetings ke liye.",
            granted = hasMic,
            onEnable = onRequestRuntimePermissions
        )
        PermissionCard(
            title = "2. 𝐅ʟᴏᴀᴛɪɴɢ 𝐍ᴀɢɪ 𝐎ᴠᴇʀʟᴀʏ",
            desc = "WhatsApp/YouTube ke upar glowing Nagi Core ya Orb dikhane ke liye.",
            granted = hasOverlay,
            onEnable = {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                )
            }
        )
        PermissionCard(
            title = "3. 𝐀ᴄᴄᴇssɪʙɪʟɪᴛʏ 𝐎ᴘᴇʀᴀᴛᴏʀ",
            desc = "Screen UI padhne, tap/type/scroll karne aur Reels Focus Guard ke liye.",
            granted = hasAcc,
            onEnable = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        )
        PermissionCard(
            title = "4. 𝐍ᴏᴛɪғɪᴄᴀᴛɪᴏɴ 𝐖ʜɪsᴘᴇʀᴇʀ",
            desc = "WhatsApp/Telegram messages padhne aur voice se direct reply bhejne ke liye.",
            granted = hasNotif,
            onEnable = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        )
        PermissionCard(
            title = "5. 𝐒ᴍᴀʀᴛ 𝐂ᴀʟʟ 𝐒ᴄʀᴇᴇɴɪɴɢ",
            desc = "Busy mode mein unknown/incoming calls handle aur auto-SMS bhejne ke liye.",
            granted = hasCallRole,
            onEnable = onRequestCallScreeningRole
        )
        PermissionCard(
            title = "6. 𝐔ɴʀᴇsᴛʀɪᴄᴛᴇᴅ 𝐁ᴀᴛᴛᴇʀʏ",
            desc = "Nothing Phone background mein AZAI ko kill na kare iske liye.",
            granted = ignoringBattery,
            onEnable = {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
                )
            }
        )

        Spacer(Modifier.height(4.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GlassBorder, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("𝐂ᴀʟʟ 𝐒ʜɪᴇʟᴅ 𝐌ᴏᴅᴇ", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("NORMAL" to "𝐍ᴏʀᴍᴀʟ", "BUSY_SMS" to "𝐁ᴜsʏ + 𝐒ᴍs", "SPAM_ONLY" to "𝐒ᴘᴀᴍ 𝐁ʟᴏᴄᴋ").forEach { (key, label) ->
                        FilterChip(
                            selected = config.callMode == key,
                            onClick = { scope.launch { AzaiApp.instance.preferences.update { it.copy(callMode = key) } } },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SapphireAura.copy(alpha = 0.25f),
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Focus Guard (Reels/Shorts today): $reelsMin min / ${config.focusGuardLimitMinutes} min limit",
                    color = if (reelsMin >= config.focusGuardLimitMinutes) NeonCrimson else TextMuted,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    desc: String,
    granted: Boolean,
    onEnable: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (granted) EmeraldOk.copy(alpha = 0.55f) else GlassBorder,
                RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(2.dp))
                Text(desc, color = TextMuted, fontSize = 11.sp)
            }
            Button(
                onClick = onEnable,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (granted) EmeraldOk else ElectricCyan
                )
            ) {
                Text(
                    text = if (granted) "𝐀ᴄᴛɪᴠᴇ" else "𝐄ɴᴀʙʟᴇ",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
    }
}
