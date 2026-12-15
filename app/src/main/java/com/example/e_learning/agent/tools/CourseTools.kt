package com.example.e_learning.agent.tools

import com.example.e_learning.agent.AgentTool
import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

class GetAvailableCoursesTool(
    private val courseDao: CourseDao,
    private val enrollmentDao: EnrollmentDao
) : AgentTool {
    override val name = "getAvailableCourses"
    override val description = "List the courses in LearnMate, optionally filtered by programming " +
            "language and/or level. Each course says whether the current student is enrolled."
    override val parameters = toolSchema(
        emptyList(),
        Prop("language", "STRING", "Programming language to filter by, for example Kotlin"),
        Prop("level", "STRING", "BEGINNER, INTERMEDIATE or ADVANCED")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val language = arguments.optString("language").trim()
        val level = arguments.optString("level").trim()
        val matches = courseDao.observeAll().first().filter {
            (language.isEmpty() || it.language.equals(language, ignoreCase = true)) &&
                    (level.isEmpty() || it.level.equals(level, ignoreCase = true))
        }
        courseListJson(matches, studentId, enrollmentDao)
    }
}

class SearchCoursesTool(
    private val courseDao: CourseDao,
    private val enrollmentDao: EnrollmentDao
) : AgentTool {
    override val name = "searchCourses"
    override val description = "Search courses by keywords matched against title, description, " +
            "language and level. Use when the student describes a topic instead of a course name."
    override val parameters = toolSchema(
        listOf("query"),
        Prop("query", "STRING", "Keywords to search for, for example kotlin coroutines")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val terms = arguments.optString("query").lowercase()
            .split(Regex("\\s+")).filter { it.isNotBlank() }
        if (terms.isEmpty()) return@runBlocking toolError("query must not be blank")
        val matches = courseDao.observeAll().first().filter { course ->
            val text = "${course.title} ${course.description} ${course.language} ${course.level}".lowercase()
            terms.all { it in text }
        }
        courseListJson(matches, studentId, enrollmentDao)
    }
}

class GetCourseDetailsTool(
    private val courseDao: CourseDao,
    private val lessonDao: LessonDao,
    private val enrollmentDao: EnrollmentDao
) : AgentTool {
    override val name = "getCourseDetails"
    override val description = "Get the full details of one course: description, language, level, " +
            "number of lessons and whether the student is enrolled. Requires a courseId from another tool."
    override val parameters = toolSchema(
        listOf("courseId"),
        Prop("courseId", "INTEGER", "Id of the course, taken from getAvailableCourses or searchCourses")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val courseId = arguments.positiveId("courseId")
            ?: return@runBlocking toolError("courseId must be a positive integer")
        val course = courseDao.getById(courseId)
            ?: return@runBlocking toolError("Course not found: $courseId")
        JSONObject()
            .put("courseId", course.courseId)
            .put("title", course.title)
            .put("description", course.description.take(1000))
            .put("language", course.language)
            .put("level", course.level)
            .put("lessonCount", lessonDao.getLessonsForCourse(courseId).size)
            .put("enrolled", enrollmentDao.isEnrolled(studentId, courseId))
    }
}