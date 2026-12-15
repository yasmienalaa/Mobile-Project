package com.example.e_learning.agent

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Demo transport. Use a trusted backend proxy before public release. */
class GeminiService(private val apiKey: String) {
    fun generate(contents: JSONArray, declarations: JSONArray): JSONObject {
        require(apiKey.isNotBlank()) { "Enter a Gemini API key for the local demo" }
        val request = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", AgentPrompts.SYSTEM))))
            .put("contents", contents)
        if (declarations.length() > 0) {
            request.put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
        }
        val connection = (URL(GeminiConfig.ENDPOINT).openConnection() as HttpURLConnection)
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 45000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("x-goog-api-key", apiKey)
            connection.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val statusText = when (status) {
                    400 -> "Bad Gemini request or unsupported tool schema"
                    401, 403 -> "Invalid API key or insufficient API access"
                    429 -> "Gemini rate limit exceeded; try later"
                    in 500..599 -> "Gemini service temporarily unavailable"
                    else -> "Gemini request failed ($status)"
                }
                throw IllegalStateException(statusText)
            }
            return JSONObject(body)
        } finally { connection.disconnect() }
    }
}
