package com.echinese.core.data.api

import com.echinese.core.data.ai.CloudLearningAiApi
import com.echinese.core.data.cms.CmsApi
import com.echinese.core.data.discovery.DiscoveryApi
import com.echinese.core.data.exam.ExamApi
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudReviewSync
import com.echinese.core.data.paths.LearningPathsApi
import com.echinese.core.data.placement.CloudPlacementApi
import com.echinese.core.data.placement.PendingPlacementClaimStore
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.studyroom.StudyRoomConfig
import com.echinese.core.model.explore.ExploreFeed
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig
import kotlinx.coroutines.flow.Flow
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.commerce.Offer
import com.echinese.core.model.play.DictEntry
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.Paper
import com.echinese.core.model.learning.LearningEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf

/*
 * 契约 repos · 仓库：界面（feature:*）只依赖这些接口。
 * 实现是「本地优先」：内容按版本缓存；作答先写本机 attempt 表再批量上传；
 * 离线时掌握度、今日计划、预计分数由本机作答算出（结构与服务端一致），联网后以服务端为准（docs/sop/08-接口设计.md 第三节）。
 */

/** 考纲与考点（知识库、词条、课页「本课考点」）。 */
interface SyllabusRepository {
    suspend fun levels(): List<SyllabusLevel>
    /** 某级的考点；[kind] 为 null 时全部类别。 */
    fun points(level: Int, kind: String? = null): Flow<List<KnowledgePoint>>
    suspend fun point(pointId: String): KnowledgePoint?
    /** 按 id 批量取（找不到的跳过，顺序同 [ids]）。 */
    suspend fun pointsByIds(ids: List<String>): List<KnowledgePoint>
    suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType>
}

/** 课程、课时、题、试卷。 */
interface CourseRepository {
    suspend fun courses(): List<CourseSummary>
    /**
     * 某级的课程：按学习目的（[purpose]，Purpose 之一）选对应路线的课，没有该路线时退回通用课（track 为空），
     * 再退回该级任意一门；都没有时为 null。后端只下发对应路线时，这里的过滤只是兜底。
     */
    suspend fun courseForLevel(level: Int, purpose: String = Purpose.EXAM): CourseSummary? {
        val atLevel = courses().filter { it.level == level }
        val track = Purpose.normalize(purpose)
        // 只认同目的或通用（track 为空）的课；没有就是这一格没课（docs/sop/24：不退回别的目的）。
        return atLevel.firstOrNull { Purpose.normalize(it.track) == track } ?: atLevel.firstOrNull { it.track.isBlank() }
    }
    suspend fun outline(courseId: String): CourseOutline
    suspend fun lesson(lessonId: String): CourseLesson
    suspend fun items(ids: List<String>): List<Item>
    suspend fun papers(level: Int? = null, kind: String? = null): List<PaperSummary>
    suspend fun paper(paperId: String): PaperContent
}

/** 学习者：目标、作答、进度、掌握度、预计分数、计划、记录、收藏。 */
interface StudyRepository {
    /** 当前目标；首次使用未设置时为 null（进入引导）。 */
    fun goal(): StateFlow<Goal?>
    suspend fun setGoal(goal: Goal)
    /** 快速测试交卷：返回预计分数、起点课、本周计划，并写入目标的 startLessonId。 */
    suspend fun submitPlacement(paperId: String, attempts: List<Attempt>): PlacementResult
    /** 最近一次快速测试结果（P04 结果页）；没做过为 null。 */
    suspend fun lastPlacement(): PlacementResult?

    /** 记录作答（先写本机，后台上传）；返回受影响考点的新状态（课完成页「掌握 +x」）。 */
    suspend fun record(attempts: List<Attempt>): List<KnowledgeState>
    /** 环节完成（课页打勾）。[correctRate] 0–1。 */
    suspend fun completeSection(lessonId: String, sectionKind: String, correctRate: Double? = null): LessonProgress
    fun lessonProgress(courseId: String): Flow<List<LessonProgress>>
    suspend fun submitPaper(paperId: String, attempts: List<Attempt>, startedAt: Long, finishedAt: Long): PaperResult

    /** 考点 id → 掌握状态（没学过的考点不在表里）。 */
    fun knowledgeStates(): Flow<Map<String, KnowledgeState>>
    suspend fun setFamiliar(pointId: String, familiar: Boolean)
    /** 当前预计分数；没有目标或没有作答时为 null。 */
    fun scoreEstimate(): Flow<ScoreEstimate?>
    /** 预计分数历史（含两端日期，yyyy-MM-dd）。 */
    suspend fun scoreHistory(from: String, to: String): List<ScoreEstimate>

