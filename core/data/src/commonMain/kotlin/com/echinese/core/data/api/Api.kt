package com.echinese.core.data.api

import com.echinese.core.model.LangCode
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.StringBundle
import com.echinese.core.model.study.Attempt
import com.echinese.core.model.study.AttemptBatchResult
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.Favorite
import com.echinese.core.model.study.Goal
import com.echinese.core.model.course.Item
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.course.PackageManifest
import com.echinese.core.model.study.Page
import com.echinese.core.model.study.PaperResult
import com.echinese.core.model.course.PaperSummary
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.study.PlacementResult
import com.echinese.core.model.study.ScoreEstimate
import com.echinese.core.model.study.LearnerSettings
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.syllabus.SyllabusLevel
import com.echinese.core.model.study.TodayPlan
import com.echinese.core.model.study.WeeklyPlan
import com.echinese.core.model.study.WeeklyReport

/*
 * 契约 repos · 远端接口：与 docs/api/openapi.yaml 一一对应（方法名后注释是路径）。
 * 只描述客户端要什么，不涉及 HTTP；真实实现在后端联调时用 Ktor 接入，演示阶段由 mock/repos 实现同一套接口。
 * [knownVersion]：客户端已有版本，没有变化时返回 null（对应 304）。网络失败抛异常，由调用方重试。
 */

/** 账号与设备（需求池 15 / 17）。 */
interface AuthApi {
    /** POST /auth/external：第三方 idToken（google / apple / line …）换会话；服务端校验签名、首次自动注册。 */
    suspend fun exchangeExternal(provider: String, idToken: String): Session
    /** PUT /me/push-token：登记本设备推送 token（[platform] = android / ios）；登出或 token 变化时重新登记。 */
    suspend fun registerPushToken(token: String, platform: String)
    /** 同上，带推送通道（sop/23：fcm / jpush）。默认转给旧方法；接后端设备接口时改为 PUT /v1/me/devices。 */
    suspend fun registerPushToken(token: String, platform: String, provider: String) = registerPushToken(token, platform)

    // ---- 邮箱账号（sop/22：后端 better-auth，/v1/auth/*、/v1/me/*）。失败一律抛 [AuthException]。----

    /** POST /v1/auth/sign-in/email。 */
    suspend fun signInEmail(email: String, password: String): Session = throw AuthException(AuthError.Unsupported)
    /** POST /v1/auth/sign-up/email（注册即登录；密码 12–128 位，由后端校验）。 */
    suspend fun signUpEmail(email: String, password: String, name: String): Session = throw AuthException(AuthError.Unsupported)
    /**
     * GET /v1/auth/get-session：用 [session] 的凭证确认会话仍有效并续期（后端只有这里续期，App 每次启动调一次）。
     * 返回最新会话（过期时间已延长）；凭证已失效返回 null。网络错误抛 [AuthException]（调用方保留本地会话）。
     */
    suspend fun currentSession(session: Session): Session? = session
    /** POST /v1/auth/sign-out（失败不阻塞本地登出）。 */
    suspend fun signOut(session: Session) {}
    /** POST /v1/auth/request-password-reset：后端发重置邮件（链接是网页）。 */
    suspend fun requestPasswordReset(email: String): Unit = throw AuthException(AuthError.Unsupported)
    /** POST /v1/me/deletion-request：注销账号（需要当前密码）；成功后会话全部失效，返回计划删除时间（ISO 8601）。 */
    suspend fun deleteAccount(session: Session, currentPassword: String): String = throw AuthException(AuthError.Unsupported)
    /** 释放底层网络客户端（sop/28 RB-1）；默认什么都不做，Http 实现关闭 HttpClient。 */
    fun close() {}
}

/** 账号接口的错误类型；界面只认这里，文案在各模块 Strings。 */
enum class AuthError {
    /** 邮箱或密码错误（账号被禁用时后端也返回这个）。 */
    InvalidCredentials,
    /** 邮箱已注册。 */
    EmailTaken,
    /** 密码不符合要求（太短 / 太长）。 */
    WeakPassword,
    /** 邮箱格式不对。 */
    InvalidEmail,
    /** 当前密码不对（注销、改密）。 */
    WrongCurrentPassword,
    /** 会话失效，需要重新登录。 */
    Unauthenticated,
    /** 太频繁。 */
    TooFrequent,
    /** 网络不通 / 超时。 */
    Network,
    /** 当前实现不支持（Mock 或后端还没有）。 */
    Unsupported,
    /** 其它服务端错误（[AuthException.code] 带后端原始错误码）。 */
    Server,
}

