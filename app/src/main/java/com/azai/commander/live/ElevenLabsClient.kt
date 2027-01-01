package com.azai.commander.live

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.azai.commander.data.AzaiStateBus
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

/**
 * Expressive ElevenLabs Flash v2.5 voice synthesizer with dynamic emotion settings
 * (adapts stability, style, and intensity automatically for Normal vs Egoist Flow mode).
 */
class ElevenLabsClient(private val cacheDir: File) {
    private val client = OkHttpClient()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun speak(
        apiKey: String,
        voiceId: String,
        text: String,
        egoistMode: Boolean = AzaiStateBus.isEgoistMode.value
    ): Boolean {
        if (apiKey.isBlank() || voiceId.isBlank() || text.isBlank()) return false
        return try {
            val voiceSettings = JSONObject()
                .put("stability", if (egoistMode) 0.34 else 0.44)
                .put("similarity_boost", 0.84)
                .put("style", if (egoistMode) 0.68 else 0.52)
                .put("use_speaker_boost", true)

            val payload = JSONObject()
                .put("text", text)
                .put("model_id", "eleven_flash_v2_5")
                .put("voice_settings", voiceSettings)

            val req = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                .header("xi-api-key", apiKey)
                .header("Accept", "audio/mpeg")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val bytes = resp.body?.bytes() ?: return false
                val tmp = File(cacheDir, "azai_el_tts.mp3")
                tmp.writeBytes(bytes)
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(tmp.absolutePath)
                    setOnCompletionListener { it.release() }
                    setOnErrorListener { player, _, _ ->
                        player.release()
                        true
                    }
                    prepare()
                    start()
                }
                mp.isPlaying
            }
        } catch (_: Exception) {
            false
        }
    }
}
