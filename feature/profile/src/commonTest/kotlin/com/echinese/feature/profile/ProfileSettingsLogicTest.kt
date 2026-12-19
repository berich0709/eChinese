package com.echinese.feature.profile

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SkinSpec
import com.echinese.feature.profile.me.languageName
import com.echinese.feature.profile.me.skinName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 旧「我的」页（ProfileModel）删除后仍被 repos 我的页与设置面板使用的纯逻辑：
 * 语言 / 皮肤显示名、拼音档位、提醒时间显示，以及文案表完整性。
 */
class ProfileSettingsLogicTest {
    private val strings = Strings(Langs.ID, listOf(ProfileStrings))

    @Test
    fun 皮肤列表与显示名来自服务端配置() {
        val config = AppConfig(
            skins = listOf("porcelain", "sunset"),
            skinThemes = listOf(SkinSpec("sunset", "Sunset", mapOf("brand" to "#E8702A"))),
        )

        assertEquals(listOf("porcelain", "sunset"), Skins.available(config).map { it.first })
        assertEquals("Porselen biru", skinName("porcelain", config, strings))
        assertEquals("Sunset", skinName("sunset", config, strings))
        // 配置里已经没有 / 客户端不认识的 id：回退默认皮肤（景德青花）显示名。
        assertEquals("Porselen biru", skinName("ghost", config, strings))
        // 已下线的旧皮肤 id 同样映射到景德青花。
        assertEquals("Porselen biru", skinName("jade", config, strings))

        val noName = config.copy(skinThemes = listOf(SkinSpec("sunset", "", mapOf("brand" to "#E8702A"))))
        assertEquals("sunset", skinName("sunset", noName, strings))
    }

    @Test
    fun 语言名称来自配置没有时显示语言代码() {
        val langNames = mapOf(Langs.ID to "Bahasa Indonesia", Langs.EN to "English", "th" to "ไทย")

        assertEquals("ไทย", languageName("th", langNames))
        assertEquals("vi", languageName("vi", langNames), "配置里没有名称时显示语言代码")
    }

    @Test
    fun 未知拼音档位按默认显示() {
        assertEquals(PinyinDisplay.NewWords, PinyinDisplay.from("unknown"))
        assertEquals("all", PinyinDisplay.All.value)
        assertEquals("new_words", PinyinDisplay.NewWords.value)
        assertEquals("off", PinyinDisplay.Off.value)
    }

    @Test
    fun 提醒时间显示为两位时刻或关闭() {
        assertEquals("07:00", formatReminderMinute(7 * 60))
        assertEquals("07:05", formatReminderMinute(7 * 60 + 5))
        assertEquals("20:00", formatReminderMinute(20 * 60))
        assertEquals("00:00", formatReminderMinute(-1))
        assertEquals("23:59", formatReminderMinute(24 * 60))
        assertEquals("20:00", reminderValueText(20 * 60, strings))
        assertEquals("Nonaktif", reminderValueText(null, strings))
    }

    @Test
    fun 提醒常用时间包含任务卡要求的五个() {
        assertEquals(listOf(7 * 60, 12 * 60, 19 * 60, 20 * 60, 21 * 60), REMINDER_TIME_OPTIONS)
        assertTrue(DEFAULT_REMINDER_MINUTE in REMINDER_TIME_OPTIONS)
    }

    @Test
    fun 文案表三语完整() {
        assertTrue(ProfileStrings.problems().isEmpty(), ProfileStrings.problems().toString())
    }
}
