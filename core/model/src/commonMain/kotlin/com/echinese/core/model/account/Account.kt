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
)