    /** 今天的提分清单；[date] 为设备时区的 yyyy-MM-dd。 */
    suspend fun today(date: String): TodayPlan
    suspend fun weeklyPlan(): WeeklyPlan
    suspend fun dailySummaries(from: String, to: String): DailySummaries
    suspend fun weeklyReport(week: String): WeeklyReport

    fun favorites(): Flow<Set<String>>
    suspend fun setFavorite(pointId: String, on: Boolean)

    /** 本机是否已有作答（新手引导据此判断老用户；新用户没有作答）。 */
    fun hasAttempts(): Flow<Boolean> = flowOf(false)

    /*
     * 试卷草稿与待提交成绩（sop/28 RB-5，评审 P0-4 / P0-5）。按当前 owner 存本机；内容是考试板块自己定义的 JSON，
     * 仓库不解析。默认实现不存（测试 / 预览），LocalStudyRepository 存进 kv。
     */
    /** 读一份试卷的草稿；没有返回 null。 */
    suspend fun paperDraft(paperId: String): String? = null
    /** 写 / 覆盖草稿；[json] 为 null 时删除（交卷后调用）。 */
    suspend fun putPaperDraft(paperId: String, json: String?) {}
    /** 交卷写成绩失败时先存这里，下次打开备考页补写。返回 paperId → 成绩 JSON。 */
    suspend fun pendingPaperResults(): Map<String, String> = emptyMap()
    /** 写 / 删一条待提交成绩（[json] 为 null 时删除）。 */
    suspend fun putPendingPaperResult(paperId: String, json: String?) {}
}

/** 跟读评测。 */
interface SpeechRepository {
    suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment
    suspend fun appeal(assessmentId: String, charIndexes: List<Int>)
}

/**
 * 演示数据（只在演示包提供）：给投资人 / 合作方演示时一键载入「已学 3 周」的学习记录，或清空后演示新用户流程。
 * 学习记录是整台设备一份（不分账号），所以用显式按钮而不是按登录账号自动切换。
 */
interface DemoDataTools {
    /** 清空本机学习记录后，写入约 3 周的目标、作答、课进度、预计分数快照、收藏、模考成绩。 */
    suspend fun loadDemoHistory()
    /** 清空本机全部 repos 学习记录（目标、作答、课进度、快照、收藏、成绩），回到新用户状态。 */
    suspend fun clearAll()
}

/**
 * 唯一的仓库容器（重构 W-03，docs/sop/13）：页面、引擎、shell 只依赖它或它的单个字段。
 * 账号 / 设置 / 权益 / 配置 / 查词 / 断点与「播放」「学习事件」都在这里；
 * 新字段带安全默认值（内存 / 空实现），单测照旧只传自己关心的仓库。
 */
data class Repositories(
    val syllabus: SyllabusRepository,
    val courses: CourseRepository,
    val study: StudyRepository,
    val speech: SpeechRepository,
    /** 演示数据工具；正式包为 null（界面不显示演示专区）。 */
    val demo: DemoDataTools? = null,
    /** 播放：内容 → 播放协议（课时 / 试卷），课时播放器与考试引擎的唯一取数口。 */
    val play: PlayRepository = NoPlay,
    /** 学习事件出口（课时 / 考试引擎记作答、查词、跳过…）。 */
    val events: LearningEvents = NoEvents,
    /** 点字查词。 */
    val lookup: DictionaryRepository = NoLookup,
    val account: AccountRepository = MemoryAccount(),
    val settings: SettingsRepository = MemorySettings(),
    val entitlements: EntitlementRepository = NoEntitlements,
    /** 服务端配置（Tab、首页模块、语言、皮肤、联系渠道）。 */
    val config: ConfigRepository = DefaultConfig,
    /** 服务端界面文案覆盖。 */
    val strings: UiStringsRepository = NoUiStrings,
    /** 书房的书架配置（产品设计 v1）；后端未就绪前用内置默认。 */
    val studyRoom: StudyRoomRepository = DefaultStudyRoom,
    /** 探索的内容流（产品设计 v1）；后端未就绪前用内置示例。 */
    val explore: ExploreRepository = DefaultExplore,
    /** 课时断点（XLG-FX-8）：课时页保存 / 续播，课时详情页显示「从第 N 题继续」、从头开始时清除。 */
    val resume: LessonResumeStore = NoResume,
    /** 后端正式考试接口（REQ-006）；未配置后端时为 null，界面静默降级只显示本地演示卷。 */
    val examApi: ExamApi? = null,
    /** 后端课程目录动态发现（REQ-007）；未配置后端时为 null。 */
    val catalog: CourseCatalogDiscovery? = null,
    /** 后端公开只读 CMS 接口（REQ-021）；未配置后端时为 null。 */
    val cms: CmsApi? = null,
    /** 后端云端学习总览 / 偏好 / 错题 / FSRS 复习接口（REQ-022）；未配置后端时为 null。 */
    val cloudLearning: CloudLearningApi? = null,
    /** 云端 FSRS 复习离线幂等补发同步器（REQ-022）；未配置后端时为 null。 */
    val cloudReviewSync: CloudReviewSync? = null,
    /** 后端云端定级与 AI 诊断接口（REQ-023）；未配置后端时为 null。 */
    val cloudPlacement: CloudPlacementApi? = null,
    /** 游客云端定级待认领 claimToken 持久存储（REQ-023）；未配置后端时为 null。 */
    val pendingPlacementClaim: PendingPlacementClaimStore? = null,
    /** 后端云端 AI 单题解析 / 模考诊断 / 配额接口（REQ-024）；未配置后端时为 null。 */
    val cloudLearningAi: CloudLearningAiApi? = null,
    /** 后端在线推荐展示面与三合一公开全局搜索接口；未配置后端时为 null。 */
    val discovery: DiscoveryApi? = null,
    /** 后端 2–4 周分阶段微路径目录、激活进度与搜索缺词反哺接口；未配置后端时为 null。 */
    val learningPaths: LearningPathsApi? = null,
    /** 进入复习页 / 错题页前主动冲刷待发学习事件队列（对齐 Web learning-sync 即时上送，保证刚答错的词立即可见）。 */
    val flushLearnEvents: (suspend () -> Unit)? = null,
)

