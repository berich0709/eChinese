package com.echinese.feature.learn.speak

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.course.SectionKind
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock

/**
 * 口语 Tab（sop/16 §7.3）：顶部 AI 陪练卡（自由对话 / 情景对话）+ 按话题分组的情景对话列表，按级别筛选。
 *
 * 情景对话一期复用课时播放器：点一行进 [Route.LessonRoute]，播放 id 用
 * [PlayIds.lesson] + [SectionKind.DIALOGUE]，只播这一课的对话环节（跟读）。
 * 数据由 [SpeakModel] 汇总，本类只负责订阅、导航与 Tab 图标。
 *
 * [clock] 按任务卡注入；当前页面不依赖时间（级别来自目标与课程），预留给 AI 陪练二期。
 */
class SpeakTab(
    private val repos: Repositories,
    internal val clock: Clock,
) : TabEntry {
    override val type = "speak"
    override val labelKey = "speak.tab"

    @Composable
    override fun Icon(selected: Boolean) {
        val colors = LocalTokens.current.colors
        // 口语用麦克风图标：图标集里没有单独的「对话」图标，Mic 语义最接近。
        EIcon(EIcons.Mic, if (selected) colors.brand else colors.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val model = remember(repos) { SpeakModel(repos) }
        val state by model.state.collectAsState(SpeakUiState())
        SpeakScreen(
            state = state,
            onLevel = model::selectLevel,
            onDialogue = { lessonId ->
                nav.go(
                    Route.LessonRoute(
                        state.courseId,
                        PlayIds.NODE,
                        PlayIds.lesson(lessonId, SectionKind.DIALOGUE),
                    ),
                )
            },
            onGoal = { nav.go(Route.GoalRoute(onboarding = true)) },
        )
    }
}
