package com.echinese.feature.profile.me

import com.echinese.core.data.mock.MockConfigRepository
import com.echinese.core.model.Langs
import com.echinese.core.model.config.AppConfig
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 「我的」与周报的仓库聚合、设置写回和空数据降级。 */
class MeModelTest {
    private val clock = FakeClock(TEST_NOW_MS)

    @Test
    fun `聚合目标本周记录曲线收藏与设置`() = runTest {
        val account = mockAccount(clock)
        val settings = mockSettings()
        val model = MeModel(meRepositories(), account, settings, MockConfigRepository(), clock, TEST_ZONE)
        val state = model.state.first()

        assertTrue(state.loaded)
        assertEquals("Rina", state.displayName)
        assertFalse(state.guest)
        assertEquals(3, state.goal?.level)
        assertNotNull(state.examMs)
        assertEquals(TEST_WEEK, state.week)
        assertEquals(47, state.weekNumber)
        assertEquals(listOf(10, 18, 0, 12, 20, 8, 12), state.weekBars.map { it.minutes })
        assertTrue(state.weekBars.last().today)
        assertEquals(80, state.weekMinutes)
        assertEquals(6, state.streakDays)
        assertEquals(46, state.curve.delta)
        assertEquals(15, state.favorites)
        assertEquals(Langs.ID, state.settings.uiLang)
        assertEquals("paper", state.settings.skinId)
        assertEquals("new_words", state.settings.pinyinDisplay)
        assertEquals(20 * 60, state.settings.reminderMinuteOfDay)
    }

    @Test
    fun `没有目标时目标与考试日期为空`() = runTest {
        val model = MeModel(meRepositories(goal = null), mockAccount(clock), mockSettings(), MockConfigRepository(), clock, TEST_ZONE)
        val state = model.state.first()

        assertTrue(state.loaded)
        assertNull(state.goal)
        assertNull(state.examMs)
        assertEquals(TEST_WEEK, state.week)
    }

    @Test
    fun `设置写回设置流`() = runTest {
        val account = mockAccount(clock)
        val settings = mockSettings()
        val model = MeModel(meRepositories(), account, settings, MockConfigRepository(), clock, TEST_ZONE)

        model.selectUiLang(Langs.EN)
        assertEquals(Langs.EN, settings.settings.value.uiLang)
        model.selectExplainLang(Langs.ZH)
        assertEquals(Langs.ZH, settings.settings.value.explainLang)
        model.selectPinyinDisplay("off")
        assertEquals("off", settings.settings.value.pinyinDisplay)
        model.selectSoundOn(false)
        assertFalse(settings.settings.value.soundOn)
        model.selectHapticsOn(false)
        assertFalse(settings.settings.value.hapticsOn)
        model.selectSkin("sunset")
        assertEquals("sunset", settings.settings.value.skinId)
        model.selectReminderMinute(null)
        assertNull(settings.settings.value.reminderMinuteOfDay)
    }

    @Test
    fun `语言列表随 AppConfig 变化`() = runTest {
        val config = MockConfigRepository(
            AppConfig(
                uiLangs = listOf(Langs.ID, "th"),
                explainLangs = listOf(Langs.EN, "th"),
                langNames = mapOf(Langs.ID to "Bahasa Indonesia", Langs.EN to "English", "th" to "ไทย"),
            ),
        )
        val state = MeModel(meRepositories(), mockAccount(clock), mockSettings(), config, clock, TEST_ZONE).state.first()

        assertEquals(listOf(Langs.ID, "th"), state.uiLangs)
        assertEquals(listOf(Langs.EN, "th"), state.explainLangs)
        assertEquals("ไทย", state.langNames["th"])
        assertEquals(AppConfig().skins, state.config.skins)
    }

    @Test
    fun `周报模型返回报告与账号昵称`() = runTest {
        val state = WeeklyReportModel(meRepositories(), mockAccount(clock), TEST_WEEK).state.first()

        assertTrue(state.loaded)
        assertEquals("Rina", state.accountName)
        assertEquals(TEST_WEEK, state.report?.week)
        assertEquals(5, state.report?.studyDays)
        assertEquals(68, state.report?.minutes)
        assertEquals(32, state.report?.newWords)
        assertEquals(9, state.report?.let { reportDelta(it) })
    }
}