/** 从后端 /v1/catalog/courses 动态发现的一门已发布课程（REQ-007）。 */
data class DiscoveredCourse(
    val courseId: String,
    val packId: String,
    val title: LocalizedText,
    val level: Int,
    val contentVersion: String,
    val version: Int,
)

/** 后端课程目录动态发现入口（不依赖 courseSlots，支持离线缓存兜底）。 */
interface CourseCatalogDiscovery {
    suspend fun catalogCourses(): List<DiscoveredCourse>
    /** 课程已发布版本历史（最新在前，离线 / 失败优雅返回空列表）。 */
    suspend fun courseVersions(
        courseId: String,
        limit: Int = 20,
    ): List<com.echinese.core.model.learn.LearnCourseVersion> = emptyList()
    /** 内容包发布记录摘要（离线 / 失败优雅返回空列表）。 */
    suspend fun packReleases(
        packId: String,
        limit: Int = 20,
    ): List<com.echinese.core.model.learn.LearnPackRelease> = emptyList()
}

/** 探索内容流：先缓存后远端；拿不到时用 [ExploreFeed.DEFAULT]。 */
interface ExploreRepository {
    suspend fun feed(): ExploreFeed
}

object DefaultExplore : ExploreRepository {
    override suspend fun feed(): ExploreFeed = ExploreFeed.DEFAULT
}

/** 书房配置：先缓存后远端；拿不到时用 [StudyRoomConfig.DEFAULT]。 */
interface StudyRoomRepository {
    suspend fun config(): StudyRoomConfig
}

/** 内置默认书架。 */
object DefaultStudyRoom : StudyRoomRepository {
    override suspend fun config(): StudyRoomConfig = StudyRoomConfig.DEFAULT
}

/**
 * 服务端下发的界面文案（需求池 14）：按语言给一张「覆盖表」，App 把它作为 Strings 的 overrides 叠在内置文案上。
 * 先发缓存（本地库），再拉远端；没有缓存也没有网络时发空表（只用内置三语）。新语言（内置没有的）完全靠它。
 */
interface UiStringsRepository {
    fun strings(lang: LangCode): Flow<Map<String, String>>
}

/** 远端配置（需求池 13 / 14 / 18）：先缓存后远端；拿不到时用 AppConfig 默认值。 */
interface AppConfigRepository {
    val config: Flow<AppConfig>
    suspend fun refresh()
}

/** 引擎记学习事件的唯一出口（重构 W-03）：W-05 起由学习记录（AttemptRecorder）直接实现。 */
interface LearningEvents {
    suspend fun record(event: LearningEvent)
}

/**
 * 播放（重构 W-03）：把内容拼成播放协议。课时按播放 id（[com.echinese.core.model.course.PlayIds]：整课、单环节、今日、
 * 题组、复习来源）取；试卷按 id 取。取不到（不存在、离线且无缓存）返回 null，宿主显示错误态。
 */