class AuthException(val error: AuthError, val code: String? = null, message: String? = null) : Exception(message ?: error.name)

/** 自有后端的地址（sop/22）。[baseUrl] 为空表示不接后端（Mock）；[origin] 是后端可信来源之一，所有写请求带上。 */
data class ApiConfig(val baseUrl: String = "", val origin: String = "") {
    val enabled: Boolean get() = baseUrl.isNotBlank()
}

/** 配置与文案（需求池 13 / 14）。 */
interface ConfigApi {
    /** GET /config：Tab、首页模块、语言、皮肤定义、联系渠道。按 region / appVersionCode 由服务端裁剪。 */
    suspend fun appConfig(): AppConfig
    /** GET /config/strings/{lang}（knownVersion 未变化返回 null，对应 304）。 */
    suspend fun uiStrings(lang: LangCode, knownVersion: Int? = null): StringBundle?
}

interface ContentApi {
    /** GET /syllabus/levels */
    suspend fun levels(): List<SyllabusLevel>
    /** GET /syllabus/points（增量；[updatedSince] 为 null 时全量） */
    suspend fun points(level: Int? = null, kind: String? = null, updatedSince: Long? = null, cursor: String? = null, limit: Int = 500): Page<KnowledgePoint>
    /** GET /syllabus/points/{pointId} */
    suspend fun point(pointId: String): KnowledgePoint?
    /** GET /courses */
    suspend fun courses(): List<CourseSummary>
    /** GET /courses/{courseId} */
    suspend fun course(courseId: String, knownVersion: Int? = null): CourseOutline?
    /** GET /lessons/{lessonId}；[capabilities] 形如 single_choice@1,match@2 */
    suspend fun lesson(lessonId: String, knownVersion: Int? = null, capabilities: String? = null): CourseLesson?
    /** GET /items?ids=（最多 100 个） */
    suspend fun items(ids: List<String>, capabilities: String? = null): List<Item>
    /** GET /packages/{courseId} */
    suspend fun packageManifest(courseId: String): PackageManifest?
    /** GET /papers；kind：mock / section / placement / unit / quick */
    suspend fun papers(level: Int? = null, kind: String? = null): List<PaperSummary>
    /** GET /papers/{paperId} */
    suspend fun paper(paperId: String, capabilities: String? = null): PaperContent?
    /** GET /question-types?level= */
    suspend fun questionTypes(level: Int): List<KnowledgePoint.QuestionType>
}

/**
 * 后端（~/code/learn）学习端内容接口，与后端一一对应（docs/sop/24 第 2 节）：匿名只读。
 * 课程按「packId + contentVersion」不可变，实现可以永久缓存。
 */
interface LearnContentApi {
    /** GET /v1/catalog/courses?subject=（实现内部翻完所有 cursor 页） */
    suspend fun catalog(subject: String = "zh"): List<com.echinese.core.model.learn.LearnCatalogCourse>
    /** GET /v1/catalog/courses/{courseId}；不存在返回 null。 */
    suspend fun catalogCourse(courseId: String): com.echinese.core.model.learn.LearnCatalogCourse?
    /** GET /v1/delivery/packs/{packId}/versions/{v}：包清单原文。 */
    suspend fun manifest(packId: String, contentVersion: String): kotlinx.serialization.json.JsonObject
    /** GET …/versions/{v}/entry：整门课的课程文档原文（实现需校验 sha256 = manifest.entryHash）。 */
    suspend fun entry(packId: String, contentVersion: String): kotlinx.serialization.json.JsonObject
    /** GET …/versions/{v}/knowledge：字词快照原文；课程没有引用字词时返回 null（404）。 */
    suspend fun knowledge(packId: String, contentVersion: String): kotlinx.serialization.json.JsonObject?
    /** …/versions/{v}/media/{assetId} 的完整地址（图片 / 音频直接用这个 URL 加载）。 */
    fun mediaUrl(packId: String, contentVersion: String, assetId: String): String
    /** 释放底层网络客户端（sop/28 RB-1）；默认什么都不做，Http 实现关闭 HttpClient。 */
    fun close() {}
}

