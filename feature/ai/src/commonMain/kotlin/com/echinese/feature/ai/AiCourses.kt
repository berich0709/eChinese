package com.echinese.feature.ai

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.Repositories
import com.echinese.core.model.ai.AiScenario
import com.echinese.core.model.content.Course
import kotlinx.coroutines.CancellationException

/*
 * AI 老师的内容以「当前课程」为准（与学习 / 我的 Tab 同一条规则）：
 * 设置里的 currentCourseId 优先，没有就取第一门主线课。
 */

/** 当前课程 id；没有课程时返回 null（情景对话为空，自由问答照常可用）。 */
@Composable
internal fun rememberCurrentCourseId(repos: Repositories): String? {
    val settings by repos.settings.settings.collectAsState()
    val courses by remember(repos) { repos.courses.courses(SUBJECT) }.collectAsState(emptyList())
    return remember(settings.currentCourseId, courses) { pickCourseId(courses, settings.currentCourseId) }
}

/** 纯函数：便于单测覆盖「设置里的课程 / 第一门主线课 / 第一门课」的优先级。 */
internal fun pickCourseId(courses: List<Course>, currentId: String?): String? =
    courses.firstOrNull { it.id == currentId }?.id
        ?: courses.firstOrNull { it.kind == "main" }?.id
        ?: courses.firstOrNull()?.id

/** 某门课的情景对话。请求失败返回空列表，页面显示空态而不是崩溃。 */
@Composable
internal fun rememberScenarios(ai: AiService, courseId: String?): List<AiScenario> {
    val loaded by produceState(emptyList<AiScenario>(), ai, courseId) {
        if (courseId != null) value = loadScenarios(ai, courseId)
    }
    return loaded
}

internal suspend fun loadScenarios(ai: AiService, courseId: String): List<AiScenario> = try {
    ai.scenarios(courseId)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    emptyList()
}

/** 与学习 / 考试 Tab 一致：HSK 学科。 */
private const val SUBJECT = "hsk"
