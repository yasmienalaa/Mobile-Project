package com.example.e_learning.agent.tools

import com.example.e_learning.agent.AgentTool
import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

class OpenCourseTool(
    private val courseDao: CourseDao,
    private val navigator: AgentNavigator
) : AgentTool {
    override val name = "openCourse"
    override val description = "Open a course's details screen in the app. Use only when the student " +
            "asks to open or view a course, with a courseId returned by another tool. Never guess ids."
    override val parameters = toolSchema(
        listOf("courseId"),
        Prop("courseId", "INTEGER", "Id of the course to open")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val courseId = arguments.positiveId("courseId")
            ?: return@runBlocking toolError("courseId must be a positive integer")
        val course = courseDao.getById(courseId)
            ?: return@runBlocking toolError("Course not found: $courseId. Use searchCourses or getAvailableCourses to find a valid id.")
        navigator.navigate(AgentNavAction.OpenCourse(course.courseId))
        JSONObject().put("opened", true).put("courseId", course.courseId).put("title", course.title)
    }
}

class OpenLessonTool(
    private val courseDao: CourseDao,
    private val lessonDao: LessonDao,
    private val enrollmentDao: EnrollmentDao,
    private val navigator: AgentNavigator
) : AgentTool {
    override val name = "openLesson"
    override val description = "Open a lesson screen in the app. Needs a lessonId returned by " +
            "getCourseLessons; never guess ids. Fails if the lesson does not exist or the student is " +
            "not enrolled in its course."
    override val parameters = toolSchema(
        listOf("lessonId"),
        Prop("lessonId", "INTEGER", "Id of the lesson to open"),
        Prop("courseId", "INTEGER", "Optional: the course the lesson should belong to, used as a safety check")
    )

    override fun execute(arguments: JSONObject, studentId: Long): JSONObject = runBlocking {
        val lessonId = arguments.positiveId("lessonId")
            ?: return@runBlocking toolError("lessonId must be a positive integer")
        val lesson = lessonDao.getById(lessonId)
            ?: return@runBlocking toolError("Lesson not found: $lessonId. Use getCourseLessons to find valid lesson ids.")
        val expectedCourse = arguments.positiveId("courseId")
        if (expectedCourse != null && expectedCourse != lesson.courseId) {
            return@runBlocking toolError("Lesson $lessonId does not belong to course $expectedCourse")
        }
        if (!enrollmentDao.isEnrolled(studentId, lesson.courseId)) {
            val title = courseDao.getById(lesson.courseId)?.title ?: "this course"
            return@runBlocking toolError("The student is not enrolled in \"$title\", so its lessons are locked. Offer to open the course so they can enroll.")
        }
        navigator.navigate(AgentNavAction.OpenLesson(lesson.lessonId))
        JSONObject()
            .put("opened", true)
            .put("lessonId", lesson.lessonId)
            .put("title", lesson.title)
            .put("position", lesson.position)
    }
}