interface PlayRepository {
    suspend fun lesson(playId: String): Lesson?
    suspend fun paper(paperId: String): Paper?
}

object NoPlay : PlayRepository {
    override suspend fun lesson(playId: String): Lesson? = null
    override suspend fun paper(paperId: String): Paper? = null
}

object NoEvents : LearningEvents {
    override suspend fun record(event: LearningEvent) = Unit
}

object NoLookup : DictionaryRepository {
    override suspend fun lookup(char: String): DictEntry? = null
}

object NoEntitlements : EntitlementRepository {
    override val entitlements: StateFlow<List<Entitlement>> = MutableStateFlow(emptyList())
    override suspend fun offers(ids: List<String>): List<Offer> = emptyList()
    override suspend fun redeem(code: String): RedeemResult = RedeemResult.Failed("commerce.redeem_invalid")
}

object DefaultConfig : ConfigRepository {
    override val config: StateFlow<AppConfig> = MutableStateFlow(AppConfig())
}

object NoUiStrings : UiStringsRepository {
    override fun strings(lang: LangCode): Flow<Map<String, String>> = flowOf(emptyMap())
}

/** 内存账号（单测默认）：游客会话按需创建。 */
class MemoryAccount(initial: Session? = null) : AccountRepository {
    override val session = MutableStateFlow(initial)
    override val goal = MutableStateFlow<LearningGoal?>(null)
    override suspend fun startGuest(): Session = Session("u-guest", guest = true).also { session.value = it }
    override suspend fun signIn(session: Session) { this.session.value = session }
    override suspend fun signOut() { session.value = null }
    override suspend fun saveGoal(goal: LearningGoal) { this.goal.value = goal }
}

/** 内存设置（单测默认）。 */
class MemorySettings(initial: UserSettings = UserSettings()) : SettingsRepository {
    override val settings = MutableStateFlow(initial)
    override suspend fun update(transform: (UserSettings) -> UserSettings) { settings.value = transform(settings.value) }
}

/** 点字查词：一个汉字 → 字义 + 组词。实现见 `syllabus/SyllabusLookup`（重构 W-05 起查考纲考点）。 */
interface DictionaryRepository {
    suspend fun lookup(char: String): DictEntry?
}

/** 登录状态与目标（账号实现由外壳按数据源注入：本机持久化 / Mock）。 */
interface AccountRepository {
    val session: StateFlow<Session?>
    val goal: StateFlow<LearningGoal?>
    suspend fun startGuest(): Session
    suspend fun signIn(session: Session)
    /**
     * 只更新当前账号的会话资料（昵称、续期后的过期时间 / 凭证），不当作登录 / 换账号处理（REQ-002）。
     * 默认实现转给 [signIn]；持久化实现在 userId 相同时只写会话、不触发本机数据归属切换。
     */
    suspend fun updateSession(session: Session) = signIn(session)
    suspend fun signOut()
    suspend fun saveGoal(goal: LearningGoal)
}

/** 界面设置（语言、皮肤、提醒、省流量…）：整份不可变 [UserSettings]，改动走 [update]。 */
interface SettingsRepository {
    val settings: StateFlow<UserSettings>
    suspend fun update(transform: (UserSettings) -> UserSettings)
}

sealed interface RedeemResult {
    data class Success(val entitlement: Entitlement) : RedeemResult
    data class Failed(val messageKey: String) : RedeemResult
}

/** 权益：兑换码、报价与已解锁内容。 */
interface EntitlementRepository {
    val entitlements: StateFlow<List<Entitlement>>
    suspend fun offers(ids: List<String>): List<Offer>
    suspend fun redeem(code: String): RedeemResult
}

/** 服务端配置（Tab、首页模块、语言、皮肤、联系渠道）。 */
interface ConfigRepository {
    val config: StateFlow<AppConfig>
}

/**
 * 课时断点：退出时保存做到第几步，下次进入从那一步继续（E-06）。
 * 只存步骤下标和已完成的统计（JSON），不存插件的临时作答。
 */
interface LessonResumeStore {
    suspend fun save(lessonId: String, stepIndex: Int, statsJson: String)
    suspend fun load(lessonId: String): LessonResume?
    suspend fun clear(lessonId: String)
}

data class LessonResume(val lessonId: String, val stepIndex: Int, val statsJson: String)

/** 没有断点存储（预览 / 单测）：不保存、读不到。 */
object NoResume : LessonResumeStore {
    override suspend fun save(lessonId: String, stepIndex: Int, statsJson: String) = Unit
    override suspend fun load(lessonId: String): LessonResume? = null
    override suspend fun clear(lessonId: String) = Unit
}
