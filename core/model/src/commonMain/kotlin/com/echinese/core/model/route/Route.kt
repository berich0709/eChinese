package com.echinese.core.model.route

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 路由：只描述「去哪」，不含界面。板块之间跳转、深度链接、扫码、推送都用它。
 * 每个板块对外可达的页面在这里各有一个 Route；新增页面只需新增一个数据类。
 */
@Serializable
sealed interface Route {
    // 学习
    @Serializable @SerialName("course") data class CourseRoute(val courseId: String) : Route
    @Serializable @SerialName("lesson") data class LessonRoute(val courseId: String, val nodeId: String, val lessonId: String) : Route
    /** 「今天的学习」：按 TodayPlan 连续播放 复习 → 新课 → 针对练习（docs/学练融合方案.md）。 */
    /** 单元主题页：本单元的各节课、每课学什么、时长、复习与测验（SuperChinese 式）。 */
    @Serializable @SerialName("unit") data class UnitRoute(val courseId: String, val unitId: String) : Route
    /** 单元跳过测试：通过后把本单元标为完成、从下一单元开始。 */
    // ── 契约 repos 页面（docs/sop/05-产品设计.md 页面编号）。CourseRoute = P06 课程目录，UnitRoute = P07 单元指南 ──
    /** P08 课页：场景、本课学什么、5 个环节。 */
    @Serializable @SerialName("course_lesson") data class CourseLessonRoute(val courseId: String, val lessonId: String) : Route
    /** P18 知识库。[kind]：word / char / grammar（PointKind）。 */
    @Serializable @SerialName("points") data class PointsRoute(val level: Int, val kind: String = "word") : Route
    /** P19 词条 / 字 / 语法点详情。 */
    @Serializable @SerialName("point") data class PointRoute(val pointId: String) : Route
    /** P21 预计分数详情。 */
    @Serializable @SerialName("score") data object ScoreRoute : Route
    /** P22 分项练习（按 HSK 题型）。 */
    @Serializable @SerialName("drills") data class DrillsRoute(val level: Int) : Route
    /** P23 模考 / 分项报告（最近一次成绩）。 */
    @Serializable @SerialName("paper_report") data class PaperReportRoute(val paperId: String) : Route
    /** P25 周报。[week] 形如 2026-W47。 */
    @Serializable @SerialName("weekly_report") data class WeeklyReportRoute(val week: String) : Route
    /** P04 快速测试结果与计划（读 StudyRepository 最近一次定级结果）。 */
    @Serializable @SerialName("plan_result") data object PlanResultRoute : Route
    /** 首次使用选了「完全零基础」后的结果页：不显示定级结果，推荐先看拼音表再开始第一课（B-8）。 */
    @Serializable @SerialName("zero_start") data object ZeroStartRoute : Route
    // 练习
    @Serializable @SerialName("review") data class ReviewRoute(val source: String = "due") : Route
    // 考试
    @Serializable @SerialName("paper") data class PaperRoute(val paperId: String, val mode: String = "exam") : Route
    /** 快速水平测试（[count] 道题，默认 5）：没有保存进度的演示账号登录后自动进入，按结果设定学习起点。 */
    @Serializable @SerialName("quick_check") data class QuickCheckRoute(val count: Int = 5) : Route
    // 班级
    // 付费
    @Serializable @SerialName("unlock") data class UnlockRoute(val offerIds: List<String>) : Route
    @Serializable @SerialName("redeem") data class RedeemRoute(val code: String) : Route
    // 我的
    @Serializable @SerialName("scan") data object ScanRoute : Route
    // 账号
    /** 登录页。[reason]：save_progress（游客完成课时后）/ class（加入班级前）/ purchase …，决定标题文案。 */
    @Serializable @SerialName("login") data class LoginRoute(val reason: String = "save_progress") : Route
    /** 目标设置（新用户引导、「我的」页修改目标）。[onboarding] 为 true 时「继续」进入学习 Tab，否则返回上一页。 */
    @Serializable @SerialName("goal") data class GoalRoute(val onboarding: Boolean = false) : Route
    /** 学习目的面板（底部面板，XLG-CS-6）：我的页与学习页共用一个入口，保存写回 Goal.purposes。 */
    @Serializable @SerialName("purpose") data object PurposeRoute : Route
    /** 新手引导第一页（欢迎 → 界面语言 → 学习目的 → 每日目标 → 快速测试 → 第一课）。 */
    @Serializable @SerialName("welcome") data object WelcomeRoute : Route
    // AI 老师
    /**
     * AI 老师对话页。[thread] 见 AiService 的线程约定：free / scenario/<id> / explain/<stepId>；
     * [scenarioId] 不为空时是情景对话（页面顶部显示角色与目标清单）。
     */
    @Serializable @SerialName("ai_chat") data class AiChatRoute(val thread: String = "free", val scenarioId: String? = null) : Route
    /** AI 课文（探索）：每次进入生成一篇；[textId] 不为空时打开已保存的那篇。 */
    @Serializable @SerialName("ai_text") data class AiTextRoute(val textId: String? = null) : Route
    /** 视频 Demo（探索 → Demo）：design/video-demo 原型的 App 版本，视频与内容都在安装包里。 */
    @Serializable @SerialName("video_demo") data object VideoDemoRoute : Route
    /** 探索内容流里的一条（视频 / 阅读 / 文化 / 资讯）。 */
    @Serializable @SerialName("explore_item") data class ExploreItemRoute(val itemId: String) : Route
    // 书房与设置（产品设计 v1，docs/sop/19）
    /** 打开书房里的一本书（[bookId] = BookSpec.id）。 */
    @Serializable @SerialName("book") data class BookRoute(val bookId: String) : Route
    /** 设置页（我的 → 设置）。 */
    @Serializable @SerialName("settings") data object SettingsRoute : Route
    /** 离线与存储（设置 → 离线与存储）。 */
    @Serializable @SerialName("storage") data object StorageRoute : Route
    // Tab
    @Serializable @SerialName("tab") data class TabRoute(val tab: String) : Route
}
