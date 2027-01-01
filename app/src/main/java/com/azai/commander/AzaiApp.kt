package com.azai.commander

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.azai.commander.data.AzaiDatabase
import com.azai.commander.data.AzaiMemorySeeder
import com.azai.commander.data.AzaiPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AzaiApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AzaiDatabase
        private set

    lateinit var preferences: AzaiPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = AzaiDatabase.create(this)
        preferences = AzaiPreferences(this)
        createNotificationChannels()

        // Auto-seed all of Raj's known projects into AZAI's long-term Room memory
        appScope.launch {
            AzaiMemorySeeder.seedIfEmpty(database.dao())
        }
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        val coreChannel = NotificationChannel(
            CHANNEL_CORE,
            "AZAI Live Core",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "AZAI real-time voice, screen vision & wake word service"
        }
        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "AZAI Dost Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Focus Guard roasts, call alerts, and safety confirmations"
        }
        manager.createNotificationChannel(coreChannel)
        manager.createNotificationChannel(alertChannel)
    }

    companion object {
        const val CHANNEL_CORE = "azai_core_channel"
        const val CHANNEL_ALERTS = "azai_alerts_channel"

        lateinit var instance: AzaiApp
            private set
    }
}
