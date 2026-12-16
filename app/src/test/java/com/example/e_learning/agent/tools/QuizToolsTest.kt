package com.example.e_learning.agent.tools

import com.example.e_learning.agent.ToolDispatcher
import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import com.example.e_learning.dao.QuizDao
import com.example.e_learning.entities.CourseEntity
import com.example.e_learning.entities.LessonEntity
import com.example.e_learning.entities.QuestionEntity
import com.example.e_learning.entities.QuizEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.random.Random

class QuizToolsTest {
    private val courseDao: CourseDao = mock()
    private val lessonDao: LessonDao = mock()
    private val quizDao: QuizDao = mock()
    private val enrollmentDao: EnrollmentDao = mock()
    private val navigator: AgentNavigator = mock()
    private val studentId = 7L

    private val kotlinBeginner = CourseEntity(1, "Kotlin Basics", "d", "Kotlin", "BEGINNER")
    private val kotlinAdvanced = CourseEntity(2, "Kotlin Pro", "d", "Kotlin", "ADVANCED")
    private val javaCourse = CourseEntity(3, "Java", "d", "Java", "BEGINNER")
    private val lesson = LessonEntity(lessonId = 10, courseId = 1, title = "Loops in Kotlin", position = 1)
    private val quiz = QuizEntity(quizId = 100, courseId = 1, lessonId = 10, title = "Loops quiz")

    private fun question(id: Long, text: String, quizId: Long = 100) = QuestionEntity(
        questionId = id, quizId = quizId, questionText = text,
        optionA = "a$id", optionB = "b$id", optionC = "c$id", optionD = "d$id",
        correctOption = "B", position = id.toInt()
    )

    private val saved = mutableListOf<Pair<QuizEntity, List<QuestionEntity>>>()
    private val saver = QuizSaver { q, qs -> saved.add(q to qs); 555L }

    @Before
    fun setUp() {
        runBlocking {
            whenever(courseDao.getEnrolledByUser(studentId)).thenReturn(listOf(kotlinBeginner, kotlinAdvanced))
            whenever(courseDao.getById(1L)).thenReturn(kotlinBeginner)
            whenever(lessonDao.getById(10L)).thenReturn(lesson)
            whenever(lessonDao.getLessonsForCourse(1L)).thenReturn(listOf(lesson))
            whenever(lessonDao.getLessonsForCourse(2L)).thenReturn(emptyList())
            whenever(enrollmentDao.isEnrolled(studentId, 1L)).thenReturn(true)
            whenever(quizDao.getQuizById(100L)).thenReturn(quiz)
            whenever(quizDao.getQuizzesByCourse(1L)).thenReturn(listOf(quiz))
            whenever(quizDao.getQuizzesByCourse(2L)).thenReturn(emptyList())
            whenever(quizDao.countQuestions(100L)).thenReturn(3)
            whenever(quizDao.getQuestions(100L)).thenReturn(
                listOf(question(1, "What is a for loop?"), question(2, "What is val?"), question(3, "Loop over a range?"))
            )
        }
    }

    private fun tool(generator: QuizQuestionGenerator?) =
        GenerateQuizTool(courseDao, lessonDao, quizDao, enrollmentDao, generator, saver, Random(1))

    private fun generate() = tool(null)
    private fun generate(generator: QuizQuestionGenerator) = tool(generator)

    private fun validDraft(n: Int) = QuestionDraft("Generated question $n?", "w$n", "x$n", "y$n", "z$n", "C")

    // ---- getAvailableQuizzes / getQuizDetails ----

    @Test
    fun getAvailableQuizzes_listsQuizzesOfEnrolledCoursesOnly() {
        val result = GetAvailableQuizzesTool(courseDao, quizDao, enrollmentDao).execute(JSONObject(), studentId)
        val quizzes = result.getJSONArray("quizzes")
        assertEquals(1, quizzes.length())
        assertEquals(100L, quizzes.getJSONObject(0).getLong("quizId"))
        assertEquals(3, quizzes.getJSONObject(0).getInt("questionCount"))
        assertEquals("BEGINNER", quizzes.getJSONObject(0).getString("difficulty"))
    }

    @Test
    fun getAvailableQuizzes_languageFilterWithNoMatchReturnsMessage() {
        val result = GetAvailableQuizzesTool(courseDao, quizDao, enrollmentDao)
            .execute(JSONObject().put("language", "Python"), studentId)
        assertEquals(0, result.getInt("totalMatches"))
        assertTrue(result.has("message"))
    }

