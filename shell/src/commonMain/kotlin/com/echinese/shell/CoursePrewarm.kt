package com.echinese.shell

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/*
 * 首次流程预热（PF-2 ④）：用户在引导里选完 / 改了级别与目的，就在后台把那一格（courseForLevel → outline）
 * 读进内存，等走到学习页时内容已经在内存里。
 *
 * 调用方保证不阻塞导航：collect 里再 launch 一个子协程，网络慢也不会卡住目标保存 / 页面跳转；
 * 失败静默重试（下一次目标变化或进学习页时照常取）。
 */
internal fun CoroutineScope.prewarmCourseOnGoal(
    goal: Flow<Goal?>,
    courses: CourseRepository,
    enabled: () -> Boolean,
): Job = launch {
    goal.map { current -> current?.let { it.level to Purpose.primary(it.purposes) } }
        .distinctUntilChanged()
        .collect { target ->
            if (target == null || !enabled()) return@collect
            launch {
                try {
                    val course = courses.courseForLevel(target.first, target.second) ?: return@launch
                    courses.outline(course.id)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // 预热失败不影响用户：学习页会按正常路径重试。
                }
            }
        }
}
