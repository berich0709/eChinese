package com.echinese.feature.profile.me

import com.echinese.core.data.mock.MockSettingsRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.account.Session
import com.echinese.core.model.account.UserSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 设置页写入路径：每个开关 / 选项都写回 UserSettings 的对应字段。 */
class SettingsModelTest {
    private val base = UserSettings()

    @Test
    fun `每个开关写回对应字段`() = runTest {
        val settings = MockSettingsRepository(base)
        val model = SettingsModel(settings)

        model.apply(SettingsChange.AutoplayAudio(false))
        assertFalse(settings.settings.value.autoplayAudio)
        model.apply(SettingsChange.AiEnabled(false))
        assertFalse(settings.settings.value.aiEnabled)
        model.apply(SettingsChange.AiExpanded(true))
        assertTrue(settings.settings.value.aiExpanded)
        model.apply(SettingsChange.ReviewReminder(false))
        assertFalse(settings.settings.value.reviewReminder)
        model.apply(SettingsChange.AutoDownloadNextUnit(false))
        assertFalse(settings.settings.value.autoDownloadNextUnit)
        model.apply(SettingsChange.WifiOnlyDownload(false))
        assertFalse(settings.settings.value.wifiOnlyDownload)
        model.apply(SettingsChange.SoundOn(false))
        assertFalse(settings.settings.value.soundOn)
        model.apply(SettingsChange.HapticsOn(false))
        assertFalse(settings.settings.value.hapticsOn)
    }

    @Test
    fun `每个选项写回对应字段`() = runTest {
        val settings = MockSettingsRepository(base)
        val model = SettingsModel(settings)

        model.apply(SettingsChange.UiLang(Langs.EN))
        assertEquals(Langs.EN, settings.settings.value.uiLang)
        model.apply(SettingsChange.ExplainLang(Langs.ZH))
        assertEquals(Langs.ZH, settings.settings.value.explainLang)
        model.apply(SettingsChange.PinyinDisplay("off"))
        assertEquals("off", settings.settings.value.pinyinDisplay)
        model.apply(SettingsChange.Script(ScriptSetting.Traditional.value))
        assertEquals("traditional", settings.settings.value.script)
        model.apply(SettingsChange.AudioRate(1.25f))
        assertEquals(1.25f, settings.settings.value.audioRate)
        model.apply(SettingsChange.ReminderMinute(null))
        assertNull(settings.settings.value.reminderMinuteOfDay)
        model.apply(SettingsChange.VideoQuality(VideoQualitySetting.Hd.value))
        assertEquals("hd", settings.settings.value.videoQuality)
        model.apply(SettingsChange.FontScale(FontSizeSetting.Large.value))
        assertEquals("large", settings.settings.value.fontScale)
        model.apply(SettingsChange.DarkMode(DarkModeSetting.Dark.value))
        assertEquals("dark", settings.settings.value.darkMode)
        model.apply(SettingsChange.SkinId("jade"))
        assertEquals("jade", settings.settings.value.skinId)
    }

    @Test
    fun `一个事件只改一个字段`() = runTest {
        val settings = MockSettingsRepository(base)
        SettingsModel(settings).apply(SettingsChange.AiEnabled(false))

        assertEquals(base.copy(aiEnabled = false), settings.settings.value)
    }

    @Test
    fun `未知枚举值按默认档位显示`() {
        assertEquals(ScriptSetting.Simplified, ScriptSetting.from("kana"))
        assertEquals(FontSizeSetting.Standard, FontSizeSetting.from("huge"))
        assertEquals(DarkModeSetting.System, DarkModeSetting.from("auto"))
        assertEquals(VideoQualitySetting.Sd, VideoQualitySetting.from("4k"))
    }

    @Test
    fun `语速显示为小数加乘号`() {
        assertEquals("0.75×", audioRateText(0.75f))
        assertEquals("1.0×", audioRateText(1f))
        assertEquals("1.25×", audioRateText(1.25f))
        assertEquals(listOf(0.75f, 1f, 1.25f), AUDIO_RATE_OPTIONS)
        assertTrue(isSameAudioRate(0.75f, 0.7500001f))
        assertFalse(isSameAudioRate(0.75f, 1f))
    }

    @Test
    fun `登录方式按会话字段推断`() {
        assertEquals("profile.settings.method.guest", loginMethodKey(null))
        assertEquals("profile.settings.method.guest", loginMethodKey(Session("u-guest", guest = true)))
        // 真实后端会话没有 u-email- 前缀：以 Session.email 为准（sop/22）。
        assertEquals("profile.settings.method.email", loginMethodKey(Session("u-email-rina@example.com")))
        assertEquals(
            "profile.settings.method.email",
            loginMethodKey(Session("real-user-id", email = "rina@example.com")),
        )
        assertEquals("profile.settings.method.org", loginMethodKey(Session("u-jaya001", orgIds = listOf("org-jaya"))))
        assertEquals("profile.settings.method.phone", loginMethodKey(Session("u-6281234567890")))
        assertEquals("profile.settings.method.account", loginMethodKey(Session("google-123")))
    }
}
