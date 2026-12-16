package com.example.e_learning.data

import com.example.e_learning.entities.QuestionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuizScoringTest {
    private fun q(id: Long, correct: String, points: Int = 1) = QuestionEntity(
        questionId = id, quizId = 1, questionText = "Q$id",
        optionA = "a", optionB = "b", optionC = "c", optionD = "d",
        correctOption = correct, points = points, position = id.toInt()
    )

    private val questions = listOf(q(1, "A"), q(2, "B", points = 3), q(3, "C"))

    @Test
    fun allCorrect_givesFullScore() {
        val answers = QuizScoring.buildAnswers(questions, mapOf(1L to "A", 2L to "B", 3L to "C"))
        assertEquals(5, QuizScoring.score(answers))
        assertEquals(5, QuizScoring.maxScore(answers))
    }

    @Test
    fun wrongAndUnanswered_earnNothing_butCountInMax() {
        val answers = QuizScoring.buildAnswers(questions, mapOf(1L to "D", 2L to "B"))
        assertEquals(3, QuizScoring.score(answers))
        assertEquals(5, QuizScoring.maxScore(answers))
        assertNull(answers[2].selectedOption)
    }

    @Test
    fun invalidChoice_isTreatedAsUnanswered() {
        val answers = QuizScoring.buildAnswers(questions, mapOf(1L to "Z", 2L to "b"))
        assertEquals(0, QuizScoring.score(answers))
        assertNull(answers[0].selectedOption)
        assertNull(answers[1].selectedOption)
    }

    @Test
    fun answersKeepQuestionSnapshotAndPosition() {
        val answers = QuizScoring.buildAnswers(questions, mapOf(2L to "B"))
        assertEquals("Q2", answers[1].questionText)
        assertEquals(3, answers[1].pointsAwarded)
        assertEquals(2, answers[1].position)
    }

    @Test
    fun percentage_handlesZeroMaxAndRoundsDown() {
        assertEquals(0, QuizScoring.percentage(0, 0))
        assertEquals(66, QuizScoring.percentage(2, 3))
        assertEquals(100, QuizScoring.percentage(5, 5))
    }
}
