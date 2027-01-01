package com.azai.commander.ui

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.azai.commander.AzaiApp
import com.azai.commander.data.AzaiConfig
import com.azai.commander.ui.screens.OnboardingScreen
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.azai.commander.data.AzaiStateBus
import com.azai.commander.services.AzaiCoreService
import com.azai.commander.ui.screens.HomeHudScreen
import com.azai.commander.ui.screens.MemoryVaultScreen
import com.azai.commander.ui.screens.PowersScreen
import com.azai.commander.ui.screens.SettingsScreen
import com.azai.commander.ui.theme.AzaiTheme
import com.azai.commander.ui.theme.CharcoalBg
import com.azai.commander.ui.theme.ElectricCyan
import com.azai.commander.ui.theme.ObsidianBg
import com.azai.commander.ui.theme.SapphireAura
import com.azai.commander.ui.theme.TextMuted

class MainActivity : ComponentActivity() {

    private val runtimePermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        startStandbyServiceIfPermitted()
    }

    private val screenVisionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val intent = Intent(this, AzaiCoreService::class.java).apply {
                action = AzaiCoreService.ACTION_START_VISION
                putExtra(AzaiCoreService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(AzaiCoreService.EXTRA_RESULT_DATA, result.data)
            }
            ContextCompat.startForegroundService(this, intent)
        }
    }

    private val callRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* Call Screening Role updated */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestCorePermissions()
        startStandbyServiceIfPermitted()

        setContent {
            AzaiTheme {
                val cfg by AzaiApp.instance.preferences.configFlow.collectAsState(initial = AzaiConfig(onboardingCompleted = true))
                if (!cfg.onboardingCompleted) {
                    OnboardingScreen(onFinish = { startStandbyServiceIfPermitted() })
                } else {
                var selectedTab by remember { mutableIntStateOf(0) }
                val tabs = listOf(
                    "𝐇ᴜᴅ" to Icons.Default.GraphicEq,
                    "𝐏ᴏᴡᴇʀs" to Icons.Default.Bolt,
                    "𝐕ᴀᴜʟᴛ" to Icons.Default.Memory,
                    "𝐒ᴇᴛᴛɪɴɢs" to Icons.Default.Settings
                )

                Scaffold(
                    containerColor = ObsidianBg,
                    bottomBar = {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color.Transparent,
                                                ElectricCyan.copy(alpha = 0.35f),
                                                SapphireAura.copy(alpha = 0.35f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                            NavigationBar(
                                containerColor = CharcoalBg,
                                tonalElevation = 0.dp
                            ) {
                                tabs.forEachIndexed { idx, (label, icon) ->
                                    NavigationBarItem(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = { Text(label, fontSize = 11.sp) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ElectricCyan,
                                            selectedTextColor = ElectricCyan,
                                            indicatorColor = SapphireAura.copy(alpha = 0.22f),
                                            unselectedIconColor = TextMuted,
                                            unselectedTextColor = TextMuted
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        when (selectedTab) {
                            0 -> HomeHudScreen(
                                onToggleLive = { toggleLiveVoice() },
                                onToggleVision = { toggleScreenVision() },
                                onToggleOverlay = { toggleOverlay() },
                                onSendText = { sendTextToAzai(it) }
                            )
                            1 -> PowersScreen(
                                onRequestRuntimePermissions = { requestCorePermissions() },
                                onRequestCallScreeningRole = { requestCallScreeningRole() }
                            )
                            2 -> MemoryVaultScreen()
                            3 -> SettingsScreen()
                        }
                    }
                }
                }
            }
        }
    }

    private fun requestCorePermissions() {
        val perms = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.WRITE_CALENDAR,
            Manifest.permission.CAMERA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        runtimePermissionsLauncher.launch(perms.toTypedArray())
    }

    private fun requestCallScreeningRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                callRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
            }
        }
    }

    private fun startStandbyServiceIfPermitted() {
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMic && !AzaiStateBus.isLiveConnected.value) {
            try {
                val intent = Intent(this, AzaiCoreService::class.java).apply {
                    action = AzaiCoreService.ACTION_START_STANDBY
                }
                ContextCompat.startForegroundService(this, intent)
            } catch (_: Exception) {}
        }
    }

    private fun toggleLiveVoice() {
        val intent = Intent(this, AzaiCoreService::class.java).apply {
            action = if (AzaiStateBus.isLiveConnected.value) {
                AzaiCoreService.ACTION_STOP_LIVE
            } else {
                AzaiCoreService.ACTION_START_LIVE
            }
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun toggleScreenVision() {
        if (AzaiStateBus.isScreenVisionOn.value) {
            val stopIntent = Intent(this, AzaiCoreService::class.java).apply {
                action = AzaiCoreService.ACTION_STOP_VISION
            }
            ContextCompat.startForegroundService(this, stopIntent)
        } else {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenVisionLauncher.launch(mpm.createScreenCaptureIntent())
        }
    }

    private fun toggleOverlay() {
        val intent = Intent(this, AzaiCoreService::class.java).apply {
            action = if (AzaiStateBus.isOverlayShowing.value) {
                AzaiCoreService.ACTION_HIDE_OVERLAY
            } else {
                AzaiCoreService.ACTION_SHOW_OVERLAY
            }
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun sendTextToAzai(text: String) {
        val intent = Intent(this, AzaiCoreService::class.java).apply {
            action = AzaiCoreService.ACTION_SEND_TEXT
            putExtra(AzaiCoreService.EXTRA_TEXT, text)
        }
        ContextCompat.startForegroundService(this, intent)
    }
}
