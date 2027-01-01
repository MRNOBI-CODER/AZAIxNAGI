package com.azai.commander.tools

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale

class StockAnalyzerAgent {
    private val client = OkHttpClient()

    fun analyzeStock(symbolRaw: String): String {
        val sym = symbolRaw.trim().uppercase(Locale.US)
        val url = "https://query1.finance.yahoo.com/v8/finance/chart/$sym?range=5d&interval=1d"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()
        return try {
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return "Stock '$sym' fetch nahi hua (${resp.code}). NSE ke liye .NS lagao (e.g. TATAMOTORS.NS, RELIANCE.NS)."
                val result = JSONObject(body)
                    .getJSONObject("chart")
                    .getJSONArray("result")
                    .getJSONObject(0)
                val meta = result.getJSONObject("meta")
                val price = meta.optDouble("regularMarketPrice", Double.NaN)
                val prevClose = meta.optDouble("chartPreviousClose", Double.NaN)
                val currency = meta.optString("currency", "INR")
                val change = if (!price.isNaN() && !prevClose.isNaN() && prevClose != 0.0) {
                    ((price - prevClose) / prevClose) * 100.0
                } else 0.0
                val trend = when {
                    change > 1.0 -> "Bullish momentum"
                    change < -1.0 -> "Bearish pressure"
                    else -> "Sideways / consolidating"
                }
                String.format(
                    Locale.US,
                    "%s: %.2f %s (5D Change: %+.2f%%) | Trend: %s. Note: Market data only, not financial advice.",
                    sym, price, currency, change, trend
                )
            }
        } catch (e: Exception) {
            "Stock analyze error for $sym: ${e.localizedMessage}"
        }
    }
}
