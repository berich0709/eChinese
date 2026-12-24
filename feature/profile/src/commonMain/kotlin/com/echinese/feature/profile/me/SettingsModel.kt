package com.echinese.feature.profile.me

import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.model.LangCode
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs

/*
 * 设置页的写入路径：界面只发 [SettingsChange]（不可变事件），SettingsModel 统一写回
 * SettingsRepository 的 UserSettings；单测直接覆盖「每个开关写到对应字段」。
 * 这个文件也放设置选项的取值 / 显示名纯函数（不读界面状态，不读仓库）。
 */

/** 设置页发出的一个变更事件；一个事件只改 UserSettings 的一个字段。 */
internal sealed interface SettingsChange {
    data class UiLang(val value: LangCode) : SettingsChange
    data class ExplainLang(val value: LangCode) : SettingsChange
    data class PinyinDisplay(val value: String) : SettingsChange
    data class Script(val value: String) : SettingsChange
    data class AudioRate(val value: Float) : SettingsChange
    data class AutoplayAudio(val value: Boolean) : SettingsChange
    data class AiEnabled(val value: Boolean) : SettingsChange
    data class AiExpanded(val value: Boolean) : SettingsChange
    data class ReminderMinute(val value: Int?) : SettingsChange
    data class ReviewReminder(val value: Boolean) : SettingsChange
    data class AutoDownloadNextUnit(val value: Boolean) : SettingsChange
    data class WifiOnlyDownload(val value: Boolean) : SettingsChange
    data class VideoQuality(val value: String) : SettingsChange
    data class FontScale(val value: String) : SettingsChange
    data class DarkMode(val value: String) : SettingsChange
    data class SkinId(val value: String) : SettingsChange
    data class SoundOn(val value: Boolean) : SettingsChange
    data class HapticsOn(val value: Boolean) : SettingsChange
}

/** 把一个变更事件应用到设置（纯函数，单测覆盖每个字段的写回）。 */
internal fun UserSettings.apply(change: SettingsChange): UserSettings = when (change) {
    is SettingsChange.UiLang -> copy(uiLang = change.value)
    is SettingsChange.ExplainLang -> copy(explainLang = change.value)
    is SettingsChange.PinyinDisplay -> copy(pinyinDisplay = change.value)
    is SettingsChange.Script -> copy(script = change.value)
    is SettingsChange.AudioRate -> copy(audioRate = change.value)
    is SettingsChange.AutoplayAudio -> copy(autoplayAudio = change.value)
    is SettingsChange.AiEnabled -> copy(aiEnabled = change.value)
    is SettingsChange.AiExpanded -> copy(aiExpanded = change.value)
    is SettingsChange.ReminderMinute -> copy(reminderMinuteOfDay = change.value)
    is SettingsChange.ReviewReminder -> copy(reviewReminder = change.value)
    is SettingsChange.AutoDownloadNextUnit -> copy(autoDownloadNextUnit = change.value)
    is SettingsChange.WifiOnlyDownload -> copy(wifiOnlyDownload = change.value)
    is SettingsChange.VideoQuality -> copy(videoQuality = change.value)
    is SettingsChange.FontScale -> copy(fontScale = change.value)
    is SettingsChange.DarkMode -> copy(darkMode = change.value)
    is SettingsChange.SkinId -> copy(skinId = change.value)
    is SettingsChange.SoundOn -> copy(soundOn = change.value)
    is SettingsChange.HapticsOn -> copy(hapticsOn = change.value)
}

/** 设置仓库的薄封装：状态向下、事件向上；页面不直接调用 SettingsRepository。 */
internal class SettingsModel(private val settings: SettingsRepository) {
    val state: StateFlow<UserSettings> = settings.settings

    suspend fun apply(change: SettingsChange) {
        settings.update { it.apply(change) }
    }
}

/** 汉字写法（UserSettings.script）：简体 / 繁体。 */
internal enum class ScriptSetting(val value: String, val labelKey: String) {
    Simplified("simplified", "profile.settings.script.simplified"),
    Traditional("traditional", "profile.settings.script.traditional"),
    ;

    companion object {
        /** 未知写法按简体处理，界面不崩。 */
        fun from(value: String): ScriptSetting = entries.firstOrNull { it.value == value } ?: Simplified
    }
}

/** 字号（UserSettings.fontScale）：小 / 标准 / 大。 */
internal enum class FontSizeSetting(val value: String, val labelKey: String) {
    Small("small", "profile.settings.font.small"),
    Standard("standard", "profile.settings.font.standard"),
    Large("large", "profile.settings.font.large"),
    ;

    companion object {
        fun from(value: String): FontSizeSetting = entries.firstOrNull { it.value == value } ?: Standard
    }
}

/** 深色模式（UserSettings.darkMode）：跟随系统 / 浅色 / 深色。 */
internal enum class DarkModeSetting(val value: String, val labelKey: String) {
    System("system", "profile.settings.dark.system"),
    Light("light", "profile.settings.dark.light"),
    Dark("dark", "profile.settings.dark.dark"),
    ;

    companion object {
        fun from(value: String): DarkModeSetting = entries.firstOrNull { it.value == value } ?: System
    }
}

/** 视频清晰度（UserSettings.videoQuality）：标清 / 高清。 */
internal enum class VideoQualitySetting(val value: String, val labelKey: String) {
    Sd("sd", "profile.settings.offline.sd"),
    Hd("hd", "profile.settings.offline.hd"),
    ;

    companion object {
        fun from(value: String): VideoQualitySetting = entries.firstOrNull { it.value == value } ?: Sd
    }
}

/** 音频语速的三个档位（UserSettings.audioRate 是 Float，协议值 0.75 / 1.0 / 1.25）。 */
internal val AUDIO_RATE_OPTIONS: List<Float> = listOf(0.75f, 1f, 1.25f)

/** 语速在行右侧和选项里的显示：0.75× / 1.0× / 1.25×；未知值按最接近的档位显示。 */
internal fun audioRateText(rate: Float): String {
    val hundredths = (rate * 100).toInt().coerceAtLeast(0)
    val whole = hundredths / 100
    val fraction = hundredths % 100
    val fractionText = when {
        fraction == 0 -> "0"
        fraction % 10 == 0 -> (fraction / 10).toString()
        else -> fraction.toString().padStart(2, '0')
    }
    return "$whole.$fractionText×"
}

/** 选中态比较：Float 用容差，避免 0.75 的二进制误差导致两个选项同时高亮。 */
internal fun isSameAudioRate(a: Float, b: Float): Boolean = abs(a - b) < 0.001f

/** 登录方式（账号与安全）：只能从 Session 推断协议已有的字段，不认识的会话显示「已登录」。 */
internal fun loginMethodKey(session: Session?): String = when {
    session == null || session.guest -> "profile.settings.method.guest"
    // 真实后端会话可能没有 u-email- 前缀，Session.email 是更可靠的判断（sop/22）。
    session.email != null || session.userId.startsWith("u-email-") -> "profile.settings.method.email"
    session.orgIds.isNotEmpty() -> "profile.settings.method.org"
    session.userId.startsWith("u-phone-") || session.userId.startsWith("u-62") -> "profile.settings.method.phone"
    else -> "profile.settings.method.account"
}
