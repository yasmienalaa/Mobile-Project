package com.example.e_learning.data

import com.example.e_learning.entities.QuestionEntity
import com.example.e_learning.entities.QuizAnswerEntity

/** Pure scoring rules, kept free of Android/Room so they can be unit tested. */
object QuizScoring {
    val OPTIONS = listOf("A", "B", "C", "D")

    /** One snapshot row per question; an unanswered or invalid choice earns no points. */
    fun buildAnswers(questions: List<QuestionEntity>, selected: Map<Long, String>): List<QuizAnswerEntity> =
        questions.map { q ->
            val choice = selected[q.questionId]?.takeIf { it in OPTIONS }
            QuizAnswerEntity(
                resultId = 0L, questionId = q.questionId, questionText = q.questionText,
                optionA = q.optionA, optionB = q.optionB, optionC = q.optionC, optionD = q.optionD,
                selectedOption = choice, correctOption = q.correctOption,
                pointsAwarded = if (choice == q.correctOption) q.points else 0,
                maxPoints = q.points, position = q.position
            )
        }

    fun score(answers: List<QuizAnswerEntity>): Int = answers.sumOf { it.pointsAwarded }

    fun maxScore(answers: List<QuizAnswerEntity>): Int = answers.sumOf { it.maxPoints }

    /** Whole-number percentage, 0 when the quiz has no points. */
    fun percentage(score: Int, maxScore: Int): Int = if (maxScore > 0) score * 100 / maxScore else 0
}
