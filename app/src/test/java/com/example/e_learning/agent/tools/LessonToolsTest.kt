package com.example.e_learning.agent.tools

import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import com.example.e_learning.entities.CourseEntity
import com.example.e_learning.entities.LessonEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class LessonToolsTest {
    private val courseDao: CourseDao = mock()
    private val lessonDao: LessonDao = mock()
    private val enrollmentDao: EnrollmentDao = mock()
    private val studentId = 7L

    private val course = CourseEntity(1, "Kotlin Basics", "d", "Kotlin")
    private val textLesson = LessonEntity(lessonId = 10, courseId = 1, title = "Variables",
        textContent = "val is read-only", position = 1)
    private val videoLesson = LessonEntity(lessonId = 11, courseId = 1, title = "Functions",
        contentType = "VIDEO", videoUrl = "https://example.com/v", position = 2)

    @Before
    fun setUp() {
        runBlocking {
            whenever(courseDao.getById(1L)).thenReturn(course)
            whenever(lessonDao.getLessonsForCourse(1L)).thenReturn(listOf(textLesson, videoLesson))
            whenever(lessonDao.getById(10L)).thenReturn(textLesson)
            whenever(lessonDao.getById(11L)).thenReturn(videoLesson)
            whenever(enrollmentDao.isEnrolled(studentId, 1L)).thenReturn(true)
        }
    }

    private fun lessons() = GetCourseLessonsTool(courseDao, lessonDao, enrollmentDao)
    private fun details() = GetLessonDetailsTool(courseDao, lessonDao, enrollmentDao)

    @Test
    fun getCourseLessons_returnsLessonsInOrder() {
        val result = lessons().execute(JSONObject().put("courseId", 1), studentId)
        val items = result.getJSONArray("lessons")
        assertEquals(2, result.getInt("lessonCount"))
        assertEquals("Variables", items.getJSONObject(0).getString("title"))
        assertEquals(11L, items.getJSONObject(1).getLong("lessonId"))
    }

    @Test
    fun getCourseLessons_unknownCourse_returnsError() {
        assertTrue(lessons().execute(JSONObject().put("courseId", 99), studentId).has("error"))
    }

    @Test
    fun getLessonDetails_enrolledStudent_getsTextContent() {
        val result = details().execute(JSONObject().put("lessonId", 10), studentId)
        assertFalse(result.getBoolean("locked"))
        assertEquals("val is read-only", result.getString("content"))
    }

    @Test
    fun getLessonDetails_enrolledStudent_getsVideoLink() {
        val result = details().execute(JSONObject().put("lessonId", 11), studentId)
        assertEquals("https://example.com/v", result.getString("videoUrl"))
    }

    @Test
    fun getLessonDetails_notEnrolled_isLockedAndHidesContent() {
        runBlocking { whenever(enrollmentDao.isEnrolled(studentId, 1L)).thenReturn(false) }
        val result = details().execute(JSONObject().put("lessonId", 10), studentId)
        assertTrue(result.getBoolean("locked"))
        assertFalse(result.has("content"))
        assertFalse(result.has("videoUrl"))
    }

    @Test
    fun getLessonDetails_unknownLesson_returnsError() {
        assertTrue(details().execute(JSONObject().put("lessonId", 99), studentId).has("error"))
    }
}