    @Test
    fun getQuizDetails_returnsCountsButNeverAnswers() {
        val result = GetQuizDetailsTool(courseDao, lessonDao, quizDao, enrollmentDao)
            .execute(JSONObject().put("quizId", 100), studentId)
        assertEquals(3, result.getInt("questionCount"))
        assertEquals(3, result.getInt("totalPoints"))
        assertEquals("Loops in Kotlin", result.getString("lessonTitle"))
        assertFalse(result.toString().contains("correctOption"))
    }

    @Test
    fun getQuizDetails_notEnrolledIsRefused() {
        runBlocking { whenever(enrollmentDao.isEnrolled(studentId, 1L)).thenReturn(false) }
        val result = GetQuizDetailsTool(courseDao, lessonDao, quizDao, enrollmentDao)
            .execute(JSONObject().put("quizId", 100), studentId)
        assertTrue(result.has("error"))
    }

    // ---- openQuiz ----

    private fun openQuiz() = OpenQuizTool(quizDao, enrollmentDao, navigator)

    @Test
    fun openQuiz_enrolledStudent_navigates() {
        val result = openQuiz().execute(JSONObject().put("quizId", 100), studentId)
        assertTrue(result.getBoolean("opened"))
        verify(navigator).navigate(AgentNavAction.OpenQuiz(100L))
    }

