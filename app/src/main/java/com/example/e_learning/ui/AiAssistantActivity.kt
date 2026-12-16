package com.example.e_learning.ui

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.e_learning.R
import com.example.e_learning.agent.AgentController
import com.example.e_learning.agent.GeminiService
import com.example.e_learning.agent.ToolDispatcher
import com.example.e_learning.auth.Role
import com.example.e_learning.auth.SessionManager
import java.util.concurrent.Executors
import android.content.Intent
import com.example.e_learning.CourseDetailsActivity
import com.example.e_learning.LessonDetailsActivity
import com.example.e_learning.agent.tools.AgentNavAction
import com.example.e_learning.agent.tools.AgentNavigator
import com.example.e_learning.agent.tools.CourseLessonTools
import com.example.e_learning.agent.tools.QuizTools
import com.example.e_learning.agent.GeminiQuizQuestionGenerator
import com.example.e_learning.quiz.QuizActivity
import com.example.e_learning.database.AppDatabase
import java.util.concurrent.atomic.AtomicReference

class AiAssistantActivity : AppCompatActivity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var messages: LinearLayout
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private lateinit var status: TextView
    private var controller: AgentController? = null
    private var busy = false
    private val pendingNavigation = AtomicReference<AgentNavAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SessionManager(this)
        if (session.role != Role.STUDENT || session.userId == null) {
            finish()
            return
        }
        setContentView(R.layout.activity_ai_assistant)
        messages = findViewById(R.id.aiMessages)
        input = findViewById(R.id.aiMessageInput)
        sendButton = findViewById(R.id.aiSendButton)
        status = findViewById(R.id.aiStatus)
        findViewById<View>(R.id.aiBackButton).setOnClickListener { finish() }
        sendButton.setOnClickListener { sendMessage() }
        addMessage("LearnMate", "Hi! I can help explain topics. App-specific tools from the team will be added here.")
        askForDemoKey(session.userId!!)
    }

    private fun askForDemoKey(studentId: Long) {
        val field = EditText(this).apply {
            hint = "Gemini API key (temporary, not saved)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val holder = LinearLayout(this).apply {
            setPadding(32, 8, 32, 4)
            addView(field)
        }
        AlertDialog.Builder(this)
            .setTitle("Gemini classroom demo")
            .setMessage("Enter a freshly rotated key. The key is used in memory only and is not saved. For public deployment, use a backend proxy instead.")
            .setView(holder)
            .setPositiveButton("Connect") { _, _ ->
                val key = field.text.toString().trim()
                field.text.clear()
                if (key.isBlank()) { status.text = "Gemini not connected"; return@setPositiveButton }
                val service = GeminiService(key)
                val dispatcher = ToolDispatcher().apply {
                    val db = AppDatabase.getInstance(this@AiAssistantActivity)
                    val navigator = AgentNavigator { pendingNavigation.set(it) }
                    CourseLessonTools.register(this, db, navigator)
                    QuizTools.register(this, db, navigator, GeminiQuizQuestionGenerator(service))
                }
                controller = AgentController(service::generate, dispatcher, studentId)
                status.text = "Gemini ready • course, lesson and quiz tools ready"
            }
            .setNegativeButton("Cancel") { _, _ -> status.text = "Not connected — reopen this screen to configure" }
            .show()
    }

    private fun sendMessage() {
        if (busy) return
        val agent = controller
        if (agent == null) { Toast.makeText(this, "Connect Gemini first", Toast.LENGTH_SHORT).show(); return }
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        input.text.clear()
        addMessage("You", text)
        busy = true
        sendButton.isEnabled = false
        status.text = "Thinking..."
        executor.execute {
            val result = runCatching { agent.send(text) }
            runOnUiThread {
                busy = false
                sendButton.isEnabled = true
                status.text = if (result.isSuccess) "Gemini ready" else "Request failed"
                addMessage("LearnMate", result.getOrElse { it.message ?: "Unable to contact Gemini" })
                pendingNavigation.getAndSet(null)?.let(::openScreen)
            }
        }
    }

    private fun addMessage(author: String, body: String) {
        val view = TextView(this).apply {
            text = "$author:  $body"
            textSize = 15f
            setTextColor(getColor(R.color.sage_text))
            setPadding(18, 16, 18, 16)
        }
        messages.addView(view)
        findViewById<View>(R.id.aiScroll).post {
            (findViewById<View>(R.id.aiScroll) as android.widget.ScrollView).fullScroll(View.FOCUS_DOWN)
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun openScreen(action: AgentNavAction) {
        val intent = when (action) {
            is AgentNavAction.OpenCourse ->
                Intent(this, CourseDetailsActivity::class.java)
                    .putExtra(CourseDetailsActivity.EXTRA_COURSE_ID, action.courseId)
            is AgentNavAction.OpenLesson ->
                Intent(this, LessonDetailsActivity::class.java)
                    .putExtra(LessonDetailsActivity.EXTRA_LESSON_ID, action.lessonId)
            is AgentNavAction.OpenQuiz ->
                Intent(this, QuizActivity::class.java)
                    .putExtra(QuizActivity.EXTRA_QUIZ_ID, action.quizId)
        }
        startActivity(intent)
    }
}
