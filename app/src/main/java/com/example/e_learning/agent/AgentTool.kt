package com.example.e_learning.agent

import org.json.JSONObject

/** Stable contract for Member 2/3/4 tools. They register tools via ToolDispatcher.register(). */
interface AgentTool {
    val name: String
    val description: String
    /** JSON Schema object with type/properties/required. */
    val parameters: JSONObject
    /** This method executes off the UI thread. */
    fun execute(arguments: JSONObject, studentId: Long): JSONObject
}
