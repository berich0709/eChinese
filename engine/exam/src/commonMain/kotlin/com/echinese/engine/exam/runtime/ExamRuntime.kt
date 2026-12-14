package com.echinese.engine.exam.runtime

import com.echinese.core.data.api.LearningEvents
import com.echinese.core.model.Registry
import com.echinese.core.model.play.Paper
import com.echinese.core.platform.api.PlatformServices
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.exam.navigation.builtInNavigation
import com.echinese.engine.exam.session.DefaultExamSession
import com.echinese.engine.exam.timing.builtInTiming
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepResolver
import kotlinx.coroutines.CoroutineScope

/**
 * 考试引擎的组装入口：模考、分部练、定级测试、班级统一考试都通过它打开一张试卷，
 * 不各自拼 DefaultExamSession。shell 在 AppGraph 里建一个，传给考试板块。
 */
class ExamRuntime(
    val catalog: StepCatalog,
    private val scoring: ScoringEngine,
    /** 学习事件出口（作答、交卷）。 */
    private val events: LearningEvents,
    val platform: PlatformServices,
) {
    private val timing = Registry(builtInTiming())
    private val navigation = Registry(builtInNavigation())

    /**
     * 开考前预检（sop/28 RB-5，评审 P1-15）：按考试模式检查整卷每一题，返回本客户端不支持的题（题型未注册、
     * payload 版本过高、不支持考试模式等）。非空时宿主不要 [open]，显示「这份试卷需要新版 App」。
     */
    fun preflight(paper: Paper): List<Resolution.Unsupported> =
        StepResolver.preflight(paper.sections.flatMap { section -> section.groups.flatMap { it.items } }, catalog)

    /** [practice]：练习模式（分部练）可暂停；考试模式不行。[scope] 用页面的协程作用域，离开页面即取消。 */
    fun open(paper: Paper, practice: Boolean, scope: CoroutineScope): ExamSession =
        DefaultExamSession(paper, practice, catalog, scoring, timing, navigation, events, platform.clock, scope)
}
