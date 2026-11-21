package com.echinese.core.data.api

import com.echinese.core.model.learning.TodayPlan
import kotlinx.coroutines.flow.flowOf
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.classroom.Assignment
import com.echinese.core.model.classroom.ClassInfo
import com.echinese.core.model.classroom.Notice
import com.echinese.core.model.classroom.ScheduledExam
import com.echinese.core.model.commerce.Entitlement
import com.echinese.core.model.commerce.Offer
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.learning.ReviewQueue
import com.echinese.core.model.score.ScoreUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/*
 * 仓库接口：页面和引擎只依赖这些接口。每个仓库都有真实实现和 Mock 实现，由 shell 组装时选择。
 * 规则：对外用 Flow / StateFlow / suspend，不依赖 Compose；编排结果（节点状态、复习队列）以服务端为准。
 */

interface CourseRepository {
    fun courses(subjectId: String): Flow<List<Course>>
    /** 课程树 + 服务端算好的节点状态；离线完成课时后会先乐观更新，联网后被服务端覆盖。 */
    fun tree(courseId: String): Flow<NodeTree>
    suspend fun lesson(lessonId: String): Lesson
    /**
     * 乐观进度：课时完成后本地先把节点标为完成（星级取较高值），并按 Node.unlockHints 解锁后续节点，
     * 路径立刻刷新；联网同步后 [tree] 以服务端状态为准覆盖。
     */
    suspend fun completeNode(courseId: String, nodeId: String, stars: Int)
}

interface PaperRepository {
    /** 试卷列表，含最近一次成绩（成绩回写）。 */
    fun papers(subjectId: String, level: String? = null): Flow<List<PaperSummary>>
    suspend fun paper(paperId: String): Paper
    /** 交卷后回写成绩，列表和预估分随之更新。 */
    suspend fun recordResult(paperId: String, score: Int, passed: Boolean)
    /** 预估分（按最近几次模考计算）。 */
    fun predictedScore(level: String): Flow<Int?>
    /** 定级测试卷（服务端按目标与已有记录出卷，不计时、可自由翻页）。 */
    suspend fun placementPaper(): Paper
    /** 交定级卷：[sectionScores] 为各分部得分率 0..1，服务端返回建议等级与起始单元。 */
    suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome
}

interface LearningRepository {
    /** 记一条学习事件：先写本地，再进入同步队列。 */
    suspend fun record(event: LearningEvent)
    fun progress(courseId: String): StateFlow<ProgressSnapshot>
    fun reviewQueue(): Flow<ReviewQueue>
    /**
     * 复习 / 错题 / 生词 / 专项练习的一节课：由服务端按 [source]（due / wrong / words / tone / listening / reading / hanzi …）
     * 挑题编排好下发，客户端用课时播放器以复习模式播放。没有可练的题时返回步骤为空的课时。
     *
     * 学练融合（docs/学练融合方案.md）增加的来源：
     * - `warmup:<lessonId>`：进入新课前的热身，最多 2 题（错题优先，其次快忘的词），步骤 tag = review；
     * - `unit:<unitNodeId>`：单元复习节点，本单元错题 + 本单元快忘的词 + 到期复习；
     * - `weak`：针对薄弱点（掌握度最低的知识点类别）。
     */
    suspend fun practiceLesson(source: String): Lesson

    /** 知识点掌握度：knowledge 标签（word:你好、grammar:…）→ 0..1。没有数据时为空。 */
    fun mastery(): Flow<Map<String, Float>> = flowOf(emptyMap())

    /** 「今天的学习」计划；没有可做的内容时 parts 为空。 */
    suspend fun todayPlan(courseId: String): TodayPlan = TodayPlan(courseId)
    fun wrongBook(): Flow<List<ItemRef>>
    /** 生词本：查词面板「加入生词本」、词卡收藏写入；练习 Tab 显示数量。 */
    fun wordBook(): Flow<List<ItemRef>>
    suspend fun addWord(item: ItemRef)
    fun scoreUpdates(): Flow<ScoreUpdate>
}

interface DictionaryRepository {
    suspend fun lookup(char: String): DictEntry?
}

interface AccountRepository {
    val session: StateFlow<Session?>
    val goal: StateFlow<LearningGoal?>
    suspend fun startGuest(): Session
    suspend fun signIn(session: Session)
    suspend fun signOut()
    suspend fun saveGoal(goal: LearningGoal)
}

interface SettingsRepository {
    val settings: StateFlow<UserSettings>
    suspend fun update(transform: (UserSettings) -> UserSettings)
}

sealed interface RedeemResult {
    data class Success(val entitlement: Entitlement) : RedeemResult
    data class Failed(val messageKey: String) : RedeemResult
}

interface EntitlementRepository {
    val entitlements: StateFlow<List<Entitlement>>
    suspend fun offers(ids: List<String>): List<Offer>
    suspend fun redeem(code: String): RedeemResult
}

sealed interface JoinResult {
    data class Joined(val classInfo: ClassInfo) : JoinResult
    data class Failed(val messageKey: String) : JoinResult
}

interface ClassRepository {
    fun classes(): Flow<List<ClassInfo>>
    fun assignments(classId: String): Flow<List<Assignment>>
    fun scheduledExams(classId: String): Flow<List<ScheduledExam>>
    fun notices(classId: String): Flow<List<Notice>>
    suspend fun join(code: String): JoinResult
}

interface ConfigRepository {
    val config: StateFlow<AppConfig>
}

/** 一个下载任务：以课程包为单位。 */
data class DownloadTask(
    val courseId: String,
    val titleKey: String,
    val totalBytes: Long,
    val doneBytes: Long,
    val state: DownloadState,
    val version: Int = 1,
    val pinned: Boolean = true,
)

enum class DownloadState { Queued, Running, Paused, Done, Failed }

interface DownloadRepository {
    val tasks: StateFlow<List<DownloadTask>>
    val usedBytes: StateFlow<Long>
    val limitBytes: Long
    fun enqueue(courseId: String)
    fun pause(courseId: String)
    fun remove(courseId: String)
}

/** 全部仓库：shell 组装时创建一份，注入到各板块。 */
data class Repositories(
    val courses: CourseRepository,
    val papers: PaperRepository,
    val learning: LearningRepository,
    val dictionary: DictionaryRepository,
    val account: AccountRepository,
    val settings: SettingsRepository,
    val entitlements: EntitlementRepository,
    val classes: ClassRepository,
    val config: ConfigRepository,
    val downloads: DownloadRepository,
)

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

/**
 * 本机学习进度（演示账号 / 游客用；正式账号的进度以服务端为准）。
 * - 退出演示账号时可选「保存进度」或「不保存」；不保存 = [clear]，下次登录从头开始；
 * - 没有保存的进度时，登录后先做 5 道快速测试，按结果 [startFrom] 设定起点（之前的节点标为完成）。
 */
interface LocalProgress {
    /** 本机是否有保存的学习进度（有完成过的节点或学习记录）。 */
    val hasProgress: StateFlow<Boolean>
    /** 清空本机学习数据：节点进度、学习记录、课时断点、生词与错题；界面语言等设置保留。 */
    suspend fun clear()
    /** 从 [nodeId] 开始学：同一课程里排在它之前的节点标为完成，它本身可学，之后的锁定。 */
    suspend fun startFrom(courseId: String, nodeId: String)
}