    @Test
    fun openQuiz_unknownQuiz_isRefused() {
        assertTrue(openQuiz().execute(JSONObject().put("quizId", 999), studentId).has("error"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }

    @Test
    fun openQuiz_notEnrolled_isRefused() {
        runBlocking { whenever(enrollmentDao.isEnrolled(studentId, 1L)).thenReturn(false) }
        assertTrue(openQuiz().execute(JSONObject().put("quizId", 100), studentId).getString("error").contains("not enrolled"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }

    @Test
    fun openQuiz_quizWithoutQuestions_isRefused() {
        runBlocking { whenever(quizDao.countQuestions(100L)).thenReturn(0) }
        assertTrue(openQuiz().execute(JSONObject().put("quizId", 100), studentId).has("error"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }

    // ---- generateQuiz ----

    @Test
    fun generateQuiz_usesDatabaseQuestionsWhenEnough() {
        val result = generate().execute(JSONObject().put("language", "Kotlin").put("questionCount", 2), studentId)
        assertTrue(result.getBoolean("created"))
        assertEquals(555L, result.getLong("quizId"))
        assertEquals(2, result.getInt("fromDatabase"))
        assertEquals(0, result.getInt("generatedByAi"))
        assertEquals(2, saved.single().second.size)
        assertEquals(10L, saved.single().first.lessonId)
    }

    @Test
    fun generateQuiz_filtersByTopic() {
        val result = generate().execute(
            JSONObject().put("language", "Kotlin").put("topic", "val").put("questionCount", 5), studentId
        )
        // Only "What is val?" mentions the topic; no generator, so one question and a note.
        assertEquals(1, result.getInt("questionCount"))
        assertTrue(result.has("note"))
        assertEquals("What is val?", saved.single().second.single().questionText)
    }

    @Test
    fun generateQuiz_difficultyUsesCourseLevel_advancedHasNoQuestionsSoLlmFillsIn() {
        val result = generate { _, _, difficulty, count ->
            assertEquals("ADVANCED", difficulty)
            (1..count).map { validDraft(it) }
        }.execute(JSONObject().put("language", "Kotlin").put("difficulty", "hard").put("questionCount", 3), studentId)
        assertEquals(0, result.getInt("fromDatabase"))
        assertEquals(3, result.getInt("generatedByAi"))
        assertEquals("ADVANCED", result.getString("difficulty"))
    }

    @Test
    fun generateQuiz_dropsInvalidLlmQuestionsBeforeSaving() {
        val bad = listOf(
            QuestionDraft("", "a", "b", "c", "d", "A"),
            QuestionDraft("Dup options?", "same", "same", "c", "d", "A"),
            QuestionDraft("Bad answer?", "a", "b", "c", "d", "E"),
            validDraft(1)
        )
        val result = generate { _, _, _, _ -> bad }
            .execute(JSONObject().put("language", "Kotlin").put("difficulty", "hard").put("questionCount", 3), studentId)
        assertEquals(1, result.getInt("generatedByAi"))
        assertEquals(1, saved.single().second.size)
        assertTrue(result.has("note"))
    }

    @Test
    fun generateQuiz_neverDuplicatesExistingQuestionText() {
        val dup = QuestionDraft("what is VAL?", "a", "b", "c", "d", "A")
        val result = generate { _, _, _, _ -> listOf(dup, validDraft(9)) }
            .execute(JSONObject().put("language", "Kotlin").put("topic", "val").put("questionCount", 2), studentId)
        assertEquals(1, result.getInt("fromDatabase"))
        assertEquals(1, result.getInt("generatedByAi"))
    }

    @Test
    fun generateQuiz_llmFailureStillReturnsDatabaseQuestions() {
        val result = generate { _, _, _, _ -> throw IllegalStateException("rate limit") }
            .execute(JSONObject().put("language", "Kotlin").put("questionCount", 5), studentId)
        assertEquals(3, result.getInt("questionCount"))
        assertTrue(result.getString("note").contains("failed"))
    }

    @Test
    fun generateQuiz_noQuestionsAnywhere_returnsErrorAndSavesNothing() {
        val result = generate().execute(
            JSONObject().put("language", "Kotlin").put("difficulty", "hard"), studentId
        )
        assertTrue(result.has("error"))
        assertTrue(saved.isEmpty())
    }

    @Test
    fun generateQuiz_requiresEnrollmentInALanguageCourse() {
        val result = generate().execute(JSONObject().put("language", "Rust"), studentId)
        assertTrue(result.getString("error").contains("not enrolled"))
        assertTrue(saved.isEmpty())
    }

    @Test
    fun generateQuiz_languageRequiredWithoutBaseQuiz() {
        assertTrue(generate().execute(JSONObject(), studentId).getString("error").contains("language"))
    }

    @Test
    fun generateQuiz_invalidDifficultyIsRejected() {
        val result = generate().execute(JSONObject().put("language", "Kotlin").put("difficulty", "insane"), studentId)
        assertTrue(result.has("error"))
    }

    @Test
    fun generateQuiz_questionCountIsClampedToMaximum() {
        val result = generate { _, _, _, count -> (1..count).map { validDraft(it) } }.execute(
            JSONObject().put("language", "Kotlin").put("difficulty", "hard").put("questionCount", 500), studentId
        )
        assertEquals(MAX_QUIZ_QUESTIONS, result.getInt("questionCount"))
    }

    @Test
    fun generateQuiz_changeDifficultyOfExistingQuiz_inheritsLanguageAndTopic() {
        var seen: Triple<String, String, String>? = null
        val result = generate { lang, topic, difficulty, count ->
            seen = Triple(lang, topic, difficulty)
            (1..count).map { validDraft(it) }
        }.execute(JSONObject().put("basedOnQuizId", 100).put("difficulty", "hard").put("questionCount", 2), studentId)
        assertTrue(result.getBoolean("created"))
        assertEquals("ADVANCED", result.getString("difficulty"))
        assertEquals("Kotlin", seen!!.first)
        assertEquals("Loops quiz", seen!!.second)
        assertEquals(10L, saved.single().first.lessonId)
    }

    @Test
    fun generateQuiz_savedQuizCarriesMetadataForLaterDifficultyChanges() {
        generate { _, _, _, count -> (1..count).map { validDraft(it) } }
            .execute(JSONObject().put("language", "Kotlin").put("difficulty", "hard").put("topic", "coroutines").put("questionCount", 1), studentId)
        val meta = QuizMeta.parse(saved.single().first.description)!!
        assertEquals("Kotlin", meta.language)
        assertEquals("coroutines", meta.topic)
        assertEquals("ADVANCED", meta.difficulty)
    }

    @Test
    fun generateQuiz_explicitLessonOutsideEnrolledCoursesIsRefused() {
        runBlocking { whenever(lessonDao.getById(77L)).thenReturn(LessonEntity(77, 3, "Java lesson", position = 1)) }
        val result = generate().execute(JSONObject().put("language", "Kotlin").put("lessonId", 77), studentId)
        assertTrue(result.has("error"))
        assertTrue(saved.isEmpty())
    }

    @Test
    fun dispatcher_exposesAllFourQuizTools() {
        val dispatcher = ToolDispatcher()
        QuizTools.register(dispatcher, courseDao, lessonDao, quizDao, enrollmentDao, navigator, null, saver)
        val declarations = dispatcher.declarations()
        val names = (0 until declarations.length()).map { declarations.getJSONObject(it).getString("name") }.toSet()
        assertEquals(setOf("getAvailableQuizzes", "getQuizDetails", "generateQuiz", "openQuiz"), names)
    }

    @Test
    fun dispatcher_rejectsOpenQuizWithoutQuizId() {
        val dispatcher = ToolDispatcher()
        QuizTools.register(dispatcher, courseDao, lessonDao, quizDao, enrollmentDao, navigator, null, saver)
        assertTrue(dispatcher.dispatch("openQuiz", JSONObject(), studentId).getString("error").contains("quizId"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }
}
