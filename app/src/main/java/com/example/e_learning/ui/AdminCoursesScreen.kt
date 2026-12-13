package com.example.e_learning.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.example.e_learning.R
import com.example.e_learning.data.AdminStats
import com.example.e_learning.data.CourseWithLessonCount
import com.example.e_learning.entities.CourseEntity

class AdminCoursesScreen(
    private val context: Context,
    private val onAddCourse: () -> Unit,
    private val onEditCourse: (CourseEntity) -> Unit,
    private val onDeleteCourse: (CourseEntity) -> Unit,
    private val onViewStudents: (() -> Unit)? = null,
    private val onManageLessons: ((CourseEntity) -> Unit)? = null,
    private val onManageQuizzes: ((CourseEntity) -> Unit)? = null
) {
    private val root = LayoutInflater.from(context).inflate(R.layout.screen_admin_courses, null, false)
    private val courseList = root.findViewById<LinearLayout>(R.id.courseList)
    private var shownCourses: List<CourseEntity> = emptyList()
    private val statCoursesCount = root.findViewById<TextView>(R.id.statCoursesCount)
    private val statLessonsCount = root.findViewById<TextView>(R.id.statLessonsCount)
    private val statStudentsCount = root.findViewById<TextView>(R.id.statStudentsCount)

    fun createView(): View {
        root.findViewById<TextView>(R.id.addCourseButton).setOnClickListener { onAddCourse() }
        root.findViewById<TextView>(R.id.viewStudentsShortcut)?.setOnClickListener { onViewStudents?.invoke() }
        root.findViewById<TextView>(R.id.manageLessonsShortcut)?.setOnClickListener {
            chooseCourse("Manage lessons") { course -> onManageLessons?.invoke(course) }
        }
        root.findViewById<TextView>(R.id.manageQuizzesShortcut)?.setOnClickListener {
            chooseCourse("Manage quizzes") { course -> onManageQuizzes?.invoke(course) }
        }
        return root
    }

    fun renderStats(stats: AdminStats) {
        statCoursesCount?.text = stats.totalCourses.toString()
        statLessonsCount?.text = stats.totalLessons.toString()
        statStudentsCount?.text = stats.totalStudents.toString()
    }

    private fun chooseCourse(title: String, selected: (CourseEntity) -> Unit) {
        if (shownCourses.isEmpty()) {
            android.widget.Toast.makeText(context, "No courses available", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        androidx.appcompat.app.AlertDialog.Builder(context)
            .setTitle(title)
            .setItems(shownCourses.map { it.title }.toTypedArray()) { _, which ->
                selected(shownCourses[which])
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    fun render(coursesWithCount: List<CourseWithLessonCount>) {
        shownCourses = coursesWithCount.map { it.course }
        courseList.removeAllViews()
        if (coursesWithCount.isEmpty()) {
            val empty = LayoutInflater.from(context)
                .inflate(R.layout.view_course_empty, courseList, false)
            empty.findViewById<TextView>(R.id.emptyTitle).text = "A little room for new ideas"
            empty.findViewById<TextView>(R.id.emptyDescription).text = "Add your first course to start the library."
            courseList.addView(empty)
            return
        }
        coursesWithCount.forEach { item ->
            courseList.addView(CourseCards.admin(context, courseList, item.course, lessonCount = item.lessonCount,
                onEdit = { onEditCourse(item.course) },
                onDelete = { onDeleteCourse(item.course) },
                onQuizzes = { onManageQuizzes?.invoke(item.course) }
            ))
        }
    }
}
