package com.echinese.feature.profile

import com.echinese.core.data.mock.MockConfigRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SkinSpec
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 「我的」页的数字格式、设置写回和仓库到状态的拼装。 */
class ProfileModelTest {
    private val clock = FakeClock(1_795_576_800_000L)

    @Test
    fun `XP 千分位按界面语言格式化`() {
        assertEquals("2.340", formatXp(2340, Langs.ID))
        assertEquals("2,340", formatXp(2340, Langs.EN))
        assertEquals("2340", formatXp(2340, Langs.ZH))
        assertEquals("0", formatXp(0, Langs.ID))
        assertEquals("1.000.000", formatXp(1_000_000, Langs.ID))
        assertEquals("-2.340", formatXp(-2340, Langs.ID))
    }

    @Test
    fun `学习时间按完整小时向下取整`() {
        assertEquals(18, studyHours(1080))
        assertEquals(18, studyHours(1139))
        assertEquals(1, studyHours(60))
        assertEquals(0, studyHours(59))
        assertEquals(0, studyHours(-30))
    }

    @Test
    fun `下载大小按十进制 MB 取整`() {
        assertEquals(186L, downloadMegabytes(186_000_000L))
        assertEquals(185L, downloadMegabytes(185_999_999L))
        assertEquals(0L, downloadMegabytes(-1L))
    }

    @Test
    fun `选语言后写回设置`() = runTest {
        val repos = mockRepositories(clock)
        val model = ProfileModel(repos)

        model.selectUiLang(Langs.EN)
        assertEquals(Langs.EN, repos.settings.settings.value.uiLang)

        model.selectExplainLang(Langs.ZH)
        assertEquals(Langs.ZH, repos.settings.settings.value.explainLang)

        model.selectPinyinDisplay("off")
        assertEquals("off", repos.settings.settings.value.pinyinDisplay)

        model.selectSkin("sky")
        assertEquals("sky", repos.settings.settings.value.skinId)
    }

    @Test
    fun `声音与震动开关写回设置`() = runTest {
        val repos = mockRepositories(clock)
        val model = ProfileModel(repos)

        model.selectSoundOn(false)
        assertFalse(repos.settings.settings.value.soundOn)

        model.selectHapticsOn(false)
        assertFalse(repos.settings.settings.value.hapticsOn)

        model.selectSoundOn(true)
        model.selectHapticsOn(true)
        assertTrue(repos.settings.settings.value.soundOn)
        assertTrue(repos.settings.settings.value.hapticsOn)
    }

    @Test
    fun `语言菜单三行的当前值随设置变化`() = runTest {
        val repos = mockRepositories(clock)
        val model = ProfileModel(repos)

        fun values(state: ProfileUiState) = languageMenuValues(
            uiLang = state.uiLang,
            explainLang = state.explainLang,
            pinyinDisplay = state.pinyinDisplay,
            strings = Strings(state.uiLang, listOf(ProfileStrings)),
            langNames = state.langNames,
        )

        val before = values(model.state.first())
        assertEquals("Bahasa Indonesia", before.uiLang)
        assertEquals("Bahasa Indonesia", before.explainLang)
        assertEquals("Hanya kata baru", before.pinyinDisplay)

        model.selectUiLang(Langs.EN)
        model.selectExplainLang(Langs.ZH)
        model.selectPinyinDisplay("off")

        val after = values(model.state.first())
        assertEquals("English", after.uiLang)
        assertEquals("中文", after.explainLang)
        assertEquals("Hidden", after.pinyinDisplay)
    }

    @Test
    fun `皮肤列表与显示名来自服务端配置`() = runTest {
        val config = AppConfig(
            skins = listOf("jade", "sunset"),
            skinThemes = listOf(SkinSpec("sunset", "Sunset", mapOf("brand" to "#E8702A"))),
        )
        val repos = mockRepositories(clock).copy(config = MockConfigRepository(config))
        val state = ProfileModel(repos).state.first()
        val strings = Strings(state.uiLang, listOf(ProfileStrings))

        assertEquals(listOf("jade", "sunset"), Skins.available(state.config).map { it.first })
        assertEquals("Hijau giok", skinName("jade", state.config, strings))
        assertEquals("Sunset", skinName("sunset", state.config, strings))
        // 配置里已经没有 / 客户端不认识的 id：回退默认皮肤显示名。
        assertEquals("Hijau giok", skinName("ghost", state.config, strings))

        val noName = config.copy(skinThemes = listOf(SkinSpec("sunset", "", mapOf("brand" to "#E8702A"))))
        assertEquals("sunset", skinName("sunset", noName, strings))
    }

