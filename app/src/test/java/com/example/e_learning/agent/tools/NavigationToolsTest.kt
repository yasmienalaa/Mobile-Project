package com.example.e_learning.agent.tools

import com.example.e_learning.agent.ToolDispatcher
import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import com.example.e_learning.entities.CourseEntity
import com.example.e_learning.entities.LessonEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class NavigationToolsTest {
    private val courseDao: CourseDao = mock()
    private val lessonDao: LessonDao = mock()
    private val enrollmentDao: EnrollmentDao = mock()
    private val navigator: AgentNavigator = mock()
    private val studentId = 7L

    private val course = CourseEntity(1, "Kotlin Basics", "d", "Kotlin")
    private val lesson = LessonEntity(lessonId = 5, courseId = 1, title = "Variables", position = 1)

    @Before
    fun setUp() {
        runBlocking {
            whenever(courseDao.getById(1L)).thenReturn(course)
            whenever(lessonDao.getById(5L)).thenReturn(lesson)
            whenever(enrollmentDao.isEnrolled(studentId, 1L)).thenReturn(true)
        }
    }

    private fun openLesson() = OpenLessonTool(courseDao, lessonDao, enrollmentDao, navigator)
    private fun openCourse() = OpenCourseTool(courseDao, navigator)

    @Test
    fun openLesson_enrolledStudent_navigatesAndReportsSuccess() {
        val result = openLesson().execute(JSONObject().put("lessonId", 5), studentId)
        assertTrue(result.getBoolean("opened"))
        verify(navigator).navigate(AgentNavAction.OpenLesson(5L))
    }

    @Test
    fun openLesson_unknownLesson_returnsErrorAndDoesNotNavigate() {
        val result = openLesson().execute(JSONObject().put("lessonId", 99), studentId)
        assertTrue(result.has("error"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }

    @Test
    fun openLesson_notEnrolled_isRefusedAndDoesNotNavigate() {
        runBlocking { whenever(enrollmentDao.isEnrolled(studentId, 1L)).thenReturn(false) }
        val result = openLesson().execute(JSONObject().put("lessonId", 5), studentId)
        assertTrue(result.getString("error").contains("not enrolled"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }

    @Test
    fun openLesson_lessonFromAnotherCourse_isRefused() {
        val args = JSONObject().put("lessonId", 5).put("courseId", 2)
        assertTrue(openLesson().execute(args, studentId).has("error"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }

    @Test
    fun openLesson_missingLessonId_isRefused() {
        assertTrue(openLesson().execute(JSONObject(), studentId).has("error"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }

    @Test
    fun openCourse_existingCourse_navigates() {
        val result = openCourse().execute(JSONObject().put("courseId", 1), studentId)
        assertTrue(result.getBoolean("opened"))
        verify(navigator).navigate(AgentNavAction.OpenCourse(1L))
    }

    @Test
    fun openCourse_unknownCourse_returnsErrorAndDoesNotNavigate() {
        assertTrue(openCourse().execute(JSONObject().put("courseId", 99), studentId).has("error"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }

    @Test
    fun dispatcher_exposesAllSevenCourseAndLessonTools() {
        val dispatcher = ToolDispatcher()
        CourseLessonTools.register(dispatcher, courseDao, lessonDao, enrollmentDao, navigator)
        val declarations = dispatcher.declarations()
        val names = (0 until declarations.length()).map { declarations.getJSONObject(it).getString("name") }.toSet()
        assertEquals(
            setOf("getAvailableCourses", "getCourseDetails", "searchCourses",
                "getCourseLessons", "getLessonDetails", "openCourse", "openLesson"),
            names
        )
    }

    @Test
    fun dispatcher_rejectsOpenLessonWithoutRequiredArgument() {
        val dispatcher = ToolDispatcher()
        CourseLessonTools.register(dispatcher, courseDao, lessonDao, enrollmentDao, navigator)
        val result = dispatcher.dispatch("openLesson", JSONObject(), studentId)
        assertTrue(result.getString("error").contains("lessonId"))
        verify(navigator, never()).navigate(any<AgentNavAction>())
    }
}