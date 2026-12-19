package com.echinese.feature.learn.study

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.platform.api.Clock
import com.echinese.feature.learn.LocalPerfLog
import kotlinx.coroutines.launch

/**
 * 学习 Tab 的路线图（XLG-CS-6）：课程名 ▾、连续天数、学习目的标签、该目的下的课程横向路线、
 * 按单元分段的之字形课路线 + 当前课气泡；整门学完时顶部换成总结卡。底部保留 homeModules（问老师）。
 *
 * 只依赖 [Repositories]；数据由 [StudyHomeModel] 汇总，本类只负责订阅和渲染。
 *
 * PF-1 ②：[model] 是 Tab 实例的字段，而 App 里 `Plugins.tabs(graph)` 只创建一次，
 * 所以切走再切回学习 Tab 不会重建模型；[StudyHomeModel.last] + collectAsState 的初始值让上一屏
 * 内容立刻出现，再静默刷新。PF-1 ⑤ 在这里打「出现框架 / 出现内容」的耗时日志。
 */
class StudyTab(
    private val repos: Repositories,
    private val clock: Clock,
    /** 首页底部模块（问老师等）；按 AppConfig.homeModules 的顺序显示。 */
    internal val homeModules: List<HomeModule> = emptyList(),
    internal val config: ConfigRepository? = null,
) : TabEntry {
    override val type = "learn"
    override val labelKey = "learn.tab"

    /** 随 Tab 实例存活；不要放到 [Root] 的 remember 里，否则切回 Tab 会回到初始状态。 */
    private val model = StudyHomeModel(repos, clock)

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        EIcon(EIcons.Learn, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val state by model.state.collectAsState(initial = model.last)
        val perf = LocalPerfLog.current
        val enteredAt = remember { clock.nowMs() }
        // 第一帧组合时框架已经能画出来；内容出现时再算一次，两个数合成一行日志。
        val frameMs = remember { clock.nowMs() - enteredAt }
        val scope = rememberCoroutineScope()
        LaunchedEffect(state.loaded) {
            if (state.loaded) perf.log("learn frame=${frameMs}ms content=${clock.nowMs() - enteredAt}ms")
        }
        StudyHomeScreen(
            state = state,
            nav = nav,
            homeModules = homeModules,
            config = config,
            onRetry = model::retry,
            onSelectCourse = { courseId -> scope.launch { model.selectCourse(courseId) } },
        )
    }
}
