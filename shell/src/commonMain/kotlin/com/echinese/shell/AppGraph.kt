package com.echinese.shell

import com.echinese.core.data.ai.MockAiService
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.AppConfigRepository
import com.echinese.core.data.api.ConfigApi
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.data.api.UiStringsRepository
import com.echinese.core.data.mock.MockLocalProgress
import com.echinese.core.data.progress.DbLocalProgress
import com.echinese.core.data.progress.OverlayCourseRepository
import com.echinese.core.data.api.LocalProgress
import com.echinese.core.data.account.PersistentAccountRepository
import com.echinese.core.data.mock.MockPaperRepository
import com.echinese.core.data.mock.MockCourseRepository
import com.echinese.core.data.mock.MockContentApi
import com.echinese.core.data.content.CachedPaperRepository
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.config.CachedAppConfig
import com.echinese.core.data.config.CachedUiStrings
import com.echinese.core.data.content.v2.CachedCourseRepositoryV2
import com.echinese.core.data.content.v2.CachedSyllabusRepository
import com.echinese.core.data.content.v2.MockContentApiV2
import com.echinese.core.data.mock.v2.MockConfigApi
import com.echinese.core.data.mock.v2.MockSpeechRepository
import com.echinese.core.data.settings.DbResumeStore
import com.echinese.core.data.mock.MockResumeStore
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.settings.DbSettingsRepository
import com.echinese.core.data.mock.MockSyncApi
import com.echinese.core.data.learning.DbLearningRepository
import com.echinese.core.data.study.AttemptBridge
import com.echinese.core.data.study.DbStudyStore
import com.echinese.core.data.study.DemoSeed
import com.echinese.core.data.study.LocalStudyRepository
import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.data.study.PaperHistory
import com.echinese.core.data.study.PaperResultOverlay
import com.echinese.core.data.study.StudyStore
import com.echinese.core.data.study.V2CourseBridge
import com.echinese.core.data.study.V2PaperBridge
import com.echinese.core.data.db.createDatabase
import com.echinese.core.data.db.EchineseDb
import app.cash.sqldelight.db.SqlDriver
import com.echinese.core.data.mock.demoRepositories
import com.echinese.core.data.mock.demoContentVersion
import com.echinese.core.data.content.resetContentCacheIfChanged
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.model.config.AppConfig
import com.echinese.core.platform.api.PlatformServices
import com.echinese.engine.scoring.api.PendingScoreService
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.pending.MockPendingScoreService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.shell.links.LinkRouter
import com.echinese.shell.links.builtInLinkHandlers
import com.echinese.shell.nav.NavState

/** 数据来源：真实后端、单测用 Mock（协议示例）、真机演示（演示内容 + 启动先登录）。 */
enum class DataSourceMode { Real, Mock, Demo }

/**
 * 手写的依赖图（不引入 KSP / 依赖注入框架：构建快、运行时零开销）。
 * Android 与 iOS 共用；平台服务由各自的壳传进来。
 */
