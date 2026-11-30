package com.echinese.core.model.account

import com.echinese.core.model.LangCode
import kotlinx.serialization.Serializable

/** 登录会话。游客也有会话（[guest] = true），数据先存本地，登录后合并。 */
@Serializable
data class Session(
    val userId: String,
    val guest: Boolean = false,
    val displayName: String? = null,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    /** 所属机构与班级（为空表示个人用户）。 */
    val orgIds: List<String> = emptyList(),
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
)
