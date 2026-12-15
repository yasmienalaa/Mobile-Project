package com.example.e_learning

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.e_learning.agent.AgentController
import com.example.e_learning.agent.AgentTool
import com.example.e_learning.agent.ToolDispatcher
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AgentWorkflowTest {
    @Test fun toolDispatcherRejectsUnknownTool() {
        val result = ToolDispatcher().dispatch("delete_everything", JSONObject(), 4L)
        assertTrue(result.has("error"))
    }

    @Test fun modelFunctionCallGetsExecutedAndReturned() {
        val dispatcher = ToolDispatcher()
        dispatcher.register(object : AgentTool {
            override val name = "hello_tool"
            override val description = "Test a small tool"
            override val parameters = JSONObject().put("type", "OBJECT")
                .put("properties", JSONObject().put("name", JSONObject().put("type", "STRING")))
                .put("required", JSONArray().put("name"))
            override fun execute(arguments: JSONObject, studentId: Long): JSONObject =
                JSONObject().put("greeting", "Hello ${arguments.getString("name")}")
        })
        var requestCount = 0
        val controller = AgentController({ contents, tools ->
            requestCount++
            if (requestCount == 1) {
                assertEquals("hello_tool", tools.getJSONObject(0).getString("name"))
                val call = JSONObject().put("name", "hello_tool")
                    .put("args", JSONObject().put("name", "Sara"))
                val content = JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("functionCall", call)
                ))
                JSONObject().put("candidates", JSONArray().put(
                    JSONObject().put("content", content)
                ))
            } else {
                val last = contents.getJSONObject(contents.length() - 1)
                    .getJSONArray("parts").getJSONObject(0).getJSONObject("functionResponse")
                assertEquals("Hello Sara", last.getJSONObject("response").getString("greeting"))
                val content = JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("text", "Hello Sara!")
                ))
                JSONObject().put("candidates", JSONArray().put(
                    JSONObject().put("content", content)
                ))
            }
        }, dispatcher, 4L)
        assertEquals("Hello Sara!", controller.send("Please say hello to Sara"))
        assertEquals(2, requestCount)
    }
}
