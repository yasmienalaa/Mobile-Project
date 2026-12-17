package com.example.e_learning.agent

/**
 * CLASSROOM DEMO ONLY.
 * Paste a NEW Gemini API key here before running the app.
 * This key is packaged inside the APK and must not be considered secret.
 * Do not reuse a personal/production key or publish it to a public GitHub repository.
 */
object GeminiConfig {
    const val API_KEY = "YOUR_GEMINI_API_KEY_HERE"
    const val MODEL = "gemini-2.5-flash-lite"
    const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
}
