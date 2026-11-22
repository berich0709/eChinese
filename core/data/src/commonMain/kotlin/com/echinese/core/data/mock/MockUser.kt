package com.echinese.core.data.mock

import com.echinese.core.model.commerce.ALL_SCOPE
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ClassRepository
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.DownloadRepository
import com.echinese.core.data.api.DownloadState
import com.echinese.core.data.api.DownloadTask
import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.data.api.JoinResult
import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.LearningRepository
import com.echinese.core.data.api.RedeemResult
import com.echinese.core.data.api.Repositories
import com.echinese.core.model.score.ScoreUpdate
import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.settings.firstRunSettings
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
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
import com.echinese.core.model.learning.ItemRef
import com.echinese.core.model.learning.LearningEvent
import com.echinese.core.model.learning.ProgressSnapshot
import com.echinese.core.model.learning.ReviewQueue
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import com.echinese.core.model.content.Lesson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** 原型快照：普通 Mock（单测 / 截图）直接用；演示账号只保留每日目标、待复习与完成度。 */
private val mockLearningSnapshot = ProgressSnapshot(
    courseId = "hsk2",
    xpTotal = 2340,
    xpToday = 30,
    streakDays = 12,
    dailyGoalMinutes = 10,
    minutesToday = 6,
    reviewDue = 14,
    completion = 0.45f,
    wordsMastered = 412,
    studyMinutesTotal = 18 * 60,
    mastery = mapOf("vocab" to 0.68f, "grammar" to 0.54f, "listening" to 0.72f, "reading" to 0.61f),
)

class MockLearningRepository(
    private val courses: CourseRepository? = null,
    /** 练习课时从哪节课里挑题（演示内容用 ls-u1l5）。 */
    private val practiceSource: String = "ls-u3l3",
    /** 演示账号从零开始：学习统计全部清零。 */
    freshStats: Boolean = false,
) : LearningRepository {
    val events = mutableListOf<LearningEvent>()
    private val snapshot = MutableStateFlow(
        if (!freshStats) mockLearningSnapshot else mockLearningSnapshot.copy(
            xpTotal = 0,
            xpToday = 0,
            streakDays = 0,
            minutesToday = 0,
            wordsMastered = 0,
            studyMinutesTotal = 0,
            reviewDue = 0,
        ),
    )
    /** 演示账号从零开始：错题、生词、复习队列都是空的，随学习增长（本机版见 DbLearningRepository）。 */
    private val fresh = freshStats
    private val wrong = MutableStateFlow(if (fresh) emptyList() else List(9) { ItemRef("it-w$it") })
    private val words = MutableStateFlow(if (fresh) emptyList() else List(126) { ItemRef("w-$it") })
    private val updates = MutableSharedFlow<ScoreUpdate>(extraBufferCapacity = 8)

    override suspend fun record(event: LearningEvent) {
        events += event
        val graded = event.result as? ScoreResult.Graded
        if (event.kind == "answer" && graded != null) {
            if (graded.correct) snapshot.value = snapshot.value.let { it.copy(xpTotal = it.xpTotal + 10, xpToday = it.xpToday + 10) }
            else event.itemId?.let { id -> wrong.value = (wrong.value + ItemRef(id, event.itemVersion, event.knowledge)).distinctBy { it.itemId } }
        }
        // 待出分的回填由判分引擎的 PendingScoreService 负责（Mock 见 engine:scoring）；这里只记录事件
    }

    /** 其他课程的完成度（课程切换面板用）；hsk2 是当前在学的课，用完整快照。 */
    private val otherCompletion = mapOf("hsk1" to 1f)

    override fun progress(courseId: String): StateFlow<ProgressSnapshot> =
        if (courseId == snapshot.value.courseId) snapshot
        else MutableStateFlow(snapshot.value.copy(courseId = courseId, completion = otherCompletion[courseId] ?: 0f))
    override fun reviewQueue(): Flow<ReviewQueue> =
        if (fresh) wrong.map { ReviewQueue(dueToday = it) } else MutableStateFlow(ReviewQueue(dueToday = List(14) { ItemRef("it-r$it") }))
    override fun wrongBook(): Flow<List<ItemRef>> = wrong
    override fun wordBook(): Flow<List<ItemRef>> = words
    override suspend fun addWord(item: ItemRef) { words.value = (words.value + item).distinctBy { it.itemId } }
    override fun scoreUpdates(): Flow<ScoreUpdate> = updates

    /** Mock：从演示课时里按来源挑几步（真实实现由服务端编排）。 */
    override suspend fun practiceLesson(source: String): Lesson {
        val full = courses?.lesson(practiceSource) ?: return Lesson("practice-$source", steps = emptyList())
        val steps = when (source) {
            "tone" -> full.steps.filter { it.type.contains("tone") || it.stem.any { b -> b.type.contains("tone") } }
            "listening" -> full.steps.filter { it.skippable == "listening" }
            "hanzi" -> full.steps.filter { it.type in setOf("stroke_trace", "char_compose") }
            else -> full.steps.filter { it.scoring != null }.take(6)
        }.ifEmpty { full.steps.filter { it.scoring != null }.take(4) }
        return full.copy(id = "practice-$source", steps = steps)
    }
}

