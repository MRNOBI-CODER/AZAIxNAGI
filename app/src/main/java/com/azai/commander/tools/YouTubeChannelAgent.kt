package com.azai.commander.tools

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

class YouTubeChannelAgent {
    private val client = OkHttpClient()

    fun getChannelStats(apiKey: String, handleOrChannelId: String): String {
        if (apiKey.isBlank()) return "Settings mein YouTube Data API key daal bhai (Google Cloud Console se free milti hai)."
        val queryParam = if (handleOrChannelId.startsWith("UC")) {
            "id=$handleOrChannelId"
        } else {
            val cleanHandle = handleOrChannelId.removePrefix("@")
            "forHandle=$cleanHandle"
        }
        val url = "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&$queryParam&key=$apiKey"
        val req = Request.Builder().url(url).build()
        return client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return "YouTube API error (${resp.code}): $body"
            val items = JSONObject(body).optJSONArray("items")
            if (items == null || items.length() == 0) return "Channel '$handleOrChannelId' nahi mila."
            val ch = items.getJSONObject(0)
            val snip = ch.getJSONObject("snippet")
            val stats = ch.getJSONObject("statistics")
            val title = snip.optString("title")
            val subs = stats.optString("subscriberCount", "hidden")
            val views = stats.optString("viewCount", "0")
            val videos = stats.optString("videoCount", "0")
            "Channel: $title | Subscribers: $subs | Total Views: $views | Videos: $videos"
        }
    }
}
