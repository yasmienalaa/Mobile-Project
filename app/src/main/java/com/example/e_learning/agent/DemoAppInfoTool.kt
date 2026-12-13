package com.example.e_learning.agent

import org.json.JSONObject

/** A read-only smoke-test tool, not an implementation of other members' course/quiz tools. */
class DemoAppInfoTool : AgentTool {
    override val name = "get_learnmate_app_info"
    override val description = "Get basic LearnMate app capabilities; use for questions about what this app does."
    override val parameters = JSONObject().put("type", "OBJECT")
        .put("properties", JSONObject()).put("required", org.json.JSONArray())
    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = JSONObject()
        .put("app", "LearnMate")
        .put("capabilities", "Browse courses, read lessons, take quizzes, review study progress")
        .put("note", "Detailed student records need separate registered tools")
}
