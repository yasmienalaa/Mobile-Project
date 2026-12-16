package com.example.e_learning.agent.tools

/** Screens the agent can ask the app to open. Tools never touch Android UI classes. */
sealed interface AgentNavAction {
    data class OpenCourse(val courseId: Long) : AgentNavAction
    data class OpenLesson(val lessonId: Long) : AgentNavAction
    data class OpenQuiz(val quizId: Long) : AgentNavAction
}

fun interface AgentNavigator {
    fun navigate(action: AgentNavAction)
}