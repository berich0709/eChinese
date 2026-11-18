package com.echinese.feature.learn

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.config.HomeModuleConfig
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.learning.ProgressSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** 学习 Tab 的界面状态（不可变）。[course] 为 null 表示还在加载或没有可用课程。 */
data class LearnUiState(
    val course: Course? = null,
    val courses: List<Course> = emptyList(),
    val tree: NodeTree? = null,
    val progress: ProgressSnapshot? = null,
    val homeModules: List<HomeModuleConfig> = emptyList(),
)

/**
 * 把仓库里的数据拼成 [LearnUiState]：当前课程（设置里的 currentCourseId，没有就取第一门主线课）
 * → 课程树 + 进度；首页模块列表来自 AppConfig。节点状态以服务端（仓库）为准，这里不计算。
 */
class LearnModel(private val repos: Repositories, private val subjectId: String = DEFAULT_SUBJECT) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<LearnUiState> =
        combine(repos.courses.courses(subjectId), repos.settings.settings.map { it.currentCourseId }) { courses, currentId ->
            courses to pickCourse(courses, currentId)
        }.flatMapLatest { (courses, course) ->
            if (course == null) return@flatMapLatest flowOf(LearnUiState(courses = courses))
            combine(repos.courses.tree(course.id), repos.learning.progress(course.id), repos.config.config) { tree, progress, config ->
                LearnUiState(course, courses, tree, progress, config.homeModules)
            }
        }

    /** 切换课程（课程切换面板调用）。 */
    suspend fun selectCourse(courseId: String) {
        repos.settings.update { it.copy(currentCourseId = courseId) }
    }

    companion object {
        const val DEFAULT_SUBJECT = "hsk"

        fun pickCourse(courses: List<Course>, currentId: String?): Course? =
            courses.firstOrNull { it.id == currentId } ?: courses.firstOrNull { it.kind == "main" } ?: courses.firstOrNull()
    }
}
