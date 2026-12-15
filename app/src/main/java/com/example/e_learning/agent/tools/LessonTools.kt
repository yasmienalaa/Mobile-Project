package com.example.e_learning.agent.tools

import com.example.e_learning.agent.AgentTool
import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

class GetCourseLessonsTool(
    private val courseDao: CourseDao,
    private val lessonDao: LessonDao,
    private val enrollmentDao: EnrollmentDao
) : AgentTool {
    override val name = "getCourseLessons"
    override val description = "List the lessons of a course in order, with lessonId, position and " +
            "title. Use it to find a lessonId before opening a lesson."
    override val parameters = toolSchema(
        listOf("courseId"),
        Prop("courseId", "INTEGER", "Id of the course")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val courseId = arguments.positiveId("courseId")
            ?: return@runBlocking toolError("courseId must be a positive integer")
        val course = courseDao.getById(courseId)
            ?: return@runBlocking toolError("Course not found: $courseId")
        val lessons = lessonDao.getLessonsForCourse(courseId)
        val items = JSONArray()
        lessons.forEach {
            items.put(
                JSONObject()
                    .put("lessonId", it.lessonId)
                    .put("position", it.position)
                    .put("title", it.title)
                    .put("contentType", it.contentType)
            )
        }
        JSONObject()
            .put("courseId", course.courseId)
            .put("courseTitle", course.title)
            .put("enrolled", enrollmentDao.isEnrolled(studentId, courseId))
            .put("lessonCount", lessons.size)
            .put("lessons", items)
    }
}

class GetLessonDetailsTool(
    private val courseDao: CourseDao,
    private val lessonDao: LessonDao,
    private val enrollmentDao: EnrollmentDao
) : AgentTool {
    override val name = "getLessonDetails"
    override val description = "Get one lesson: title, position and, if the student is enrolled, " +
            "its content (text or video link). Locked for students who are not enrolled."
    override val parameters = toolSchema(
        listOf("lessonId"),
        Prop("lessonId", "INTEGER", "Id of the lesson, taken from getCourseLessons")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val lessonId = arguments.positiveId("lessonId")
            ?: return@runBlocking toolError("lessonId must be a positive integer")
        val lesson = lessonDao.getById(lessonId)
            ?: return@runBlocking toolError("Lesson not found: $lessonId")
        val enrolled = enrollmentDao.isEnrolled(studentId, lesson.courseId)
        val result = JSONObject()
            .put("lessonId", lesson.lessonId)
            .put("courseId", lesson.courseId)
            .put("courseTitle", courseDao.getById(lesson.courseId)?.title ?: "")
            .put("position", lesson.position)
            .put("title", lesson.title)
            .put("contentType", lesson.contentType)
            .put("locked", !enrolled)
        if (!enrolled) {
            return@runBlocking result.put("message", "Lesson content is locked. The student must enroll in the course first.")
        }
        if (lesson.contentType.equals("VIDEO", ignoreCase = true)) {
            result.put("videoUrl", lesson.videoUrl.orEmpty())
        } else {
            val text = lesson.textContent.orEmpty()
            result.put("content", text.take(LESSON_CONTENT_LIMIT)).put("truncated", text.length > LESSON_CONTENT_LIMIT)
        }
    }
}