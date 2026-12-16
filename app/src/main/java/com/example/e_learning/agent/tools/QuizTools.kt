package com.example.e_learning.agent.tools

import androidx.room.withTransaction
import com.example.e_learning.agent.AgentTool
import com.example.e_learning.agent.ToolDispatcher
import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import com.example.e_learning.dao.QuizDao
import com.example.e_learning.database.AppDatabase
import com.example.e_learning.entities.CourseEntity
import com.example.e_learning.entities.QuestionEntity
import com.example.e_learning.entities.QuizEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

/** Saves a quiz and its questions atomically and returns the new quizId. */
fun interface QuizSaver {
    suspend fun save(quiz: QuizEntity, questions: List<QuestionEntity>): Long
}

object QuizTools {

    fun register(
        dispatcher: ToolDispatcher,
        database: AppDatabase,
        navigator: AgentNavigator,
        generator: QuizQuestionGenerator? = null
    ) = register(
        dispatcher, database.courseDao(), database.lessonDao(), database.quizDao(),
        database.enrollmentDao(), navigator, generator
    ) { quiz, questions ->
        database.withTransaction {
            val id = database.quizDao().insertQuiz(quiz)
            database.quizDao().insertQuestions(questions.mapIndexed { i, q -> q.copyInto(id, i + 1) })
            id
        }
    }

    fun register(
        dispatcher: ToolDispatcher,
        courseDao: CourseDao,
        lessonDao: LessonDao,
        quizDao: QuizDao,
        enrollmentDao: EnrollmentDao,
        navigator: AgentNavigator,
        generator: QuizQuestionGenerator?,
        saver: QuizSaver
    ) {
        listOf<AgentTool>(
            GetAvailableQuizzesTool(courseDao, quizDao, enrollmentDao),
            GetQuizDetailsTool(courseDao, lessonDao, quizDao, enrollmentDao),
            GenerateQuizTool(courseDao, lessonDao, quizDao, enrollmentDao, generator, saver),
            OpenQuizTool(quizDao, enrollmentDao, navigator)
        ).forEach { dispatcher.register(it) }
    }
}

private fun difficultyOf(quiz: QuizEntity, course: CourseEntity?): String =
    QuizMeta.parse(quiz.description)?.difficulty?.let(Difficulty::normalize)
        ?: Difficulty.normalize(course?.level)
        ?: Difficulty.BEGINNER

class GetAvailableQuizzesTool(
    private val courseDao: CourseDao,
    private val quizDao: QuizDao,
    private val enrollmentDao: EnrollmentDao
) : AgentTool {
    override val name = "getAvailableQuizzes"
    override val description = "List quizzes in the courses the student is enrolled in, with quizId, " +
            "title, course, question count and difficulty. Optionally filter by programming language or courseId. " +
            "Use it to find a quizId before opening a quiz."
    override val parameters = toolSchema(
        emptyList(),
        Prop("language", "STRING", "Optional programming language, e.g. Kotlin"),
        Prop("courseId", "INTEGER", "Optional course id to list quizzes of one course")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val language = arguments.optTrimmed("language")
        val courseId = arguments.positiveId("courseId")
        val courses = courseDao.getEnrolledByUser(studentId).filter {
            (language == null || it.language.equals(language, ignoreCase = true)) &&
                (courseId == null || it.courseId == courseId)
        }
        val items = JSONArray()
        var total = 0
        for (course in courses) {
            for (quiz in quizDao.getQuizzesByCourse(course.courseId)) {
                total++
                if (items.length() >= MAX_RESULTS) continue
                items.put(
                    JSONObject()
                        .put("quizId", quiz.quizId)
                        .put("title", quiz.title)
                        .put("courseId", course.courseId)
                        .put("courseTitle", course.title)
                        .put("language", course.language)
                        .put("lessonId", quiz.lessonId)
                        .put("difficulty", difficultyOf(quiz, course))
                        .put("questionCount", quizDao.countQuestions(quiz.quizId))
                )
            }
        }
        val result = JSONObject().put("totalMatches", total).put("returned", items.length()).put("quizzes", items)
        if (total == 0) result.put("message", "No quizzes found in the student's enrolled courses.")
        result
    }
}

class GetQuizDetailsTool(
    private val courseDao: CourseDao,
    private val lessonDao: LessonDao,
    private val quizDao: QuizDao,
    private val enrollmentDao: EnrollmentDao
) : AgentTool {
    override val name = "getQuizDetails"
    override val description = "Get details of one quiz: course, lesson, difficulty, question count and " +
            "total points. Never includes the questions' answers."
    override val parameters = toolSchema(
        listOf("quizId"),
        Prop("quizId", "INTEGER", "Id of the quiz")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val quizId = arguments.positiveId("quizId")
            ?: return@runBlocking toolError("quizId must be a positive integer")
        val quiz = quizDao.getQuizById(quizId)
            ?: return@runBlocking toolError("Quiz not found: $quizId. Use getAvailableQuizzes to find valid ids.")
        if (!enrollmentDao.isEnrolled(studentId, quiz.courseId)) {
            return@runBlocking toolError("The student is not enrolled in this quiz's course.")
        }
        val course = courseDao.getById(quiz.courseId)
        val questions = quizDao.getQuestions(quizId)
        JSONObject()
            .put("quizId", quiz.quizId)
            .put("title", quiz.title)
            .put("courseId", quiz.courseId)
            .put("courseTitle", course?.title ?: "")
            .put("language", course?.language ?: "")
            .put("lessonId", quiz.lessonId)
            .put("lessonTitle", lessonDao.getById(quiz.lessonId)?.title ?: "")
            .put("difficulty", difficultyOf(quiz, course))
            .put("questionCount", questions.size)
            .put("totalPoints", questions.sumOf { it.points })
    }
}