class MockAccountRepository(private val clock: Clock, initial: Session? = null) : AccountRepository {
    override val session = MutableStateFlow(initial)
    /** 原型里的备考目标：HSK 4，考试日 2027-03-12。 */
    override val goal = MutableStateFlow<LearningGoal?>(LearningGoal(purpose = "exam", targetLevel = "HSK 4", examDateMs = 1_804_809_600_000))
    override suspend fun startGuest(): Session = Session("guest-${clock.nowMs()}", guest = true).also { session.value = it }
    override suspend fun signIn(session: Session) { this.session.value = session }
    override suspend fun signOut() { session.value = null }
    override suspend fun saveGoal(goal: LearningGoal) { this.goal.value = goal }
}

class MockSettingsRepository(initial: UserSettings = UserSettings(currentCourseId = "hsk2")) : SettingsRepository {
    override val settings = MutableStateFlow(initial)
    override suspend fun update(transform: (UserSettings) -> UserSettings) { settings.value = transform(settings.value) }
}

@Serializable
private data class ClassroomData(
    val classes: List<ClassInfo>,
    val assignments: List<Assignment>,
    val exams: List<ScheduledExam>,
    val notices: List<Notice>,
    val joinCodes: Map<String, String>,
    val redeemCodes: Map<String, Entitlement>,
    val offers: List<Offer>,
)

private val classroom by lazy { EJson.decodeFromString(ClassroomData.serializer(), MockJson["classroom.json"]) }

class MockEntitlementRepository(initial: List<Entitlement> = emptyList()) : EntitlementRepository {
    override val entitlements = MutableStateFlow(initial)
    override suspend fun offers(ids: List<String>): List<Offer> = classroom.offers.filter { it.id in ids }
    override suspend fun redeem(code: String): RedeemResult {
        val e = classroom.redeemCodes[code.trim().uppercase()] ?: return RedeemResult.Failed("commerce.redeem_invalid")
        entitlements.value = entitlements.value + e
        return RedeemResult.Success(e)
    }
}

/** [account]：加入班级成功后把机构写进会话（真实后端会返回更新后的会话），班级 Tab 随之出现。 */
class MockClassRepository(joined: Boolean = true, private val account: MockAccountRepository? = null) : ClassRepository {
    private val mine = MutableStateFlow(if (joined) classroom.classes else emptyList())
    override fun classes(): Flow<List<ClassInfo>> = mine
    override fun assignments(classId: String): Flow<List<Assignment>> = MutableStateFlow(classroom.assignments.filter { it.classId == classId })
    override fun scheduledExams(classId: String): Flow<List<ScheduledExam>> = MutableStateFlow(classroom.exams.filter { it.classId == classId })
    override fun notices(classId: String): Flow<List<Notice>> = MutableStateFlow(classroom.notices.filter { it.classId == classId })
    override suspend fun join(code: String): JoinResult {
        val id = classroom.joinCodes[code.trim().uppercase()] ?: return JoinResult.Failed("class.join_invalid")
        val c = classroom.classes.first { it.id == id }
        mine.value = (mine.value + c).distinctBy { it.id }
        account?.let { acc ->
            val s = acc.session.value ?: Session("u-guest", guest = true)
            acc.session.value = s.copy(orgIds = (s.orgIds + c.orgId).distinct())
        }
        return JoinResult.Joined(c)
    }
}

/**
 * Mock 配置：与 [AppConfig] 默认值一致 —— Tab 顺序是「学习 / AI 老师 / 考试 / 班级 / 我的」，
 * 练习不再作为 Tab（内容归位到学习、考试、我的）。测试可以传入自己的 AppConfig 覆盖。
 */
