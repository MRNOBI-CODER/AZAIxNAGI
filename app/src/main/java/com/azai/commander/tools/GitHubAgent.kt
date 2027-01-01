package com.azai.commander.tools

import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class GitHubAgent {
    private val client = OkHttpClient()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun authHeaders(token: String, builder: Request.Builder): Request.Builder =
        builder
            .header("Accept", "application/vnd.github+json")
            .header("Authorization", "Bearer $token")
            .header("X-GitHub-Api-Version", "2022-11-28")

    fun listRepos(token: String): String {
        if (token.isBlank()) return "Settings mein GitHub Personal Access Token daal bhai."
        val req = authHeaders(
            token,
            Request.Builder().url("https://api.github.com/user/repos?sort=updated&per_page=10")
        ).build()
        return client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return "GitHub error (${resp.code}): $body"
            val arr = JSONArray(body)
            val lines = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                "- ${obj.optString("full_name")} (${obj.optString("language", "Code")})"
            }
            if (lines.isEmpty()) "Koi repo nahi mila." else lines.joinToString("\n")
        }
    }

    fun readFile(token: String, owner: String, repo: String, path: String): String {
        if (token.isBlank()) return "GitHub token missing hai."
        val req = authHeaders(
            token,
            Request.Builder().url("https://api.github.com/repos/$owner/$repo/contents/$path")
        ).build()
        return client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) return "Read failed (${resp.code}): $body"
            val obj = JSONObject(body)
            val encoded = obj.optString("content").replace("\n", "")
            val decoded = String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
            if (decoded.length > 4000) decoded.take(4000) + "\n...[truncated]" else decoded
        }
    }

    fun createOrUpdateFile(
        token: String,
        owner: String,
        repo: String,
        path: String,
        content: String,
        message: String
    ): String {
        if (token.isBlank()) return "GitHub token missing hai."
        val url = "https://api.github.com/repos/$owner/$repo/contents/$path"

        // Check existing SHA if updating
        var sha: String? = null
        val checkReq = authHeaders(token, Request.Builder().url(url)).build()
        client.newCall(checkReq).execute().use { resp ->
            if (resp.isSuccessful) {
                sha = JSONObject(resp.body?.string().orEmpty()).optString("sha", null)
            }
        }

        val payload = JSONObject()
            .put("message", message)
            .put("content", Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
        if (!sha.isNullOrBlank()) payload.put("sha", sha)

        val putReq = authHeaders(
            token,
            Request.Builder().url(url).put(payload.toString().toRequestBody(jsonMedia))
        ).build()

        return client.newCall(putReq).execute().use { resp ->
            if (resp.isSuccessful) "Committed $path to $owner/$repo successfully!"
            else "Commit failed (${resp.code}): ${resp.body?.string()}"
        }
    }
}
