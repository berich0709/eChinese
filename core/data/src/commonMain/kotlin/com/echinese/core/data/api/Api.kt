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
