package com.echinese.feature.exam.run

import androidx.compose.runtime.Composable
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.exam.runtime.ExamRuntime
import kotlin.reflect.KClass

/**
 * v2 试卷宿主（[Route.PaperRoute]）：考试作答页的 v2 装配。
 *
 * 作答页、计时、答题卡、判分仍然全部是 [ExamEntry]；这里只多注入 [RepositoriesV2]：
 * 注册在 Plugins.screens 里 ExamEntry 之前先命中本页，v2 卷交卷写 v2 成绩并跳 P23 报告，
 * v1 卷（v2 内容仓库取不到 id）仍是 ExamEntry 原来的行为。Plugins.kt 只允许新增注册行，
 * 所以不改 ExamEntry 已有的注册行，而是加这一行。
 */
class PaperEntryV2(
    private val repos: Repositories,
    private val exams: ExamRuntime,
    private val v2: RepositoriesV2,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.PaperRoute::class
    override val fullScreen = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        ExamEntry(repos, exams, v2).Content(route, nav)
    }
}
