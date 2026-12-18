package com.example.e_learning.agent

import com.example.e_learning.BuildConfig

/** Classroom demo only. The key comes from the untracked root local.properties. */
object GeminiConfig {
    val API_KEY: String = BuildConfig.GEMINI_API_KEY
    const val MODEL = "gemini-3.5-flash-lite"
    const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent"
}