class OpenQuizTool(
    private val quizDao: QuizDao,
    private val enrollmentDao: EnrollmentDao,
    private val navigator: AgentNavigator
) : AgentTool {
    override val name = "openQuiz"
    override val description = "Open the quiz screen so the student can take a quiz. Needs a quizId " +
            "from getAvailableQuizzes or generateQuiz; never guess ids. Fails if the quiz does not exist, " +
            "has no questions, or the student is not enrolled in its course."
    override val parameters = toolSchema(
        listOf("quizId"),
        Prop("quizId", "INTEGER", "Id of the quiz to open")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val quizId = arguments.positiveId("quizId")
            ?: return@runBlocking toolError("quizId must be a positive integer")
        val quiz = quizDao.getQuizById(quizId)
            ?: return@runBlocking toolError("Quiz not found: $quizId. Use getAvailableQuizzes to find valid ids.")
        if (!enrollmentDao.isEnrolled(studentId, quiz.courseId)) {
            return@runBlocking toolError("The student is not enrolled in this quiz's course, so it is locked.")
        }
        if (quizDao.countQuestions(quizId) == 0) {
            return@runBlocking toolError("This quiz has no questions yet.")
        }
        navigator.navigate(AgentNavAction.OpenQuiz(quiz.quizId))
        JSONObject().put("opened", true).put("quizId", quiz.quizId).put("title", quiz.title)
    }
}

/**
 * Builds a quiz for the student from questions already in the database (same language, topic and
 * difficulty), topping up with LLM-written questions that are validated before being saved.
 * The new quiz is stored under a lesson of an enrolled course so the existing quiz screen can run it.
 */
