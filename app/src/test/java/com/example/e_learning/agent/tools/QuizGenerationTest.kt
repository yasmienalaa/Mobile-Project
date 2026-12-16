package com.example.e_learning.agent.tools

import com.example.e_learning.entities.QuestionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuizGenerationTest {
    private fun q(id: Long, text: String) = QuestionEntity(
        questionId = id, quizId = 1, questionText = text,
        optionA = "a", optionB = "b", optionC = "c", optionD = "d", correctOption = "A", position = id.toInt()
    )

    @Test
    fun difficulty_normalizesFriendlyAndAppNames() {
        assertEquals("BEGINNER", Difficulty.normalize("Easy"))
        assertEquals("INTERMEDIATE", Difficulty.normalize(" medium "))
        assertEquals("ADVANCED", Difficulty.normalize("HARD"))
        assertEquals("ADVANCED", Difficulty.normalize("advanced"))
        assertNull(Difficulty.normalize("impossible"))
        assertNull(Difficulty.normalize(null))
    }

    @Test
    fun pickQuestions_respectsCountAndRemovesDuplicates() {
        val pool = listOf(q(1, "Same?"), q(2, " same? "), q(3, "Other?"), q(4, "Third?"))
        val picked = pickQuestions(pool, 3, Random(5))
        assertEquals(3, picked.size)
        assertEquals(3, picked.map { it.questionText.trim().lowercase() }.distinct().size)
    }

    @Test
    fun pickQuestions_returnsEverythingWhenPoolSmallerThanCount() {
        assertEquals(2, pickQuestions(listOf(q(1, "A?"), q(2, "B?")), 10).size)
    }

    @Test
    fun validated_trimsAndUppercasesCorrectOption() {
        val v = QuestionDraft(" Q? ", " a ", "b", "c", "d", " b ").validated()
        assertNotNull(v)
        assertEquals("Q?", v!!.questionText)
        assertEquals("B", v.correctOption)
    }

    @Test
    fun validated_rejectsBlankDuplicateOrTooLongContent() {
        assertNull(QuestionDraft("", "a", "b", "c", "d", "A").validated())
        assertNull(QuestionDraft("Q?", "a", "A", "c", "d", "A").validated())
        assertNull(QuestionDraft("Q?", "a", "b", "c", "", "A").validated())
        assertNull(QuestionDraft("Q?", "a", "b", "c", "d", "Z").validated())
        assertNull(QuestionDraft("x".repeat(501), "a", "b", "c", "d", "A").validated())
    }

    @Test
    fun parseQuestionDrafts_readsFencedJsonAndSkipsMalformedItems() {
        val raw = "```json\n[" +
            "{\"question\":\"What is 1+1?\",\"options\":[\"1\",\"2\",\"3\",\"4\"],\"correct\":\"B\"}," +
            "{\"question\":\"Broken\",\"options\":[\"only\",\"two\"],\"correct\":\"A\"}," +
            "\"not an object\"]\n```"
        val drafts = parseQuestionDrafts(raw)
        assertEquals(1, drafts.size)
        assertEquals("What is 1+1?", drafts[0].questionText)
        assertEquals("2", drafts[0].optionB)
        assertEquals("B", drafts[0].correctOption)
    }

    @Test
    fun parseQuestionDrafts_returnsEmptyForGarbage() {
        assertTrue(parseQuestionDrafts("sorry, I cannot do that").isEmpty())
        assertTrue(parseQuestionDrafts("[not json").isEmpty())
    }

    @Test
    fun sanitizeTopic_removesNewlinesAndSeparatorsAndLimitsLength() {
        assertEquals("loops while", sanitizeTopic("loops\n| while"))
        assertEquals(MAX_TOPIC_LENGTH, sanitizeTopic("x".repeat(500)).length)
    }

    @Test
    fun quizMeta_roundTrips_andIgnoresNonAiQuizzes() {
        val meta = QuizMeta.parse(QuizMeta.encode("Kotlin", "null safety", "ADVANCED"))!!
        assertEquals("Kotlin", meta.language)
        assertEquals("null safety", meta.topic)
        assertEquals("ADVANCED", meta.difficulty)
        assertNull(QuizMeta.parse("A normal admin description"))
    }
}
