package com.example.e_learning.agent.tools

import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import com.example.e_learning.entities.CourseEntity
import com.example.e_learning.entities.LessonEntity
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class CourseToolsTest {
    private val courseDao: CourseDao = mock()
    private val lessonDao: LessonDao = mock()
    private val enrollmentDao: EnrollmentDao = mock()
    private val studentId = 7L

    private val kotlinCourse = CourseEntity(1, "Kotlin Basics", "Learn Kotlin from scratch", "Kotlin", "BEGINNER")
    private val javaCourse = CourseEntity(2, "Java Streams", "Functional Java", "Java", "ADVANCED")

    @Before
    fun setUp() {
        runBlocking {
            whenever(courseDao.observeAll()).thenReturn(flowOf(listOf(kotlinCourse, javaCourse)))
            whenever(courseDao.getById(1L)).thenReturn(kotlinCourse)
            whenever(enrollmentDao.isEnrolled(studentId, 1L)).thenReturn(true)
            whenever(enrollmentDao.isEnrolled(studentId, 2L)).thenReturn(false)
            whenever(lessonDao.getLessonsForCourse(1L)).thenReturn(
                listOf(
                    LessonEntity(lessonId = 10, courseId = 1, title = "Variables", position = 1),
                    LessonEntity(lessonId = 11, courseId = 1, title = "Functions", position = 2)
                )
            )
        }
    }

    private fun available() = GetAvailableCoursesTool(courseDao, enrollmentDao)
    private fun search() = SearchCoursesTool(courseDao, enrollmentDao)
    private fun details() = GetCourseDetailsTool(courseDao, lessonDao, enrollmentDao)

    @Test
    fun getAvailableCourses_returnsEveryCourseWithEnrollmentFlag() {
        val courses = available().execute(JSONObject(), studentId).getJSONArray("courses")
        assertEquals(2, courses.length())
        assertTrue(courses.getJSONObject(0).getBoolean("enrolled"))
        assertFalse(courses.getJSONObject(1).getBoolean("enrolled"))
    }

    @Test
    fun getAvailableCourses_filtersByLanguageIgnoringCase() {
        val courses = available().execute(JSONObject().put("language", "java"), studentId).getJSONArray("courses")
        assertEquals(1, courses.length())
        assertEquals(2L, courses.getJSONObject(0).getLong("courseId"))
    }

    @Test
    fun getAvailableCourses_filtersByLevel() {
        val courses = available().execute(JSONObject().put("level", "beginner"), studentId).getJSONArray("courses")
        assertEquals(1, courses.length())
        assertEquals(1L, courses.getJSONObject(0).getLong("courseId"))
    }

    @Test
    fun getAvailableCourses_reportsEmptyResultClearly() {
        val result = available().execute(JSONObject().put("language", "Python"), studentId)
        assertEquals(0, result.getInt("totalMatches"))
        assertTrue(result.has("message"))
    }

    @Test
    fun searchCourses_matchesAllTermsAcrossTitleAndDescription() {
        val courses = search().execute(JSONObject().put("query", "kotlin scratch"), studentId).getJSONArray("courses")
        assertEquals(1, courses.length())
        assertEquals(1L, courses.getJSONObject(0).getLong("courseId"))
    }

    @Test
    fun searchCourses_returnsNothingWhenNoCourseMatches() {
        val result = search().execute(JSONObject().put("query", "rust"), studentId)
        assertEquals(0, result.getInt("totalMatches"))
    }

    @Test
    fun searchCourses_rejectsBlankQuery() {
        assertTrue(search().execute(JSONObject().put("query", "   "), studentId).has("error"))
    }

    @Test
    fun getCourseDetails_returnsCourseWithLessonCountAndEnrollment() {
        val result = details().execute(JSONObject().put("courseId", 1), studentId)
        assertEquals("Kotlin Basics", result.getString("title"))
        assertEquals(2, result.getInt("lessonCount"))
        assertTrue(result.getBoolean("enrolled"))
    }

    @Test
    fun getCourseDetails_unknownCourse_returnsError() {
        assertTrue(details().execute(JSONObject().put("courseId", 99), studentId).has("error"))
    }

    @Test
    fun getCourseDetails_missingId_returnsError() {
        assertTrue(details().execute(JSONObject(), studentId).has("error"))
    }
}