class MockConfigRepository(initial: AppConfig = AppConfig()) : ConfigRepository {
    override val config = MutableStateFlow(initial)
}

class MockDownloadRepository : DownloadRepository {
    override val tasks = MutableStateFlow(
        listOf(
            DownloadTask("hsk2", "profile.dl_c1", 124_000_000, 124_000_000, DownloadState.Done, version = 3),
            DownloadTask("hsk4-mock", "profile.dl_c2", 62_000_000, 62_000_000, DownloadState.Done),
            DownloadTask("hsk3", "profile.dl_c3", 126_000_000, 58_000_000, DownloadState.Running),
        ),
    )
    override val usedBytes: StateFlow<Long> = MutableStateFlow(186_000_000)
    override val limitBytes: Long = 2_000_000_000
    override fun enqueue(courseId: String) {
        tasks.value = tasks.value + DownloadTask(courseId, "profile.dl_course", 38_000_000, 0, DownloadState.Queued)
    }
    override fun pause(courseId: String) {
        tasks.value = tasks.value.map { if (it.courseId == courseId) it.copy(state = DownloadState.Paused) else it }
    }
    override fun remove(courseId: String) { tasks.value = tasks.value.filterNot { it.courseId == courseId } }
}

/** 一整套 Mock 仓库（shell 在 DataSourceMode.Mock 下使用）。 */
fun mockRepositories(clock: Clock, joinedClass: Boolean = true, languageTag: String = Langs.ID): Repositories {
    val courses = MockCourseRepository()
    return mockRepositoriesWith(clock, joinedClass, courses, languageTag)
}

/**
 * 真机演示用的 Mock：演示内容（HSK 1 两个单元、20 题试卷）、启动时未登录（先看到登录页，可用演示账号一键登录）、
 * 当前课程 HSK 1、备考目标 HSK 1。
 *
 * [languageTag] 是系统语言：本机还没有保存过设置时，界面语言跟随它（Q-09）。
 */
fun demoRepositories(clock: Clock, languageTag: String = Langs.ID): Repositories {
    val courses = MockCourseRepository(demo = true)
    val account = MockAccountRepository(clock, null).apply {
        goal.value = LearningGoal(purpose = "exam", targetLevel = "HSK 1", examDateMs = 1_804_809_600_000)
    }
    return mockRepositoriesWith(clock, true, courses, account, languageTag).copy(
        papers = MockPaperRepository(demo = true),
        learning = MockLearningRepository(courses, practiceSource = "ls-u1l5", freshStats = true),
        settings = MockSettingsRepository(
            firstRunSettings(languageTag, UserSettings(currentCourseId = "hsk1")),
        ),
        // 演示阶段全部内容开放：先把内容做全，最后再做权限隔离（讨论记录第 24 轮）
        entitlements = MockEntitlementRepository(listOf(Entitlement("dev-all", ALL_SCOPE, source = "dev"))),
    )
}

private fun mockRepositoriesWith(
    clock: Clock,
    joinedClass: Boolean,
    courses: MockCourseRepository,
    languageTag: String = Langs.ID,
): Repositories {
    // 原型里的演示用户：机构学员（班级 Tab 可见）；joinedClass = false 时是没登录的新用户
    val account = MockAccountRepository(clock, if (joinedClass) Session("u-demo", displayName = "Rina", orgIds = listOf("org-jaya")) else null)
    return mockRepositoriesWith(clock, joinedClass, courses, account, languageTag)
}

private fun mockRepositoriesWith(
    clock: Clock,
    joinedClass: Boolean,
    courses: MockCourseRepository,
    account: MockAccountRepository,
    languageTag: String = Langs.ID,
): Repositories = Repositories(
    courses = courses,
    papers = MockPaperRepository(),
    learning = MockLearningRepository(courses),
    dictionary = MockDictionaryRepository(),
    account = account,
    // 首次启动（本机还没有保存过设置）默认界面语言跟随系统语言，当前课程仍是演示默认的 HSK 2
    settings = MockSettingsRepository(
        firstRunSettings(languageTag, UserSettings(currentCourseId = "hsk2")),
    ),
    entitlements = MockEntitlementRepository(),
    classes = MockClassRepository(joinedClass, account),
    config = MockConfigRepository(),
    downloads = MockDownloadRepository(),
)