class AppGraph(
    val platform: PlatformServices,
    mode: DataSourceMode = DataSourceMode.Mock,
    /** 本地数据库驱动（Android 壳传 AndroidSqliteDriver）；为 null 时全部用内存 Mock（截图测试、预览）。 */
    driver: SqlDriver? = null,
    /** 配置 / 文案接口（Y-01）：默认演示实现；测试可注入带新语言（th）的配置。 */
    configApi: ConfigApi = MockConfigApi(),
) {
    /** 演示与正式模式启动时必须先登录；单测用的 Mock 模式直接进入（整机截图测试不受影响）。 */
    val requireLogin: Boolean = mode != DataSourceMode.Mock
    /** 应用级协程作用域（后台同步、待出分回填）。 */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    /** 本地数据库（模块设计 6.1）。 */
    val db: EchineseDb? = driver?.let(::createDatabase)

    /**
     * v2 仓库（M10 过渡期与 v1 并存）：内容用演示接口 + 本地缓存，学习记录本机优先。
     * Real 模式暂时与 Mock 共用同一份演示内容，后端联调时只换实现。
     */
    private val v2Content = MockContentApiV2()
    private val v2Syllabus = CachedSyllabusRepository(v2Content, db)
    private val v2Courses = CachedCourseRepositoryV2(v2Content, db)
    /** 学习记录存储：演示数据工具与学习仓库共用同一个实例（DemoSeed 直接写库，仓库通过 observe 刷新）。 */
    private val v2Store: StudyStore = db?.let(::DbStudyStore) ?: MemoryStudyStore()
    /**
     * 服务端配置与界面文案（Y-01）：先读本机缓存（kv 表），再拉远端并写回。
     * ui.strings.<lang> 与 app.config 都不在 StudyStore.clear() 清空的学习记录范围内，清进度不丢语言。
     */
    val uiStrings: UiStringsRepository = CachedUiStrings(configApi, v2Store, appScope)
    val appConfig: AppConfigRepository = CachedAppConfig(configApi, v2Store)
    /** v1 的 ConfigRepository 是 StateFlow：由 appConfig 的冷流转成应用级热流，页面照旧 collect。 */
    private val appConfigState: StateFlow<AppConfig> =
        appConfig.config.stateIn(appScope, SharingStarted.Eagerly, AppConfig())
    private val configRepository: ConfigRepository = object : ConfigRepository {
        override val config: StateFlow<AppConfig> = appConfigState
    }
    /** zone 用 LocalStudyRepository 的默认值（设备时区）：shell 不直接依赖 kotlinx-datetime。 */
    private val v2Study = LocalStudyRepository(v2Store, v2Courses, v2Syllabus, platform.clock)
    val v2: RepositoriesV2 = RepositoriesV2(
        syllabus = v2Syllabus,
        // Q-06 ④：备考页的模考行要看到本机交卷成绩（PaperHistory），不只内容里的 lastResult。
        courses = PaperResultOverlay(v2Courses, v2Study),
        study = v2Study,
        speech = MockSpeechRepository(),
        // Q-02：演示包才提供「载入 3 周 / 清空」工具，Mock / Real 为 null（界面不显示演示专区）。
        demo = if (mode == DataSourceMode.Demo) {
            DemoSeed(v2Store, v2Courses, v2Syllabus, platform.clock)
        } else {
            null
        },
    )
    /** P23 模考报告要「和上次比」：本机学习仓库同时保存最近两次交卷成绩。 */
    val paperHistory: PaperHistory = v2Study

    val repos: Repositories = run {
        // Q-09：本机还没有保存过设置时，界面语言跟随系统语言（不支持的语言回退印尼语）。
        val languageTag = platform.device.languageTag
        val base = when (mode) {
            DataSourceMode.Demo -> demoRepositories(platform.clock, languageTag)
            DataSourceMode.Mock, DataSourceMode.Real -> mockRepositories(platform.clock, languageTag = languageTag) // Real 在后端联调时接入
        }
        // v2 桥接：v1 页面照旧；播放 id 由 V2CourseBridge 展开、作答由 AttemptBridge 双写、
        // v2 试卷由 V2PaperBridge 转成 v1 Paper 交给考试引擎。
        fun withV2(local: Repositories): Repositories = local.copy(
            courses = V2CourseBridge(local.courses, v2, platform.clock),
            learning = AttemptBridge(local.learning, v2.study, platform.clock),
            papers = V2PaperBridge(local.papers, v2),
            // B-02 / Y-01：Tab、语言、皮肤、客服渠道统一由服务端 AppConfig 下发。
            // Mock 仓库保留给单测（MockConfigRepository）；壳里的实例改成 appConfig 的适配。
            config = configRepository,
        )
        val local = db ?: return@run withV2(base)
        // 演示包内容更新后，清掉手机上旧的内容缓存（学习进度不受影响）
        if (mode == DataSourceMode.Demo) resetContentCacheIfChanged(local, demoContentVersion())
        // 已经有本地实现的仓库换成数据库版本：设置持久化、学习事件先落库再同步（上报暂用 Mock 接口）
        // 内容接口暂用 Mock（与 Mock 仓库共用同一份数据，乐观进度与成绩回写保持一致）
        val contentApi = MockContentApi(base.courses as MockCourseRepository, base.papers as MockPaperRepository)
        // 课程树 = 缓存的内容 + 本机进度叠加（完成节点、解锁、设定起点都落库，重启不丢）；
        // 先建变量再传给 learning：两个仓库在同一个 copy 里构造，学习仓库要用同一份课程树做本机编排。
        val courses = OverlayCourseRepository(
            local,
            CachedCourseRepository(local, contentApi, appScope, base.courses, platform.clock),
            platform.clock,
        )
        withV2(
            base.copy(
                courses = courses,
                papers = CachedPaperRepository(local, contentApi, appScope, base.papers, platform.clock),
                // 首次启动（没有保存过设置）用系统语言；保存过设置后以本机值为准。
                settings = DbSettingsRepository(local, languageTag, base.settings.settings.value),
                account = PersistentAccountRepository(local, base.account, appScope),
                learning = DbLearningRepository(
                    local,
                    MockSyncApi(),
                    platform.device.online,
                    appScope,
                    base.learning,
                    platform.clock,
                    courses = courses,
                ),
            ),
        )
    }
    /** 本机学习进度（演示账号退出时保存 / 不保存、没有进度时先做快速测试）：有数据库时持久化，否则内存。 */
    val localProgress: LocalProgress = db?.let { DbLocalProgress(it, repos.courses, platform.clock) }
        ?: MockLocalProgress(((repos.courses as? V2CourseBridge)?.v1 as? MockCourseRepository) ?: MockCourseRepository())
    /** 课时断点（退出后从同一步继续）：有数据库时持久化，否则内存。 */
    val resume: LessonResumeStore = db?.let(::DbResumeStore) ?: MockResumeStore()
    val catalog = StepCatalog(Plugins.steps, Plugins.stems, Plugins.options)
    val scoring = ScoringEngine(builtInRules())
    /** 待出分服务：后端就绪前用 Mock（2 秒后给出 70–95 分与逐字标注；老师批改不回填）。 */
    val pendingScores: PendingScoreService = MockPendingScoreService(appScope)
    /** AI 老师：演示阶段用 Mock（预设回复逐字流出），接入服务端代理后只换实现。 */
    val ai: AiService = MockAiService(platform.device.online, platform.clock)
    /** 课时播放器入口：学习、复习、班级作业共用。 */
    val lessons = LessonRuntime(catalog, scoring, repos, platform, pendingScores, ai, speech = v2.speech)
    /** 考试引擎入口：模考、分部练、定级测试、班级统一考试共用。 */
    val exams = ExamRuntime(catalog, scoring, repos, platform)
    /** 导航状态：App 渲染它，平台壳的系统返回键调 [NavState.backOrExit]。 */
    val nav = NavState()
    val links = LinkRouter(builtInLinkHandlers())
}
