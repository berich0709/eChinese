package com.echinese.core.model.account

import com.echinese.core.model.LangCode
import kotlinx.serialization.Serializable

/** 登录会话。游客也有会话（[guest] = true），数据先存本地，登录后合并。 */
@Serializable
data class Session(
    val userId: String,
    val guest: Boolean = false,
    val displayName: String? = null,
    /**
     * 访问凭证。接自有后端（sop/22）时是会话 Cookie 的「名=值」（例如 `learn.session_token=xxx.sig`），原样放进 Cookie 头；
     * Mock / 演示时是任意字符串。不要写进日志。
     */
    val accessToken: String? = null,
    val refreshToken: String? = null,
    /** 所属机构与班级（为空表示个人用户）。 */
    val orgIds: List<String> = emptyList(),
    /** 登录邮箱（邮箱登录时有）。 */
    val email: String? = null,
    /** 会话过期时间（毫秒）；null 表示未知。到期前由 AuthApi.currentSession 续期。 */
    val expiresAtMs: Long? = null,
    /** 头像完整可加载地址（REQ-016；为空或加载失败时回退首字母圆标）。 */
    val avatarUrl: String? = null,
    /** 登录邮箱是否已通过验证（GET /v1/me 同步；null 表示尚未拉取）。 */
    val emailVerified: Boolean? = null,
    /** 已验证的绑定手机号（E.164；未绑定或尚未拉取为 null）。 */
    val phoneNumber: String? = null,
    /** 是否设置了登录密码（纯手机号注册账号为 false；null 表示尚未拉取）。 */
    val hasPassword: Boolean? = null,
    /** 已绑定的第三方登录方式（如 google / wechat / apple；GET /v1/me 同步，REQ-025）。 */
    val linkedProviders: List<String> = emptyList(),
)

/** 学习目标（目标设置页）。 */
@Serializable
data class LearningGoal(
    /** exam（备考）/ daily（日常学习） */
    val purpose: String = "exam",
    val targetLevel: String = "HSK 4",
    val examDateMs: Long? = null,
    val dailyMinutes: Int = 10,
)

/** 用户设置：界面语言和讲解语言分开。 */
@Serializable
data class UserSettings(
    val uiLang: LangCode = "id",
    val explainLang: LangCode = "id",
    val skinId: String = "paper",
    /** all / new_words / off */
    val pinyinDisplay: String = "new_words",
    val dataSaver: Boolean = false,
    val wifiOnlyDownload: Boolean = true,
    val reminderMinuteOfDay: Int? = 20 * 60,
    /** 界面音效（答对 / 答错 / 完成……）与震动开关。 */
    val soundOn: Boolean = true,
    val hapticsOn: Boolean = true,
    /** 学习 Tab 当前课程；null 时取当前学科的第一门主线课。 */
    val currentCourseId: String? = null,
    // ---- 产品设计 v1 设置页（docs/sop/19 第 07 节）----
    /** 汉字写法：simplified / traditional。 */
    val script: String = "simplified",
    /** 音频语速：0.75 / 1.0 / 1.25。 */
    val audioRate: Float = 1.0f,
    /** 进入词卡、课文时自动播放发音。 */
    val autoplayAudio: Boolean = true,
    /** AI 总开关：关掉后所有 AI 插槽不显示，标准内容照常。 */
    val aiEnabled: Boolean = true,
    /** AI 卡片默认展开（false = 只显示入口，点了才生成）。 */
    val aiExpanded: Boolean = false,
    /** 复习到期提醒。 */
    val reviewReminder: Boolean = true,
    /** 字号：small / standard / large。 */
    val fontScale: String = "standard",
    /** 深色模式：system / light / dark。 */
    val darkMode: String = "system",
    /** 自动下载下一单元的课包。 */
    val autoDownloadNextUnit: Boolean = true,
    /** 视频清晰度：sd / hd。 */
    val videoQuality: String = "sd",
    // ---- Web Learner & Figma C 端学习档案、双主题与偏好（全带安全默认值）----
    /** 首页优先置顶课本 id（null 表示未置顶）。 */
    val pinnedCourseId: String? = null,
    /** 四大场景重心：textbook / workplace / self / exam。 */
    val primaryGoal: String = "self",
    /** 自评中文基础：zero / beginner / intermediate / unsure。 */
    val selfAssessedLevel: String? = null,
    /** 每日小目标单位：lessons / minutes。 */
    val dailyGoalType: String = "lessons",
    /** 每日小目标数值（1 / 2 课 或 15 / 30 分钟）。 */
    val dailyGoalTarget: Int = 1,
    /** 默认讲解语言是否跟随界面语言（true 时云端同步 explanationLocale = null）。 */
    val explainFollowUi: Boolean = true,
    /** 课内讲解默认展开翻译。 */
    val alwaysShowTranslation: Boolean = false,
    /** 已下载整课离线包的 courseId 集合。 */
    val downloadedCourseIds: Set<String> = emptySet(),
    /** 离线缓存时同时包含课程视频。 */
    val downloadIncludeVideos: Boolean = false,
    /** 考试大厅设定的目标考试日期（YYYY-MM-DD 或备考天数预设，自动与云端 preferences.targetExamDate 同步）。 */
    val targetExamDate: String? = null,
    /** 生词本收藏重点词 entryId/pointId 集合（自动与云端 preferences.starredEntryIds 同步）。 */
    val starredVocabIds: Set<String> = emptySet(),
    /** 通知中心已读消息 id 集合。 */
    val readNotificationIds: Set<String> = emptySet(),
    /** 通知中心全部已读 ISO 时间戳（自动与云端 preferences.notificationsReadAt 同步）。 */
    val notificationsReadAt: String? = null,
    /** 是否已完成学习目标引导（自动与云端 preferences.onboardingCompleted 同步）。 */
    val onboardingCompleted: Boolean = false,
) {
    /** 实际生效的讲解语言：开启「跟随界面语言」时返回 [uiLang]，否则返回单独指定的 [explainLang]。 */
    val effectiveExplainLang: LangCode
        get() = if (explainFollowUi) uiLang else explainLang
    val targetExamDateIso: String? get() = targetExamDate
}

/**
 * 本机学习数据的归属（12-07 产品负责人：退出登录回到欢迎页；游客期间的进度留在本机、归游客）。
 * 游客和每个账号在本机各有一份学习数据（作答、课进度、目标、收藏、错题、成绩、断点），互相看不到；
 * 登录不会把游客进度并入账号，退出也不删账号的数据（下次登录同一账号接着学）。
 */
object LocalOwner {
    const val GUEST = "guest"
    fun of(session: Session?): String = if (session == null || session.guest) GUEST else session.userId
}