class GenerateQuizTool(
    private val courseDao: CourseDao,
    private val lessonDao: LessonDao,
    private val quizDao: QuizDao,
    private val enrollmentDao: EnrollmentDao,
    private val generator: QuizQuestionGenerator?,
    private val saver: QuizSaver,
    private val random: Random = Random.Default
) : AgentTool {
    override val name = "generateQuiz"
    override val description = "Create a new quiz for the student (this saves data, so confirm the details " +
            "with the student first). Choose by programming language, topic, difficulty (easy/medium/hard) and " +
            "number of questions. To change the difficulty of an existing quiz, pass its quizId as " +
            "basedOnQuizId with the new difficulty. Returns a quizId; then call openQuiz if the student wants to start."
    override val parameters = toolSchema(
        emptyList(),
        Prop("language", "STRING", "Programming language, e.g. Kotlin. Required unless basedOnQuizId is given"),
        Prop("topic", "STRING", "Topic such as loops or null safety (optional)"),
        Prop("difficulty", "STRING", "easy, medium or hard (optional; defaults to the course level)"),
        Prop("questionCount", "INTEGER", "Number of questions, 1 to $MAX_QUIZ_QUESTIONS (default $DEFAULT_QUIZ_QUESTIONS)"),
        Prop("lessonId", "INTEGER", "Optional lesson to attach the quiz to"),
        Prop("basedOnQuizId", "INTEGER", "Optional existing quiz whose language and topic to reuse")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val requestedDifficulty = arguments.optTrimmed("difficulty")
        val difficultyArg = Difficulty.normalize(requestedDifficulty)
        if (requestedDifficulty != null && difficultyArg == null) {
            return@runBlocking toolError("difficulty must be easy, medium or hard")
        }
        val count = (if (arguments.has("questionCount")) arguments.optInt("questionCount", DEFAULT_QUIZ_QUESTIONS)
        else DEFAULT_QUIZ_QUESTIONS).coerceIn(1, MAX_QUIZ_QUESTIONS)

        // Inherit language/topic/difficulty from a base quiz when the student asks to change its level.
        var language = arguments.optTrimmed("language")
        var topic = sanitizeTopic(arguments.optTrimmed("topic"))
        var baseDifficulty: String? = null
        var baseLessonId: Long? = null
        val baseId = arguments.positiveId("basedOnQuizId")
        if (arguments.has("basedOnQuizId") && baseId == null) {
            return@runBlocking toolError("basedOnQuizId must be a positive integer")
        }
        if (baseId != null) {
            val base = quizDao.getQuizById(baseId)
                ?: return@runBlocking toolError("Quiz not found: $baseId. Use getAvailableQuizzes to find valid ids.")
            if (!enrollmentDao.isEnrolled(studentId, base.courseId)) {
                return@runBlocking toolError("The student is not enrolled in that quiz's course.")
            }
            val baseCourse = courseDao.getById(base.courseId)
            val meta = QuizMeta.parse(base.description)
            language = language ?: meta?.language ?: baseCourse?.language
            if (topic.isEmpty()) topic = meta?.topic ?: if (meta == null) sanitizeTopic(base.title) else ""
            baseDifficulty = difficultyOf(base, baseCourse)
            baseLessonId = base.lessonId
        }
        val lang = language
            ?: return@runBlocking toolError("language is required. Ask the student which programming language.")

        val courses = courseDao.getEnrolledByUser(studentId).filter { it.language.equals(lang, ignoreCase = true) }
        if (courses.isEmpty()) {
            return@runBlocking toolError("The student is not enrolled in any $lang course, so no quiz can be created.")
        }

        // Where the quiz will live.
        val explicitLessonId = arguments.positiveId("lessonId") ?: baseLessonId
        val (lesson, course) = findTarget(courses, explicitLessonId, topic)
            ?: return@runBlocking toolError(
                if (explicitLessonId != null) "Lesson $explicitLessonId not found in the student's enrolled $lang courses."
                else "The enrolled $lang courses have no lessons to attach a quiz to."
            )
        val difficulty = difficultyArg ?: baseDifficulty ?: Difficulty.normalize(course.level) ?: Difficulty.BEGINNER
        val topicLabel = topic.ifEmpty { course.title }

        // 1) Reuse existing questions of matching language, level and topic.
        val pool = mutableListOf<QuestionEntity>()
        for (c in courses.filter { Difficulty.normalize(it.level) == difficulty }) {
            for (quiz in quizDao.getQuizzesByCourse(c.courseId)) {
                val quizMatches = topic.isNotEmpty() && quiz.title.contains(topic, ignoreCase = true)
                quizDao.getQuestions(quiz.quizId).forEach { q ->
                    if (topic.isEmpty() || quizMatches || q.mentions(topic)) pool.add(q)
                }
            }
        }
        val reused = pickQuestions(pool, count, random)

        // 2) Top up with validated LLM questions.
        val known = reused.map { normalizedText(it.questionText) }.toMutableSet()
        val generated = mutableListOf<QuestionDraft>()
        var generationNote: String? = null
        val missing = count - reused.size
        if (missing > 0) {
            if (generator == null) {
                generationNote = "AI question generation is not available."
            } else {
                try {
                    // Ask for a few extra: some may be rejected by validation.
                    generator.generate(lang, topicLabel, difficulty, missing + 2)
                        .mapNotNull { it.validated() }
                        .forEach { d ->
                            if (generated.size < missing && known.add(normalizedText(d.questionText))) generated.add(d)
                        }
                } catch (_: Exception) {
                    generationNote = "AI question generation failed."
                }
            }
        }

        val total = reused.size + generated.size
        if (total == 0) {
            return@runBlocking toolError(
                "No questions available for $lang / $topicLabel / $difficulty." +
                    (generationNote?.let { " $it" } ?: "") + " Try another topic or difficulty."
            )
        }

        val questions = reused.map { it.copyInto(0L, 0) } + generated.map { it.toEntity(0L, 0) }
        val quiz = QuizEntity(
            courseId = course.courseId,
            lessonId = lesson,
            title = "AI Quiz: $topicLabel ($difficulty)".take(120),
            description = QuizMeta.encode(lang, topic, difficulty)
        )
        val quizId = saver.save(quiz, questions.mapIndexed { i, q -> q.copy(position = i + 1) })

        val result = JSONObject()
            .put("created", true)
            .put("quizId", quizId)
            .put("title", quiz.title)
            .put("language", lang)
            .put("topic", topicLabel)
            .put("difficulty", difficulty)
            .put("courseId", course.courseId)
            .put("lessonId", lesson)
            .put("questionCount", total)
            .put("fromDatabase", reused.size)
            .put("generatedByAi", generated.size)
        if (total < count) {
            result.put("note", "Only $total of $count requested questions could be prepared." +
                (generationNote?.let { " $it" } ?: ""))
        }
        result
    }

    /** Returns (lessonId, course) for the quiz, preferring an explicit lesson, then a topic match. */
    private suspend fun findTarget(courses: List<CourseEntity>, lessonId: Long?, topic: String): Pair<Long, CourseEntity>? {
        if (lessonId != null) {
            val lesson = lessonDao.getById(lessonId) ?: return null
            val course = courses.firstOrNull { it.courseId == lesson.courseId } ?: return null
            return lesson.lessonId to course
        }
        var fallback: Pair<Long, CourseEntity>? = null
        for (course in courses) {
            val lessons = lessonDao.getLessonsForCourse(course.courseId)
            if (fallback == null) lessons.firstOrNull()?.let { fallback = it.lessonId to course }
            if (topic.isNotEmpty()) {
                lessons.firstOrNull { it.title.contains(topic, ignoreCase = true) }
                    ?.let { return it.lessonId to course }
            }
        }
        return fallback
    }
}
