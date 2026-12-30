package com.echinese.shell

import com.echinese.core.data.account.PersistentAccountRepository
import com.echinese.core.data.ai.MockAiService
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.AiService
import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.api.AuthApi
import com.echinese.core.data.api.BackendHealthApi
import com.echinese.core.data.api.ConfigApi
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.ContentApi
import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.data.api.LearnBundle
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.RealtimeConnectionState
import com.echinese.core.data.api.RealtimeEvent
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.api.UiStringsRepository
import com.echinese.core.data.config.CachedAppConfig
import com.echinese.core.data.config.CachedUiStrings
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.ContentCacheMaintenance
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.content.NoopPerfLog
import com.echinese.core.data.content.PerfLog
import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.learn.BundledLearnContentApi
import com.echinese.core.data.learn.LearnCourseContent
import com.echinese.core.data.net.ApiAuth
import com.echinese.core.data.net.createLearnContentApi
import com.echinese.core.data.net.createLearnExamApi
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockAuthApi
import com.echinese.core.data.mock.MockEntitlementRepository
import com.echinese.core.data.mock.MockResumeStore
import com.echinese.core.data.mock.MockSettingsRepository
import com.echinese.core.data.mock.MockConfigApi
import com.echinese.core.data.mock.MockSpeechRepository
import com.echinese.core.data.net.createAuthApi
import com.echinese.core.data.settings.DbResumeStore
import com.echinese.core.data.settings.DbSettingsRepository
import com.echinese.core.data.settings.OnboardingStore
import com.echinese.core.data.settings.createOnboardingStore
import com.echinese.core.data.settings.firstRunSettings
import com.echinese.core.data.study.AttemptRecorder
import com.echinese.core.data.study.ContentPlayRepository
import com.echinese.core.data.study.DbStudyStore
import com.echinese.core.data.study.LocalStudyRepository
import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.data.study.PaperHistory
import com.echinese.core.data.study.PaperResultOverlay
import com.echinese.core.data.study.ReviewItemSource
import com.echinese.core.data.study.StudyStore
import com.echinese.core.data.syllabus.SyllabusLookup
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.LocalOwner
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.commerce.ALL_SCOPE
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.CourseSlots
import com.echinese.core.platform.api.PlatformServices
import com.echinese.engine.exam.runtime.ExamRuntime
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.scoring.api.PendingScoreService
import com.echinese.engine.scoring.api.ScoringEngine
import com.echinese.engine.scoring.rules.builtInRules
import com.echinese.engine.scoring.rules.pending.MockPendingScoreService
import com.echinese.engine.step.api.StepCatalog
import com.echinese.shell.ai.AiAvailabilityCache
import com.echinese.shell.links.LinkRouter
import com.echinese.shell.links.builtInLinkHandlers
import com.echinese.shell.nav.NavState
import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 数据来源：真实后端、单测用 Mock（协议示例）、真机演示（演示内容与演示目标）。 */
enum class DataSourceMode { Real, Mock, Demo }

