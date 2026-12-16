package com.example.e_learning.agent.tools

import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.entities.CourseEntity
import org.json.JSONArray
import org.json.JSONObject

internal const val MAX_RESULTS = 25
internal const val DESCRIPTION_PREVIEW = 160
internal const val LESSON_CONTENT_LIMIT = 2000

internal class Prop(val name: String, val type: String, val description: String)

internal fun toolSchema(required: List<String>, vararg props: Prop): JSONObject {
    val properties = JSONObject()
    props.forEach {
        properties.put(it.name, JSONObject().put("type", it.type).put("description", it.description))
    }
    val schema = JSONObject().put("type", "OBJECT").put("properties", properties)
    if (required.isNotEmpty()) schema.put("required", JSONArray(required))
    return schema
}

internal fun toolError(message: String): JSONObject = JSONObject().put("error", message)

/** Returns a positive id argument, or null when it is missing or invalid. */
internal fun JSONObject.positiveId(key: String): Long? = optLong(key, -1L).takeIf { it > 0L }

internal fun CourseEntity.toSummaryJson(enrolled: Boolean): JSONObject = JSONObject()
    .put("courseId", courseId)
    .put("title", title)
    .put("language", language)
    .put("level", level)
    .put("description", description.take(DESCRIPTION_PREVIEW))
    .put("enrolled", enrolled)

internal suspend fun courseListJson(
    courses: List<CourseEntity>,
    studentId: Long,
    enrollmentDao: EnrollmentDao
): JSONObject {
    val items = JSONArray()
    courses.take(MAX_RESULTS).forEach {
        items.put(it.toSummaryJson(enrollmentDao.isEnrolled(studentId, it.courseId)))
    }
    val result = JSONObject()
        .put("totalMatches", courses.size)
        .put("returned", items.length())
        .put("courses", items)
    if (courses.isEmpty()) result.put("message", "No matching courses found.")
    return result
}