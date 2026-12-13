package com.example.e_learning.agent

import org.json.JSONArray
import org.json.JSONObject

/** Explicit allowlist; no SQL, arbitrary class loading or reflection from model output. */
class ToolDispatcher {
    private val registered = linkedMapOf<String, AgentTool>()

    fun register(tool: AgentTool) {
        require(tool.name.matches(Regex("[A-Za-z][A-Za-z0-9_]{0,63}")))
        require(!registered.containsKey(tool.name)) { "Duplicate tool: ${tool.name}" }
        registered[tool.name] = tool
    }

    fun declarations(): JSONArray = JSONArray().apply {
        registered.values.forEach { tool ->
            put(JSONObject().put("name", tool.name).put("description", tool.description)
                .put("parameters", tool.parameters))
        }
    }

    fun dispatch(name: String, args: JSONObject, studentId: Long): JSONObject {
        val tool = registered[name] ?: return error("Unknown tool")
        if (studentId <= 0L) return error("Student session required")
        val schema = tool.parameters
        val required = schema.optJSONArray("required") ?: JSONArray()
        for (i in 0 until required.length()) {
            val key = required.getString(i)
            if (!args.has(key) || args.isNull(key)) return error("Missing required argument: $key")
        }
        val props = schema.optJSONObject("properties") ?: JSONObject()
        val keys = args.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!props.has(key)) return error("Unexpected argument: $key")
            val type = props.optJSONObject(key)?.optString("type") ?: continue
            val value = args.opt(key)
            val valid = when (type.uppercase()) {
                "STRING" -> value is String
                "INTEGER", "NUMBER" -> value is Number
                "BOOLEAN" -> value is Boolean
                "ARRAY" -> value is JSONArray
                "OBJECT" -> value is JSONObject
                else -> true
            }
            if (!valid) return error("Invalid argument type: $key")
        }
        return try { tool.execute(args, studentId) }
        catch (_: Exception) { error("Tool execution failed") }
    }

    private fun error(message: String) = JSONObject().put("error", message)
}
