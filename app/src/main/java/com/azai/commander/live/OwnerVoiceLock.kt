package com.azai.commander.live

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.sqrt

/**
 * AZAI v14.1 On-Device Owner Voice Lock:
 * Lightweight acoustic voiceprint (pitch proxy, ZCR, 3-band spectral energy, crest factor)
 * + close-mic proximity gate with 650ms speech hangover so owner speech never clips
 * while distant friends / room chatter are attenuated before reaching Gemini Live.
 */
object OwnerVoiceLock {

    @Volatile
    private var lastOwnerMatchMs: Long = 0L
    private const val HANGOVER_MS = 650L

    fun extractFeatures(pcmBytes: ByteArray): FloatArray? {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount < 160) return null

        val samples = FloatArray(sampleCount)
        var sumSq = 0.0
        var peak = 0.0
        var zeroCrossings = 0
        var prev = 0f

        for (i in 0 until sampleCount) {
            val lo = pcmBytes[i * 2].toInt() and 0xFF
            val hi = pcmBytes[i * 2 + 1].toInt()
            val s = ((hi shl 8) or lo).toShort().toFloat() / 32768f
            samples[i] = s
            sumSq += (s * s)
            val a = abs(s).toDouble()
            if (a > peak) peak = a
            if (i > 0 && ((s >= 0f && prev < 0f) || (s < 0f && prev >= 0f))) {
                zeroCrossings++
            }
            prev = s
        }

        val rms = sqrt(sumSq / sampleCount).toFloat()
        if (rms < 0.012f) return null

        val zcr = zeroCrossings.toFloat() / sampleCount.toFloat()
        val crest = (peak / (rms + 1e-5)).toFloat().coerceIn(0f, 15f) / 15f

        // 3 Goertzel-style representative voice frequency bands (220Hz, 650Hz, 1800Hz at 16kHz)
        val eLow = bandEnergy(samples, 220.0, 16000.0)
        val eMid = bandEnergy(samples, 650.0, 16000.0)
        val eHigh = bandEnergy(samples, 1800.0, 16000.0)
        val eTotal = (eLow + eMid + eHigh + 1e-6f)

        return floatArrayOf(
            zcr.coerceIn(0f, 1f),
            eLow / eTotal,
            eMid / eTotal,
            eHigh / eTotal,
            crest,
            rms.coerceIn(0f, 1f)
        )
    }

    private fun bandEnergy(samples: FloatArray, targetHz: Double, sampleRate: Double): Float {
        val n = minOf(samples.size, 512)
        val coeff = 2.0 * cos(2.0 * PI * targetHz / sampleRate)
        var sPrev = 0.0
        var sPrev2 = 0.0
        for (i in 0 until n) {
            val s = samples[i] + coeff * sPrev - sPrev2
            sPrev2 = sPrev
            sPrev = s
        }
        val power = (sPrev2 * sPrev2 + sPrev * sPrev - coeff * sPrev * sPrev2).coerceAtLeast(0.0)
        return sqrt(power).toFloat() / n
    }

    fun enrollFromChunks(chunks: List<ByteArray>): String? {
        val valid = chunks.mapNotNull { extractFeatures(it) }
        if (valid.size < 4) return null
        val dim = valid[0].size
        val avg = FloatArray(dim)
        for (v in valid) {
            for (i in 0 until dim) avg[i] += v[i]
        }
        for (i in 0 until dim) avg[i] /= valid.size.toFloat()
        return avg.joinToString(",") { "%.4f".format(java.util.Locale.US, it) }
    }

    fun parseProfile(csv: String): FloatArray? {
        if (csv.isBlank()) return null
        val parts = csv.split(",").mapNotNull { it.trim().toFloatOrNull() }
        return if (parts.size == 6) parts.toFloatArray() else null
    }

    fun isOwnerSpeech(pcmBytes: ByteArray, rmsLevel: Float, profile: FloatArray, strictMode: Boolean): Boolean {
        val now = System.currentTimeMillis()
        val minProximity = if (strictMode) 0.028f else 0.018f
        if (rmsLevel < minProximity) {
            return (now - lastOwnerMatchMs) <= HANGOVER_MS
        }
        val feat = extractFeatures(pcmBytes) ?: return (now - lastOwnerMatchMs) <= HANGOVER_MS

        // Cosine similarity across spectral + ZCR + crest dimensions (indices 0..4)
        var dot = 0f
        var magA = 0f
        var magB = 0f
        for (i in 0..4) {
            dot += feat[i] * profile[i]
            magA += feat[i] * feat[i]
            magB += profile[i] * profile[i]
        }
        val sim = if (magA > 0f && magB > 0f) dot / (sqrt(magA) * sqrt(magB)) else 0f
        val threshold = if (strictMode) 0.88f else 0.78f

        if (sim >= threshold) {
            lastOwnerMatchMs = now
            return true
        }
        return (now - lastOwnerMatchMs) <= HANGOVER_MS
    }

    fun attenuateNonOwner(pcmBytes: ByteArray): ByteArray {
        val out = ByteArray(pcmBytes.size)
        val count = pcmBytes.size / 2
        for (i in 0 until count) {
            val lo = pcmBytes[i * 2].toInt() and 0xFF
            val hi = pcmBytes[i * 2 + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort()
            val quiet = (sample * 0.04f).toInt().toShort()
            out[i * 2] = (quiet.toInt() and 0xFF).toByte()
            out[i * 2 + 1] = ((quiet.toInt() shr 8) and 0xFF).toByte()
        }
        return out
    }
}