/**
 * 打包进安装包的后端课程（docs/sop/24 第 9 节，tools/content/bundle.py 生成 assets/learn-bundle/）：第一次打开不用先下载。
 * [read] 按相对路径读文件文本（如 "catalog.json"、"pack-x@0.1.0/entry.json"），没有返回 null。Android 读 assets，测试读资源。
 */
fun interface LearnBundle {
    fun read(path: String): String?
}

/** 后端学习记录接口（需要登录：会话 Cookie + Origin，由实现从当前会话取）。 */
interface LearnProgressApi {
    /** POST /v1/learning/events/batch（一批 ≤ 100）。网络错误、未登录等可重试情况抛异常。 */
    suspend fun sendEvents(events: List<com.echinese.core.model.learn.LearnEvent>): com.echinese.core.model.learn.LearnEventResult
    /** GET /v1/learning/progress?courseId=；课程不存在返回 null。 */
    suspend fun progress(courseId: String): List<com.echinese.core.model.learn.LearnLessonProgress>?
    /** 释放底层网络客户端（sop/28 RB-1）；默认什么都不做，Http 实现关闭 HttpClient。 */
    fun close() {}
}

interface LearnerApi {
    /** GET /me/goal（未设置时为 null） */
    suspend fun goal(): Goal?
    /** PUT /me/goal */
    suspend fun putGoal(goal: Goal): Goal
    /** POST /placement/results */
    suspend fun placement(paperId: String, attempts: List<Attempt>): PlacementResult
    /** GET /me/plan */
    suspend fun plan(): WeeklyPlan
    /** GET /me/today?date= */
    suspend fun today(date: String): TodayPlan
    /** POST /me/attempts（批量 ≤ 200，按 id 幂等） */
    suspend fun uploadAttempts(attempts: List<Attempt>): AttemptBatchResult
    /** PUT /me/lessons/{lessonId}/progress */
    suspend fun putLessonProgress(lessonId: String, sectionKind: String, completedAt: Long, correctRate: Double? = null): LessonProgress
    /** POST /me/papers/{paperId}/results */
    suspend fun submitPaper(paperId: String, attempts: List<Attempt>, startedAt: Long, finishedAt: Long): PaperResult
    /** GET /me/knowledge-states（增量） */
    suspend fun knowledgeStates(updatedSince: Long? = null, cursor: String? = null): Page<KnowledgeState>
    /** PUT /me/knowledge-states/{pointId}/familiar */
    suspend fun setFamiliar(pointId: String, familiar: Boolean): KnowledgeState
    /** GET /me/progress?courseId= */
    suspend fun progress(courseId: String): List<LessonProgress>
    /** GET /me/score-estimate */
    suspend fun scoreEstimate(): ScoreEstimate?
    /** GET /me/score-estimates?from=&to= */
    suspend fun scoreEstimates(from: String, to: String): List<ScoreEstimate>
    /** GET /me/daily-summaries?from=&to= */
    suspend fun dailySummaries(from: String, to: String): DailySummaries
    /** GET /me/weekly-reports/{week} */
    suspend fun weeklyReport(week: String): WeeklyReport
    /** GET /me/favorites */
    suspend fun favorites(): List<Favorite>
    /** PUT /me/favorites/{pointId} */
    suspend fun putFavorite(pointId: String)
    /** DELETE /me/favorites/{pointId} */
    suspend fun deleteFavorite(pointId: String)
    /** GET /me/settings */
    suspend fun settings(): LearnerSettings
    /** PUT /me/settings */
    suspend fun putSettings(settings: LearnerSettings): LearnerSettings
}

interface SpeechApi {
    /** POST /speech/assessments；异步受理时返回只有 assessmentId、score = -1 的结果，再用 [result] 取。 */
    suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment
    /** GET /speech/assessments/{assessmentId} */
    suspend fun result(assessmentId: String): SpeechAssessment?
    /** POST /speech/assessments/{assessmentId}/appeals */
    suspend fun appeal(assessmentId: String, charIndexes: List<Int>)
}
