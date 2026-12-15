package com.example.e_learning.agent.tools

import com.example.e_learning.agent.AgentTool
import com.example.e_learning.agent.ToolDispatcher
import com.example.e_learning.dao.CourseDao
import com.example.e_learning.dao.EnrollmentDao
import com.example.e_learning.dao.LessonDao
import com.example.e_learning.database.AppDatabase

object CourseLessonTools {

    fun register(dispatcher: ToolDispatcher, database: AppDatabase, navigator: AgentNavigator) =
        register(dispatcher, database.courseDao(), database.lessonDao(), database.enrollmentDao(), navigator)

    fun register(
        dispatcher: ToolDispatcher,
        courseDao: CourseDao,
        lessonDao: LessonDao,
        enrollmentDao: EnrollmentDao,
        navigator: AgentNavigator
    ) {
        listOf<AgentTool>(
            GetAvailableCoursesTool(courseDao, enrollmentDao),
            GetCourseDetailsTool(courseDao, lessonDao, enrollmentDao),
            SearchCoursesTool(courseDao, enrollmentDao),
            GetCourseLessonsTool(courseDao, lessonDao, enrollmentDao),
            GetLessonDetailsTool(courseDao, lessonDao, enrollmentDao),
            OpenCourseTool(courseDao, navigator),
            OpenLessonTool(courseDao, lessonDao, enrollmentDao, navigator)
        ).forEach { dispatcher.register(it) }
    }
}