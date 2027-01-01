package com.azai.commander.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azai.commander.AzaiApp
import com.azai.commander.data.AzaiConfig
import com.azai.commander.ui.theme.CharcoalBg
import com.azai.commander.ui.theme.ElectricCyan
import com.azai.commander.ui.theme.EmeraldOk
import com.azai.commander.ui.theme.GlassBorder
import com.azai.commander.ui.theme.ObsidianBg
import com.azai.commander.ui.theme.SapphireAura
import com.azai.commander.ui.theme.SurfaceCard
import com.azai.commander.ui.theme.TextMuted
import com.azai.commander.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val config by AzaiApp.instance.preferences.configFlow.collectAsState(initial = AzaiConfig())
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val bootAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch { AzaiApp.instance.preferences.update { it.copy(customBootAudioUri = uri.toString()) } }
        }
    }
    val shutdownAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch { AzaiApp.instance.preferences.update { it.copy(customShutdownAudioUri = uri.toString()) } }
        }
    }

    var apiKey by remember { mutableStateOf("") }
    var githubToken by remember { mutableStateOf("") }
    var youtubeKey by remember { mutableStateOf("") }
    var elevenKey by remember { mutableStateOf("") }
    var elevenVoice by remember { mutableStateOf("") }
    var userName by remember { mutableStateOf("") }
    var busySms by remember { mutableStateOf("") }
    var customApiBaseUrl by remember { mutableStateOf("") }
    var smartHomeBaseUrl by remember { mutableStateOf("") }
    var smartHomeToken by remember { mutableStateOf("") }
    var savedBanner by remember { mutableStateOf(false) }
    var voiceEnrollStatus by remember { mutableStateOf("") }
    var isEnrollingVoice by remember { mutableStateOf(false) }

    LaunchedEffect(config) {
        if (apiKey.isEmpty()) apiKey = config.geminiApiKey
        if (githubToken.isEmpty()) githubToken = config.githubToken
        if (youtubeKey.isEmpty()) youtubeKey = config.youtubeApiKey
        if (elevenKey.isEmpty()) elevenKey = config.elevenLabsApiKey
        if (elevenVoice.isEmpty()) elevenVoice = config.elevenLabsVoiceId
        if (userName.isEmpty()) userName = config.userName
        if (busySms.isEmpty()) busySms = config.busyReplySms
        if (customApiBaseUrl.isEmpty()) customApiBaseUrl = config.customApiBaseUrl
        if (smartHomeBaseUrl.isEmpty()) smartHomeBaseUrl = config.smartHomeBaseUrl
        if (smartHomeToken.isEmpty()) smartHomeToken = config.smartHomeToken
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = CharcoalBg,
        unfocusedContainerColor = CharcoalBg,
        focusedBorderColor = ElectricCyan,
        unfocusedBorderColor = GlassBorder,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A0F1F), ObsidianBg)))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("𝐀ᴢᴀɪ 𝐒ᴇᴛᴛɪɴɢs", fontSize = 22.sp, fontWeight = FontWeight.Black, color = TextPrimary)
        Text("𝐄ɢᴏ 𝐍ᴇᴛᴡᴏʀᴋs • Personal AI Commander", fontSize = 11.sp, color = ElectricCyan)

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GlassBorder, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("𝐀ᴘɪ 𝐊ᴇʏs", fontWeight = FontWeight.Bold, color = ElectricCyan, fontSize = 14.sp)

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it; savedBanner = false },
                    label = { Text("Gemini API Key (Required)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = githubToken,
                    onValueChange = { githubToken = it; savedBanner = false },
                    label = { Text("GitHub Token (Optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = youtubeKey,
                    onValueChange = { youtubeKey = it; savedBanner = false },
                    label = { Text("YouTube Data API Key (Optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = elevenKey,
                    onValueChange = { elevenKey = it; savedBanner = false },
                    label = { Text("ElevenLabs API Key (Optional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = elevenVoice,
                    onValueChange = { elevenVoice = it; savedBanner = false },
                    label = { Text("ElevenLabs Voice ID (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GlassBorder, RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard)
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("𝐕ᴏɪᴄᴇ & 𝐌ᴏᴅᴇʟ", fontWeight = FontWeight.Bold, color = ElectricCyan, fontSize = 14.sp)

                OutlinedTextField(
                    value = userName,
                    onValueChange = { userName = it; savedBanner = false },
                    label = { Text("AZAI aapko kya bulaye? (e.g. Raj / Bhai)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("𝐋ɪᴠᴇ 𝐌ᴏᴅᴇʟ", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("gemini-4-live" to "gemini-4-live", "gemini-live-1" to "gemini-live-1").forEach { (id, label) ->
                        FilterChip(
                            selected = config.modelName == id,
                            onClick = { scope.launch { AzaiApp.instance.preferences.update { it.copy(modelName = id) } } },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SapphireAura.copy(alpha = 0.25f),
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }

                Text("𝐀ᴢᴀɪ 𝐌ᴀʟᴇ 𝐕ᴏɪᴄᴇ", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Puck", "Charon", "Fenrir", "Orus").forEach { v ->
                        FilterChip(
                            selected = config.voiceName == v,
                            onClick = { scope.launch { AzaiApp.instance.preferences.update { it.copy(voiceName = v) } } },
                            label = { Text(v) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SapphireAura.copy(alpha = 0.25f),
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }

                ToggleRow("Safety Gate (Call/SMS/Push se pehle confirm)", config.safetyGateEnabled) { checked ->
                    scope.launch { AzaiApp.instance.preferences.update { it.copy(safetyGateEnabled = checked) } }
                }
                ToggleRow("Focus Guard (Reels/Shorts Dost Roast)", config.focusGuardEnabled) { checked ->
                    scope.launch { AzaiApp.instance.preferences.update { it.copy(focusGuardEnabled = checked) } }
                }
                ToggleRow("Live Google Search Grounding (Real-Time Web)", config.googleSearchEnabled) { checked ->
                    scope.launch { AzaiApp.instance.preferences.update { it.copy(googleSearchEnabled = checked) } }
                }
                ToggleRow("Call Name Announcer (Contact Name + Pickup/Reject)", config.callAnnounceEnabled) { checked ->
                    scope.launch { AzaiApp.instance.preferences.update { it.copy(callAnnounceEnabled = checked) } }
                }
                ToggleRow("AI Call Secretary (Speakerphone Bridge Mode)", config.aiCallSecretaryEnabled) { checked ->
                    scope.launch { AzaiApp.instance.preferences.update { it.copy(aiCallSecretaryEnabled = checked) } }
                }
                ToggleRow("Smart Battery Saver (Adaptive Screen Vision)", config.batterySaverMode) { checked ->
                    scope.launch { AzaiApp.instance.preferences.update { it.copy(batterySaverMode = checked) } }
                }
                ToggleRow("Anti-Theft Siren Guard (Motion Alarm)", config.antiTheftGuardEnabled) { checked ->
                    com.azai.commander.services.AzaiCoreService.instance?.setAntiTheftGuard(checked)
                        ?: scope.launch { AzaiApp.instance.preferences.update { it.copy(antiTheftGuardEnabled = checked) } }
                }
                ToggleRow("Owner Voice Lock (Sirf Meri Awaaz)", config.ownerVoiceLockEnabled) { checked ->
                    scope.launch { AzaiApp.instance.preferences.update { it.copy(ownerVoiceLockEnabled = checked) } }
                }
                ToggleRow("Owner Voice Strict Mode (Doston Ko Block)", config.ownerVoiceStrictMode) { checked ->
                    scope.launch { AzaiApp.instance.preferences.update { it.copy(ownerVoiceStrictMode = checked) } }
                }
                OutlinedButton(
                    onClick = {
                        if (!isEnrollingVoice) {
                            isEnrollingVoice = true
                            voiceEnrollStatus = "3 sec tak normal awaaz mein bolo: 'Hey AZAI, sirf meri awaaz sunna'..."
                            val svc = com.azai.commander.services.AzaiCoreService.instance
                            if (svc != null) {
                                svc.enrollOwnerVoiceprint { _, msg ->
                                    isEnrollingVoice = false
                                    voiceEnrollStatus = msg
                                }
                            } else {
                                isEnrollingVoice = false
                                voiceEnrollStatus = "Pehle HUD se AZAI start kar, phir enroll kar bhai."
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            isEnrollingVoice -> "Recording Owner Voice (3s)..."
                            config.ownerVoiceProfile.isNotBlank() -> "Owner Voice Enrolled (Tap to Re-Record)"
                            else -> "Enroll Owner Voice (3 sec)"
                        },
                        fontSize = 12.sp,
                        color = ElectricCyan
                    )
                }
                if (voiceEnrollStatus.isNotBlank()) {
                    Text(voiceEnrollStatus, color = TextMuted, fontSize = 11.sp)
                }

                OutlinedTextField(
                    value = customApiBaseUrl,
                    onValueChange = { customApiBaseUrl = it; savedBanner = false },
                    label = { Text("Custom API Base URL (Optional — Apna Proxy/Server)") },
                    placeholder = { Text("https://api.yourdomain.com") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = smartHomeBaseUrl,
                    onValueChange = { smartHomeBaseUrl = it; savedBanner = false },
                    label = { Text("Smart Home URL (ESP32 / Home Assistant / Webhook)") },
                    placeholder = { Text("http://192.168.1.50 or https://...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = smartHomeToken,
                    onValueChange = { smartHomeToken = it; savedBanner = false },
                    label = { Text("Smart Home Bearer Token (Encrypted)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = busySms,
                    onValueChange = { busySms = it; savedBanner = false },
                    label = { Text("Busy Call Auto-SMS Text") },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = {
                scope.launch {
                    AzaiApp.instance.preferences.update {
                        it.copy(
                            geminiApiKey = apiKey.trim(),
                            githubToken = githubToken.trim(),
                            youtubeApiKey = youtubeKey.trim(),
                            elevenLabsApiKey = elevenKey.trim(),
                            elevenLabsVoiceId = elevenVoice.trim(),
                            userName = userName.trim(),
                            busyReplySms = busySms,
                            customApiBaseUrl = customApiBaseUrl.trim(),
                            smartHomeBaseUrl = smartHomeBaseUrl.trim(),
                            smartHomeToken = smartHomeToken.trim()
                        )
                    }
                    savedBanner = true
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("𝐒ᴀᴠᴇ 𝐒ᴇᴛᴛɪɴɢs", color = Color.Black, fontWeight = FontWeight.Bold)
        }

        if (savedBanner) {
            Text("Saved! Ab HUD pe jaake AZAI Live start kar bhai.", color = EmeraldOk, fontSize = 13.sp)
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Custom Anime / Character ON-OFF Voice Clips", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Koi bhi MP3/WAV anime ya custom dialogue select kar — ON aur OFF par wahi exact voice bajegi!",
                    color = TextMuted,
                    fontSize = 12.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { bootAudioPicker.launch(arrayOf("audio/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (config.customBootAudioUri.isNotBlank()) "ON Clip: SET" else "Pick ON Clip", fontSize = 12.sp, color = ElectricCyan)
                    }
                    OutlinedButton(
                        onClick = { shutdownAudioPicker.launch(arrayOf("audio/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (config.customShutdownAudioUri.isNotBlank()) "OFF Clip: SET" else "Pick OFF Clip", fontSize = 12.sp, color = ElectricCyan)
                    }
                }
                if (config.customBootAudioUri.isNotBlank() || config.customShutdownAudioUri.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                AzaiApp.instance.preferences.update {
                                    it.copy(customBootAudioUri = "", customShutdownAudioUri = "")
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Reset to Default AZAI Voice", fontSize = 12.sp, color = TextMuted)
                    }
                }
            }
        }

        // v15.0 Multi-Provider AI Engine & Onboarding Controls
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ElectricCyan.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("𝐀ɪ 𝐄ɴɢɪɴᴇ & 𝐎ɴʙᴏᴀʀᴅɪɴɢ (v15.0)", color = ElectricCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                var orKey by remember(config.openRouterApiKey) { mutableStateOf(config.openRouterApiKey) }
                var orModel by remember(config.openRouterModel) { mutableStateOf(config.openRouterModel) }
                var botName by remember(config.assistantName) { mutableStateOf(config.assistantName) }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf("GEMINI", "CUSTOM", "OPENROUTER").forEach { prov ->
                        FilterChip(
                            selected = config.aiProvider == prov,
                            onClick = {
                                scope.launch { AzaiApp.instance.preferences.update { it.copy(aiProvider = prov) } }
                            },
                            label = { Text(prov, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                                selectedLabelColor = ElectricCyan
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = botName,
                    onValueChange = { botName = it },
                    label = { Text("Assistant Name (Default: AZAI)", color = TextMuted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
                if (config.aiProvider == "OPENROUTER") {
                    OutlinedTextField(
                        value = orKey,
                        onValueChange = { orKey = it },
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
                    OutlinedTextField(
                        value = orModel,
                        onValueChange = { orModel = it },
                        label = { Text("OpenRouter Model ID", color = TextMuted) },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            scope.launch {
                                AzaiApp.instance.preferences.update {
                                    it.copy(assistantName = botName.ifBlank { "AZAI" }, openRouterApiKey = orKey, openRouterModel = orModel)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Engine", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch { AzaiApp.instance.preferences.update { it.copy(onboardingCompleted = false) } }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Replay Setup Wizard", color = ElectricCyan, fontSize = 11.5.sp)
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {
                scope.launch(Dispatchers.IO) { AzaiApp.instance.database.dao().clearMessages() }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("𝐂ʟᴇᴀʀ 𝐂ʜᴀᴛ 𝐇ɪsᴛᴏʀʏ", color = TextMuted)
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