/** 手写的依赖图（不引入 KSP / 依赖注入框架：构建快、运行时零开销）；Android 与 iOS 共用，平台服务由各自的壳传进来。 */
class AppGraph(
    services: PlatformServices,
    mode: DataSourceMode = DataSourceMode.Mock,
    /** 本地数据库驱动（Android 壳传 AndroidSqliteDriver）；为 null 时全部用内存 Mock（截图测试、预览）。 */
    private val driver: SqlDriver? = null,
    /** 配置 / 文案接口（Y-01）：默认演示实现；测试可注入带新语言（th）的配置。 */
    configApi: ConfigApi = MockConfigApi(),
    /** 应用级作用域（后台同步、待出分回填）；单测注入 TestScope 让推送协程可控。 */
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    /** 自有后端地址（sop/22）：baseUrl 为空时整套走 Mock；配了才创建真实 AuthApi 并做启动续期。 */
    apiConfig: ApiConfig = ApiConfig(),
    /** local.properties 的 COURSE_SLOTS（docs/sop/24）：本地选课表，与远端 AppConfig.courseSlots 合并时本地优先。 */
    courseSlots: String = "",
    /** 安装包里的后端课程（PF-2）：Android 壳从 assets 读；null 时只走缓存 / 网络。 */
    bundle: LearnBundle? = null,
    /** 调试包耗时日志（Log 标签 EchinesePerf）：Android 壳只在 DEBUG 传实现，正式包传 [NoopPerfLog]。 */
    val perfLog: PerfLog = NoopPerfLog,
    /** 数据层读写调度器：Android 壳传 Dispatchers.IO；单测 / 预览默认后台线程。 */
    private val ioDispatcher: CoroutineDispatcher = dataIoDispatcher(),
    /** 实时 SSE / AI 可用性 / 健康探针可选覆盖（单测注入替身）。 */
    realtimeDeps: AppGraphRealtimeDeps = AppGraphRealtimeDeps(),
) {
    /** 平台服务；AudioPlayer 的普通播放语速取用户设置（P1-11 ①）。 */
    val platform: PlatformServices = services.copy(audio = RateAudioPlayer(services.audio) { settingsRepository.settings.value.audioRate })
    /** 应用级协程作用域（后台同步、待出分回填）。 */
    val appScope: CoroutineScope = scope
    /** close() 是否已经执行过（重复调用无副作用）。 */
    private var closed = false
    /** P0-1 ②：取消 appScope、关闭 SqlDriver 与全部 HttpClient（auth / learn / progress / exam / realtime）；重复调用无副作用。 */
    fun close() {
        if (closed) return
        closed = true
        appScope.cancel()
        cloud.close(); realtime.close(); learnContent?.close(); examApi?.close(); learnReporting.close(); authApi.close()
        driver?.close()
    }
    /** 本地数据库（模块设计 6.1）。 */
    val db: EchineseDb? = driver?.let(::createDatabase)
    /** 是否启用了自有云端后端（启用后完全走 Web 同款 OnboardingRoute 与云端偏好回填，不再弹旧版 GoalRoute 拦截）。 */
    val cloudModeEnabled: Boolean = apiConfig.enabled
    /** 首次启动是否显示欢迎 / 选语言页；Mock 模式（单测、截图、预览）直接进 Tab。 */
    val welcomeEnabled: Boolean = mode != DataSourceMode.Mock
    // 账号（先于学习记录创建）：会话决定本机学习数据的归属（LocalOwner）；所有模式启动都未登录，
    // 有数据库时会话与目标写 kv 表，目标按 owner 分开。
    private val defaultAccount: MockAccountRepository = MockAccountRepository(platform.clock, null).apply {
        if (mode == DataSourceMode.Demo) {
            goal.value = LearningGoal(purpose = "exam", targetLevel = "HSK 1", examDateMs = DEMO_EXAM_MS)
        }
    }
    /** 首次启动的当前课程：演示包 HSK 1，其余 HSK 2（沿用旧 Mock 默认值）。 */
    private val firstRunCourseId: String = if (mode == DataSourceMode.Demo) "hsk1" else "hsk2"
    private val accountRepository: AccountRepository = db?.let {
        PersistentAccountRepository(it, defaultAccount, appScope, onOwnerChanged = ::onOwnerMayHaveChanged, secureStore = platform.secureStore)
    } ?: defaultAccount
    /** 会话变了就让按 owner 读写的研究仓库立即刷新（不等下一次写入）。 */
    private var ownerWiringReady = false
    /** 上一次的账号归属；变了才算「登录 / 切换账号」（PF-2 ⑦ 的检查时机）。 */
    private var lastSessionOwner: String? = null
    /*
     * 内容与学习记录（唯一实现）：学习记录本机优先。
     * 配了服务器地址时课程内容走后端（docs/sop/24：选课表 + 课程包），考纲 / 试卷仍用本地演示数据；
     * 没配时整套用演示内容。
     */
    /** 本地选课表（local.properties 的 COURSE_SLOTS）；学习页与上报同步共用同一份。 */
    private val localCourseSlots: Map<String, String> = CourseSlots.parse(courseSlots)
    /** 后端课程来源；没配服务器时为 null（整套走演示内容）。媒体预取也需要它的公开类型。 */
    private val learnContent: LearnCourseContent? = if (apiConfig.enabled) {
        LearnCourseContent(
            remote = createLearnContentApi(apiConfig), fallback = MockContentApi(), db = db,
            localSlots = localCourseSlots, remoteSlots = { appConfigState.value.courseSlots },
            uiLang = { settingsRepository.settings.value.uiLang }, scope = appScope,
            perf = perfLog, analytics = platform.analytics,
            bundle = bundle?.let { BundledLearnContentApi(it, apiConfig.baseUrl) }, io = ioDispatcher,
        )
    } else null
    private val content: ContentApi = learnContent ?: MockContentApi()
    private val examApi: ExamApi? = if (apiConfig.enabled) createLearnExamApi(apiConfig) { ApiAuth.bearerToken(accountRepository.session.value) } else null
    private val syllabus = CachedSyllabusRepository(content, db, ioDispatcher) { settingsRepository.settings.value.uiLang }
    private val courses = CachedCourseRepository(content, db, appScope, perfLog, ioDispatcher) { settingsRepository.settings.value.uiLang }
    /** PF-2 ⑦：后台检查课程新版本的时机；下载成功后清掉旧转换缓存，下一次进入页面显示新内容。 */
    private val contentUpdates = ContentUpdateSchedule(
        clock = platform.clock,
        scope = appScope,
        check = { learnContent?.checkForUpdates() ?: false },
        onUpdated = { courses.invalidateCachedContent() },
    )
    /** P1-12：启动后台清理旧课程包版本与超出上限的内容缓存。 */
    private val contentMaintenance = db?.let { ContentCacheMaintenance(it, io = ioDispatcher) }
    /** 学习记录存储：学习仓库本机优先读写（有数据库时持久化）；读写都带当前 owner。 */
    private val store: StudyStore =
        db?.let { DbStudyStore(it, ::localOwner) } ?: MemoryStudyStore(owner = ::localOwner)
    fun videoPositions() = StudyVideoPositions(store, scope = appScope, io = ioDispatcher, owner = ::localOwner)
    /**
     * 服务端配置与界面文案（Y-01）：先读本机缓存（kv 表），再拉远端并写回。
     * ui.strings.<lang> 与 app.config 都不在 StudyStore.clear() 清空的学习记录范围内，清进度不丢语言。
     */
    val uiStrings: UiStringsRepository = CachedUiStrings(configApi, store, appScope)
    /** 具体类型暴露给启动期接线：构造时就能同步读到 kv 缓存（[CachedAppConfig.cached]）。 */
    val appConfig: CachedAppConfig = CachedAppConfig(configApi, store)
    /** 配置仓库是 StateFlow：由 appConfig 的冷流转成应用级热流，页面照旧 collect；初值直接用已读出的缓存。 */
    private val appConfigState: StateFlow<AppConfig> =
        appConfig.config.stateIn(appScope, SharingStarted.Eagerly, appConfig.cached)
    private val configRepository: ConfigRepository = object : ConfigRepository {
        override val config: StateFlow<AppConfig> = appConfigState
    }
    /** zone 用 LocalStudyRepository 的默认值（设备时区）：shell 不直接依赖 kotlinx-datetime。 */
    private val study = LocalStudyRepository(store, courses, syllabus, platform.clock, io = ioDispatcher, scope = appScope)
    /** 启动快照读完之前 App 不判断首次引导，避免把「还没读完」当成没有目标（P1-13）。 */
    val studyReady: StateFlow<Boolean> = study.ready
    /** 后端学习记录（CT-3）：队列 / 上传 / 课级进度同步都在 LearnReporting 里组装。 */
    private val learnReporting = LearnReporting(
        db = db, apiConfig = apiConfig, content = content, localSlots = localCourseSlots,
        remoteSlots = { appConfigState.value.courseSlots }, study = study, owner = ::localOwner,
        session = { accountRepository.session.value }, clock = platform.clock, scope = appScope, perf = perfLog,
    )
    /** Q-06 ④：备考页的模考行要看到本机交卷成绩（PaperHistory），不只内容里的 lastResult。 */
    private val coursesWithResults = PaperResultOverlay(courses, study)
    private val speech = MockSpeechRepository()
    /** 播放：内容模型 → 播放协议。不认识的播放 id 返回 null。 */
    private val contentPlay = ContentPlayRepository(coursesWithResults, syllabus, study, platform.clock)
    /** 学习事件出口：引擎事件直接写成学习记录（add_word → 收藏），后端课程另记学习记录。 */
    private val recorder = AttemptRecorder(study, platform.clock, ::localOwner, learnReporter = learnReporting.reporter)
    private val mediaWiring = wireMediaPrefetch(
        learnContent, courses, platform.media, appScope,
        { settingsRepository.settings.value.autoDownloadNextUnit }, contentPlay, recorder, { settingsRepository.settings.value.wifiOnlyDownload },
    )
    /** 点字查词：查考纲考点。 */
    private val lookup = SyllabusLookup(syllabus)
    /** 复习取题：到期考点 / 最近错题（与播放同源，页面不再算题）。 */
    val reviewItems: ReviewItemSource = contentPlay
    /** P23 模考报告要「和上次比」：本机学习仓库同时保存最近两次交卷成绩。 */
    val paperHistory: PaperHistory = study
    /*
     * 设置 / 权益：整机共用，不分账号（语言、皮肤、提醒等换账号不重置）。
     */
    private val settingsRepository: SettingsRepository = db?.let {
        DbSettingsRepository(it, platform.device.languageTag, UserSettings(currentCourseId = firstRunCourseId), defaultSkin = appConfig.cached.defaultSkin)
    } ?: MockSettingsRepository(firstRunSettings(platform.device.languageTag, UserSettings(currentCourseId = firstRunCourseId), defaultSkin = appConfig.cached.defaultSkin))
    private val entitlementsRepository: EntitlementRepository = if (mode == DataSourceMode.Demo) {
        // 演示阶段全部内容开放：先把内容做全，最后再做权限隔离（讨论记录第 24 轮）
        MockEntitlementRepository(listOf(Entitlement("dev-all", ALL_SCOPE, source = "dev")))
    } else MockEntitlementRepository()
    /** 欢迎页是否已经离开（onboarding/done）：退出登录时清除，App 回到欢迎页。 */
    val onboarding: OnboardingStore = createOnboardingStore(db)
    /** 课时断点（退出后从同一步继续）：有数据库时持久化，否则内存。 */
    val resume: LessonResumeStore = db?.let { DbResumeStore(it, ::localOwner) } ?: MockResumeStore()
    /** REQ-021 ~ REQ-024：CMS、云端学习、云端定级与 AI 诊断/解析协调器（拆在 AppGraphCloud.kt）。 */
    private val cloud = AppGraphCloudBridge(apiConfig, db, accountRepository, ::localOwner, platform.clock, ioDispatcher)
    val cloudNeedsOnboardingUserId: StateFlow<String?> get() = cloud.needsOnboardingUserId
    val cloudReviewDueCount: StateFlow<Int?> get() = cloud.cloudReviewDueCount
    fun consumeCloudOnboardingPrompt(userId: String) = cloud.consumeOnboardingPrompt(userId)
    /** 唯一的仓库容器：页面与引擎只用它。 */
    val repos: Repositories = Repositories(
        syllabus = syllabus,
        courses = coursesWithResults,
        study = study,
        speech = speech,
        play = mediaWiring.play,
        events = mediaWiring.events,
        lookup = lookup,
        account = accountRepository,
        settings = settingsRepository,
        entitlements = entitlementsRepository,
        config = configRepository,
        strings = uiStrings, resume = resume, examApi = examApi, catalog = learnContent,
        cms = cloud.cms, cloudLearning = cloud.cloudLearning, cloudReviewSync = cloud.cloudReviewSync,
        cloudPlacement = cloud.cloudPlacement, pendingPlacementClaim = cloud.pendingPlacementClaim, cloudLearningAi = cloud.cloudLearningAi,
        discovery = cloud.discovery, learningPaths = cloud.learningPaths,
        flushLearnEvents = learnReporting::flushNow,
    )
    /** 登录 / 推送 token 登记的远端接口：配了后端用真实实现（sop/22），否则 Mock；壳只依赖 AuthApi。 */
    val authApi: AuthApi = if (apiConfig.enabled) createAuthApi(apiConfig) else MockAuthApi(platform.clock, db)
    val catalog = StepCatalog(Plugins.steps, Plugins.stems, Plugins.options)
    val scoring = ScoringEngine(builtInRules())
    /** 待出分服务：后端就绪前用 Mock（2 秒后给出 70–95 分与逐字标注；老师批改不回填）。 */
    val pendingScores: PendingScoreService = MockPendingScoreService(appScope)
    /** AI 老师：演示阶段用 Mock（预设回复逐字流出），接入服务端代理后只换实现。 */
    val ai: AiService = MockAiService(platform.device.online, platform.clock)
    /** 课时播放器入口：学习、复习、班级作业共用。 */
    val lessons = LessonRuntime(catalog, scoring, repos.events, repos.lookup, repos.settings, platform, pendingScores, ai, speech = repos.speech)
    /** 考试引擎入口：模考、分部练、定级测试、班级统一考试共用。 */
    val exams = ExamRuntime(catalog, scoring, repos.events, platform)
    /** 导航状态：App 渲染它，平台壳的系统返回键调 [NavState]；调试包用 perfLog 打返回拦截器登记日志（XLG-FX-9）。 */
    val nav = NavState(perf = perfLog)
    val links = LinkRouter(builtInLinkHandlers())
    // 推送（需求池 17 / sop/23）：有会话时登记 token（带 provider），前台数据消息转 Toast；同一 token 只登记一次。
    private val registeredPushTokens = mutableSetOf<String>()
    private var pushToastSeq = 0L
    private val _pushToast = MutableStateFlow<PushToast?>(null)
    /** 前台推送提示；界面显示后调用 [dismissPushToast] 收起。 */
    val pushToast: StateFlow<PushToast?> = _pushToast.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    /** 启动续期或实时踢线发现会话失效时为 true；App 显示「登录已过期」提示后调用 [dismissSessionExpired]。 */
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()
    /** REQ-019 / REQ-020：实时 SSE、AI 可用性缓存与后端健康检查协调器（拆在 AppGraphRealtime.kt）。 */
    private val realtime = AppGraphRealtimeBridge(apiConfig, accountRepository, appScope, platform.clock, { _sessionExpired.value = true }, realtimeDeps)
    val realtimeEvents: SharedFlow<RealtimeEvent> get() = realtime.events
    val realtimeState: StateFlow<RealtimeConnectionState> get() = realtime.connectionState
    val aiAvailabilityCache: AiAvailabilityCache get() = realtime.aiAvailabilityCache
    val backendHealth: BackendHealthApi? get() = realtime.backendHealth

    init {
        ownerWiringReady = true
        contentUpdates.coldStart()
        realtime.start(); cloud.start(appScope, study, settingsRepository)
        appScope.launch { contentMaintenance?.prune() }
        // PF-2 ④：引导里级别 / 目的确定或变化时，后台把那一格课程读进内存，不阻塞导航。
        appScope.prewarmCourseOnGoal(repos.study.goal(), repos.courses) { learnContent != null }
        appScope.launch {
            accountRepository.session.collect { session ->
                val owner = LocalOwner.of(session)
                val ownerChanged = lastSessionOwner != owner
                val switched = lastSessionOwner != null && ownerChanged
                lastSessionOwner = owner
                if (ownerChanged) { onOwnerMayHaveChanged(); learnReporting.onSignedIn() }
                if (switched) contentUpdates.signedIn()
            }
        }
        // 启动续期（REQ-001）：只对已登录且带 Bearer 凭证的真实后端会话发一次请求；
        // 网络失败保留本地会话，后端明确失效才登出并提示（见 SessionRenewal.kt）。
        appScope.launch {
            if (renewSession(accountRepository, authApi, apiConfig) == SessionRenewalResult.Expired) {
                _sessionExpired.value = true
            }
        }
        // 崩溃上报（Z-11）：会话变化时同步用户 id；未登录传 null，平台实现按 guest 处理。
        appScope.launch {
            repos.account.session.collect { session ->
                platform.crash.setUser(session?.userId)
            }
        }
        appScope.launch {
            combine(repos.account.session, platform.push.tokenChanges.onStart { emit("") }) { session, token ->
                session to token
            }.collect { (session, token) ->
                if (session == null) return@collect
                // 刚登录时 FCM 可能还没回调 onNewToken：托底主动取一次当前 token。
                val current = if (token.isBlank()) platform.push.token() else token
                registerPushToken(current)
            }
        }
        appScope.launch {
            platform.push.messages.collect { data ->
                val message = parsePushMessage(data) ?: return@collect
                _pushToast.value = PushToast(++pushToastSeq, message.title, message.route)
            }
        }
    }
    /** 收起当前推送提示（Toast 到时或用户关闭）。 */
    fun dismissPushToast() { _pushToast.value = null }
    /** 收起「登录已过期」提示（Toast 到时或用户关闭）。 */
    fun dismissSessionExpired() { _sessionExpired.value = false }
    /** App 回到前台（窗口重新获得焦点）：补发学习记录、检查新版本并恢复 SSE 连接。 */
    fun onAppForeground() {
        learnReporting.onForeground()
        contentUpdates.foreground()
        realtime.onForeground(); cloud.onForeground(appScope)
    }
    /** App 退到后台：立即断开 SSE 长连接节省电量和服务端连接配额。 */
    fun onAppBackground() {
        realtime.onBackground()
    }
    /** 当前会话对应的本机学习数据归属：游客 / 未登录 = guest，登录账号 = userId。 */
    private fun localOwner(): String = LocalOwner.of(accountRepository.session.value)

    /**
     * 会话可能变了：让按 owner 读写的仓库重新读当前 owner 的目标 / 收藏 / 记录 / 作答派生流。
     * 不做「owner 没变就跳过」的去重（登录时回调与 delegate 会话流会各通知一次，去重可能吃掉刷新，AU-4 曾踩到）。
     */
    private suspend fun onOwnerMayHaveChanged() {
        if (!ownerWiringReady) return
        // P1-13：归属变化后的全量重读放到数据层调度器上，调用方（signIn 等）等它完成再返回。
        withContext(ioDispatcher) { store.notifyChanged() }
    }

    private suspend fun registerPushToken(token: String?) {
        if (token.isNullOrBlank() || !registeredPushTokens.add(token)) return
        try {
            authApi.registerPushToken(token, PUSH_PLATFORM, platform.push.provider)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // 网络失败不回滚会话：下次登录 / token 变化时重新登记。
            registeredPushTokens.remove(token)
        }
    }
}

private const val PUSH_PLATFORM: String = "android"

/** 演示包的备考目标考试日（原型 HSK 1 演示账号）。 */
private const val DEMO_EXAM_MS = 1_804_809_600_000L
