package com.example.e_learning.agent

/** Local classroom demo: supply key at runtime; never embed a key in the APK or commit one.
 * Direct device requests expose the key to a modified device/network diagnostic. For a deployed
 * app use an authenticated server proxy and keep the Gemini API key on that server.
 */
object GeminiConfig {
    const val MODEL = "gemini-3.5-flash-lite"
    const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
}
