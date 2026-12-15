package com.example.e_learning.agent

import org.json.JSONArray
import org.json.JSONObject

/** Turn-based agent loop: LLM selects functions; dispatcher executes registered tools. */
class AgentController(
    private val sendToGemini: (JSONArray, JSONArray) -> JSONObject,
    private val dispatcher: ToolDispatcher,
    private val studentId: Long
) {
    private val contents = JSONArray()
    private val maxToolRounds = 4

    @Synchronized
    fun send(text: String): String {
        require(text.isNotBlank()) { "Type a question" }
        require(studentId > 0L) { "Student session required" }
        contents.put(message("user", JSONArray().put(JSONObject().put("text", text.take(4000)))))
        var rounds = 0
        while (true) {
            val response = sendToGemini(contents, dispatcher.declarations())
            val candidates = response.optJSONArray("candidates")
            val content = candidates?.optJSONObject(0)?.optJSONObject("content")
                ?: return "The model returned no response. Please try again."
            val parts = content.optJSONArray("parts") ?: JSONArray()
            // Preserve the entire model part list (including function-call thought signatures).
            contents.put(message("model", parts))
            val calls = mutableListOf<JSONObject>()
            val texts = mutableListOf<String>()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                part.optJSONObject("functionCall")?.let { calls.add(it) }
                part.optString("text").takeIf { it.isNotBlank() }?.let { texts.add(it) }
            }
            if (calls.isEmpty()) return texts.joinToString("\n").ifBlank { "No text was returned." }
            if (++rounds > maxToolRounds) return "Too many tool requests. Please simplify your question."
            val functionResponses = JSONArray()
            calls.forEach { call ->
                val name = call.optString("name")
                val args = call.optJSONObject("args") ?: JSONObject()
                val result = dispatcher.dispatch(name, args, studentId)
                val responsePart = JSONObject().put("name", name).put("response", result)
                if (call.has("id")) responsePart.put("id", call.get("id"))
                functionResponses.put(JSONObject().put("functionResponse", responsePart))
            }
            contents.put(message("user", functionResponses))
        }
    }

    private fun message(role: String, parts: JSONArray) = JSONObject().put("role", role).put("parts", parts)
}
