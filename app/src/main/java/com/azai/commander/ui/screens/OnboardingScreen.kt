package com.azai.commander.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azai.commander.AzaiApp
import com.azai.commander.R
import com.azai.commander.data.AzaiConfig
import com.azai.commander.services.AzaiCoreService
import com.azai.commander.ui.theme.CharcoalBg
import com.azai.commander.ui.theme.ElectricCyan
import com.azai.commander.ui.theme.EmeraldOk
import com.azai.commander.ui.theme.GlassBorder
import com.azai.commander.ui.theme.ObsidianBg
import com.azai.commander.ui.theme.SapphireAura
import com.azai.commander.ui.theme.SilverMist
import com.azai.commander.ui.theme.SurfaceCard
import com.azai.commander.ui.theme.TextMuted
import com.azai.commander.ui.theme.TextPrimary
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val config by AzaiApp.instance.preferences.configFlow.collectAsState(initial = AzaiConfig())
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(0) }
    var userName by remember(config.userName) { mutableStateOf(config.userName.ifBlank { "Raj" }) }
    var assistantName by remember(config.assistantName) { mutableStateOf(config.assistantName.ifBlank { "AZAI" }) }
    var aiProvider by remember(config.aiProvider) { mutableStateOf(config.aiProvider) }
    var geminiKey by remember(config.geminiApiKey) { mutableStateOf(config.geminiApiKey) }
    var customBaseUrl by remember(config.customApiBaseUrl) { mutableStateOf(config.customApiBaseUrl) }
    var openRouterKey by remember(config.openRouterApiKey) { mutableStateOf(config.openRouterApiKey) }
    var voiceEnrollStatus by remember { mutableStateOf("Tap Enroll and read the line below (3 sec)") }
    var isEnrolling by remember { mutableStateOf(false) }

    val totalSteps = 4

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF070B17), ObsidianBg, Color(0xFF04060C))))
            .padding(horizontal = 20.dp, vertical = 18.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header + Skip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "𝐄ɢᴏɪsᴛ 𝐍ᴇᴛᴡᴏʀᴋ | 𝐀ᴢᴀɪ",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = ElectricCyan
            )
            TextButton(onClick = {
                scope.launch {
                    AzaiApp.instance.preferences.update {
                        it.copy(
                            userName = userName.ifBlank { "Raj" },
                            assistantName = assistantName.ifBlank { "AZAI" },
                            onboardingCompleted = true
                        )
                    }
                    onFinish()
                }
            }) {
                Text("SKIP", color = TextMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(10.dp))

        // Glowing Step Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (i in 0 until totalSteps) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (i <= step) ElectricCyan else Color.White.copy(alpha = 0.12f))
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // Nagi Core Portrait Badge
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(SapphireAura.copy(alpha = 0.18f))
                .border(2.dp, Brush.sweepGradient(listOf(ElectricCyan, Color.White, SapphireAura, ElectricCyan)), CircleShape)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.azai_nagi_avatar),
                contentDescription = "AZAI Core",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }

        Spacer(Modifier.height(18.dp))

        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "onboarding_step"
        ) { curStep ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(SurfaceCard.copy(alpha = 0.92f))
                    .border(1.dp, ElectricCyan.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (curStep) {
                    0 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("STEP 1 • IDENTITY PROTOCOL", color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        }
                        Text(
                            text = "Welcome Home. Main factory mode mein hoon — apna naam aur meri identity set kar.",
                            color = TextPrimary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                        OutlinedTextField(
                            value = userName,
                            onValueChange = { userName = it },
                            label = { Text("Aapka Naam (Commander)", color = TextMuted) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                        OutlinedTextField(
                            value = assistantName,
                            onValueChange = { assistantName = it },
                            label = { Text("AI Assistant Name (Default: AZAI)", color = TextMuted) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                    }

                    1 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("STEP 2 • OWNER VOICE LOCK", color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        }
                        Text(
                            text = "Duniya mein karodon aawaazein hain — mujhe sirf teri awaaz pehchaanni hai. Niche ki line padh ke 3 second record kar:",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CharcoalBg)
                                .border(1.dp, SapphireAura.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .padding(14.dp)
                        ) {
                            Text(
                                text = ""Hey ${assistantName.ifBlank { "AZAI" }}, main ${userName.ifBlank { "Raj" }} hoon. Yeh meri awaaz hai, sirf meri commands maanna."",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(voiceEnrollStatus, color = if (config.ownerVoiceProfile.isNotBlank()) EmeraldOk else TextMuted, fontSize = 12.sp)
                        Button(
                            onClick = {
                                if (!isEnrolling) {
                                    isEnrolling = true
                                    voiceEnrollStatus = "Listening for 3 seconds... bolna shuru kar!"
                                    scope.launch {
                                        val svc = AzaiCoreService.instance
                                        val res = svc?.enrollOwnerVoiceprint()
                                            ?: "Service standby mein hai — Settings se baad mein bhi enroll kar sakte ho."
                                        voiceEnrollStatus = res
                                        isEnrolling = false
                                    }
                                }
                            },
                            enabled = !isEnrolling,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (isEnrolling) "RECORDING VOICEPRINT..." else "ENROLL MY VOICE (3 SEC)",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }
                    }

                    2 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("STEP 3 • AI ENGINE & API", color = ElectricCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        }
                        Text(
                            text = "Apna AI engine choose kar — Gemini Direct, tera apna Custom API Server, ya OpenRouter BYOK.",
                            color = TextPrimary,
                            fontSize = 13.5.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("GEMINI", "CUSTOM", "OPENROUTER").forEach { prov ->
                                FilterChip(
                                    selected = aiProvider == prov,
                                    onClick = { aiProvider = prov },
                                    label = { Text(prov, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                        selectedLabelColor = ElectricCyan
                                    )
                                )
                            }
                        }
                        if (aiProvider == "CUSTOM") {
                            OutlinedTextField(
                                value = customBaseUrl,
                                onValueChange = { customBaseUrl = it },
                                label = { Text("Custom API Base URL (https://...)", color = TextMuted) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricCyan,
                                    unfocusedBorderColor = GlassBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                        }
                        if (aiProvider == "OPENROUTER") {
                            OutlinedTextField(
                                value = openRouterKey,
                                onValueChange = { openRouterKey = it },
                                label = { Text("OpenRouter API Key (sk-or-...)", color = TextMuted) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricCyan,
                                    unfocusedBorderColor = GlassBorder,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                        }
                        OutlinedTextField(
                            value = geminiKey,
                            onValueChange = { geminiKey = it },
                            label = { Text("Gemini API Key (for Live Voice)", color = TextMuted) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricCyan,
                                unfocusedBorderColor = GlassBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                    }

                    else -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldOk, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("STEP 4 • ALL SYSTEMS ONLINE", color = EmeraldOk, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        }
                        Text(
                            text = "Ready hoon ${userName.ifBlank { "Raj" }}. Auto-ON ('Hey AZAI', 'Sun AZAI'), Smart Auto-OFF ('Soja', 'System Off', 'Byee'), Voice Reminders, Visual Memory, aur Think Deeper sab armed hain.",
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CharcoalBg)
                                .border(1.dp, EmeraldOk.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Commander: ${userName.ifBlank { "Raj" }}", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Assistant: ${assistantName.ifBlank { "AZAI" }}  •  Engine: $aiProvider", color = SilverMist, fontSize = 12.sp)
                            Text("Voice Lock: ${if (config.ownerVoiceProfile.isNotBlank()) "ENROLLED" else "READY IN SETTINGS"}", color = ElectricCyan, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // Navigation Footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("BACK", color = SilverMist, fontWeight = FontWeight.SemiBold)
                }
            }
            Button(
                onClick = {
                    if (step < totalSteps - 1) {
                        step++
                    } else {
                        scope.launch {
                            AzaiApp.instance.preferences.update {
                                it.copy(
                                    userName = userName.ifBlank { "Raj" },
                                    assistantName = assistantName.ifBlank { "AZAI" },
                                    aiProvider = aiProvider,
                                    geminiApiKey = geminiKey,
                                    customApiBaseUrl = customBaseUrl,
                                    openRouterApiKey = openRouterKey,
                                    onboardingCompleted = true
                                )
                            }
                            onFinish()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1.4f)
            ) {
                Text(
                    text = if (step < totalSteps - 1) "NEXT STEP" else "LAUNCH AZAI HUD",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}
