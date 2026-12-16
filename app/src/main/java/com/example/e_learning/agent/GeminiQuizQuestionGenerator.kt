package com.example.e_learning.agent

import com.example.e_learning.agent.tools.QuestionDraft
import com.example.e_learning.agent.tools.QUESTION_SYSTEM_PROMPT
import com.example.e_learning.agent.tools.QuizQuestionGenerator
import com.example.e_learning.agent.tools.buildQuestionPrompt
import com.example.e_learning.agent.tools.parseQuestionDrafts
import org.json.JSONArray
import org.json.JSONObject

/** Asks Gemini (JSON mode, no tools) for candidate questions. The tool validates them afterwards. */
class GeminiQuizQuestionGenerator(private val service: GeminiService) : QuizQuestionGenerator {
    override fun generate(language: String, topic: String, difficulty: String, count: Int): List<QuestionDraft> {
        val message = JSONObject().put("role", "user").put(
            "parts", JSONArray().put(JSONObject().put("text", buildQuestionPrompt(language, topic, difficulty, count)))
        )
        val response = service.generateWith(QUESTION_SYSTEM_PROMPT, JSONArray().put(message), JSONArray(), jsonOutput = true)
        val parts = response.optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts") ?: return emptyList()
        val text = (0 until parts.length()).joinToString("\n") { parts.optJSONObject(it)?.optString("text").orEmpty() }
        return parseQuestionDrafts(text)
    }
}