    @Test
    fun `语言列表随 AppConfig 变化`() = runTest {
        val config = AppConfig(
            uiLangs = listOf(Langs.ID, "th"),
            explainLangs = listOf(Langs.EN, "th"),
            langNames = mapOf(Langs.ID to "Bahasa Indonesia", Langs.EN to "English", "th" to "ไทย"),
        )
        val repos = mockRepositories(clock).copy(config = MockConfigRepository(config))

        val state = ProfileModel(repos).state.first()
        assertEquals(listOf(Langs.ID, "th"), state.uiLangs)
        assertEquals(listOf(Langs.EN, "th"), state.explainLangs)
        assertEquals("ไทย", state.langNames["th"])
        assertEquals("ไทย", languageName("th", state.langNames))
        assertEquals("vi", languageName("vi", state.langNames), "配置里没有名称时显示语言代码")
    }

    @Test
    fun `未知拼音档位按默认显示`() {
        assertEquals(PinyinDisplay.NewWords, PinyinDisplay.from("unknown"))
        assertEquals("all", PinyinDisplay.All.value)
        assertEquals("new_words", PinyinDisplay.NewWords.value)
        assertEquals("off", PinyinDisplay.Off.value)
    }

    @Test
    fun `聚合用户目标当前课程统计与设置`() = runTest {
        val state = ProfileModel(mockRepositories(clock)).state.first()

        assertEquals("Rina", state.session?.displayName)
        assertEquals("HSK 4", state.goal?.targetLevel)
        assertEquals(12, state.progress?.streakDays)
        assertEquals(2340, state.progress?.xpTotal)
        assertEquals(412, state.progress?.wordsMastered)
        assertEquals(1080, state.progress?.studyMinutesTotal)
        assertEquals(0, state.entitlementCount)
        assertEquals(186_000_000L, state.usedBytes)
        assertEquals("Jaya", state.orgShortName)
        assertEquals(Langs.ID, state.uiLang)
        assertEquals("new_words", state.pinyinDisplay)
        assertEquals("jade", state.skinId)
        assertTrue(state.soundOn)
        assertTrue(state.hapticsOn)
        assertEquals(DEFAULT_REMINDER_MINUTE, state.reminderMinuteOfDay)
    }

    @Test
    fun `提醒时间写回设置`() = runTest {
        val repos = mockRepositories(clock)
        val model = ProfileModel(repos)

        model.selectReminderMinute(7 * 60)
        assertEquals(7 * 60, repos.settings.settings.value.reminderMinuteOfDay)

        model.selectReminderMinute(null)
        assertNull(repos.settings.settings.value.reminderMinuteOfDay)
    }

    @Test
    fun `提醒时间显示为两位时刻或关闭`() {
        val strings = Strings(Langs.ID, listOf(ProfileStrings))

        assertEquals("07:00", formatReminderMinute(7 * 60))
        assertEquals("07:05", formatReminderMinute(7 * 60 + 5))
        assertEquals("20:00", formatReminderMinute(20 * 60))
        assertEquals("00:00", formatReminderMinute(-1))
        assertEquals("23:59", formatReminderMinute(24 * 60))
        assertEquals("20:00", reminderValueText(20 * 60, strings))
        assertEquals("Nonaktif", reminderValueText(null, strings))
    }

    @Test
    fun `提醒常用时间包含任务卡要求的五个`() {
        assertEquals(listOf(7 * 60, 12 * 60, 19 * 60, 20 * 60, 21 * 60), REMINDER_TIME_OPTIONS)
        assertTrue(DEFAULT_REMINDER_MINUTE in REMINDER_TIME_OPTIONS)
    }

    @Test
    fun `文案表三语完整`() {
        assertTrue(ProfileStrings.problems().isEmpty(), ProfileStrings.problems().toString())
    }
}
