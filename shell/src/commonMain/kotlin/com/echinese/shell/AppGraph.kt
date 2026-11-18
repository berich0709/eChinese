package com.echinese.shell

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.platform.api.PlatformServices
import com.echinese.engine.scoring.api.PendingScoreService
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.pending.MockPendingScoreService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.shell.links.LinkRouter
import com.echinese.shell.links.builtInLinkHandlers
import com.echinese.shell.nav.NavState

/** 数据来源：真实后端或 Mock（后端接口就绪前用 Mock）。 */
enum class DataSourceMode { Real, Mock }

/**
 * 手写的依赖图（不引入 KSP / 依赖注入框架：构建快、运行时零开销）。
 * Android 与 iOS 共用；平台服务由各自的壳传进来。
 */
class AppGraph(
    val platform: PlatformServices,
    mode: DataSourceMode = DataSourceMode.Mock,
) {
    val repos: Repositories = when (mode) {
        DataSourceMode.Mock, DataSourceMode.Real -> mockRepositories(platform.clock) // Real 在后端联调时接入
    }
    /** 应用级协程作用域（后台同步、待出分回填）。 */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val catalog = StepCatalog(Plugins.steps, Plugins.stems, Plugins.options)
    val scoring = ScoringEngine(builtInRules())
    /** 待出分服务：后端就绪前用 Mock（2 秒后给出 70–95 分与逐字标注；老师批改不回填）。 */
    val pendingScores: PendingScoreService = MockPendingScoreService(appScope)
    /** 课时播放器入口：学习、复习、班级作业共用。 */
    val lessons = LessonRuntime(catalog, scoring, repos, platform, pendingScores)
    /** 考试引擎入口：模考、分部练、定级测试、班级统一考试共用。 */
    val exams = ExamRuntime(catalog, scoring, repos, platform)
    /** 导航状态：App 渲染它，平台壳的系统返回键调 [NavState.backOrExit]。 */
    val nav = NavState()
    val links = LinkRouter(builtInLinkHandlers())
}
