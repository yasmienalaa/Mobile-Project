package com.example.e_learning.agent

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Demo transport. Use a trusted backend proxy before public release. */
class GeminiService(private val apiKey: String) {

    companion object {
        private const val MAX_ATTEMPTS = 3
        private const val INITIAL_RETRY_DELAY_MS = 1000L
    }
    fun generate(contents: JSONArray, declarations: JSONArray): JSONObject =
        generateWith(AgentPrompts.SYSTEM, contents, declarations, jsonOutput = false)

    /** Same transport with a custom system prompt; [jsonOutput] asks Gemini for raw JSON text. */
    fun generateWith(
        systemPrompt: String,
        contents: JSONArray,
        declarations: JSONArray,
        jsonOutput: Boolean
    ): JSONObject {
        require(apiKey.isNotBlank()) { "Enter a Gemini API key for the local demo" }
        val request = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            .put("contents", contents)
        if (jsonOutput) {
            request.put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
        }
        if (declarations.length() > 0) {
            request.put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
        }
        var attempt = 0

        while (true) {
            attempt++

            try {
                return executeRequest(request)
            } catch (e: RetryableGeminiException) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw IllegalStateException(
                        "Gemini service temporarily unavailable after $attempt attempts",
                        e
                    )
                }

                Thread.sleep(INITIAL_RETRY_DELAY_MS * (1L shl (attempt - 1)))
            } catch (e: java.io.IOException) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw IllegalStateException(
                        "Unable to connect to Gemini after $attempt attempts",
                        e
                    )
                }

                Thread.sleep(INITIAL_RETRY_DELAY_MS * (1L shl (attempt - 1)))
            }
        }
    }
    private fun executeRequest(request: JSONObject): JSONObject {
        val connection =
            URL(GeminiConfig.ENDPOINT).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 45000
            connection.doOutput = true

            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=utf-8"
            )
            connection.setRequestProperty("x-goog-api-key", apiKey)

            connection.outputStream.use {
                it.write(request.toString().toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode

            val body = (
                    if (status in 200..299) connection.inputStream
                    else connection.errorStream
                    )?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (status !in 200..299) {
                val statusText = when (status) {
                    400 -> "Bad Gemini request or unsupported tool schema"
                    401, 403 -> "Invalid API key or insufficient API access"
                    429 -> "Gemini rate limit exceeded; try later"
                    in 500..599 -> "Gemini service temporarily unavailable"
                    else -> "Gemini request failed ($status)"
                }

                if (status in 500..599 || status == 429) {
                    throw RetryableGeminiException(statusText)
                }

                throw IllegalStateException(statusText)
            }

            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private class RetryableGeminiException(message: String) : Exception(message)
}
