package com.echinese.feature.profile.me

import com.echinese.core.data.learning.CloudDailyGoalType
import com.echinese.core.data.learning.CloudLearnerGoal
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.data.learning.CloudLearningPreferencesDto
import com.echinese.core.data.learning.CloudReviewSummaryDto
import com.echinese.core.data.learning.NoopCloudLearningApi
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.MockConfigRepository
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SupportContact
import com.echinese.core.model.study.Goal
import com.echinese.core.model.study.Purpose
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 「我的」的仓库聚合、学习足迹、当前课程与空数据降级。 */
class MeModelTest {
    private val clock = FakeClock(TEST_NOW_MS)

    @Test
    fun `聚合目标足迹课程与学会的词`() = runTest {
        val model = MeModel(meRepositories(), mockAccount(clock), mockSettings(), MockConfigRepository(), clock, TEST_ZONE)
        val state = model.state.first()

        assertTrue(state.loaded)
        assertEquals("Rina", state.displayName)
        assertFalse(state.guest)
        assertEquals(3, state.goal?.level)
        assertEquals(listOf(Purpose.EXAM, Purpose.WORK), state.goal?.purposes)
        assertNotNull(state.examMs)
        assertEquals(TEST_WEEK, state.week)
        assertEquals(47, state.weekNumber)
        assertEquals(14, state.calendar.size)
        assertEquals(
            listOf(10, 18, 0, 20, 15, 8, 0, 10, 18, 0, 12, 20, 8, 12),
            state.calendar.map { it.minutes },
        )
        assertEquals(6, state.streakDays)
        assertEquals(80, state.weekMinutes)
        assertEquals(214, state.wordsLearned)
        assertEquals(3, state.equivalentLevel)
        assertEquals("hsk3", state.courseId)
        assertEquals("Kursus ujian HSK 3", state.courseTitle["id"])
    }

    /** AU-5：没有会话或游客会话都算游客，界面据此把头部变成登录入口。 */
    @Test
    fun `没有会话或游客会话都按游客展示`() = runTest {
        val noSession = MeModel(
            meRepositories(),
            MockAccountRepository(clock, null),
            mockSettings(),
            MockConfigRepository(),
            clock,
            TEST_ZONE,
        )
        val guestSession = MeModel(
            meRepositories(),
            MockAccountRepository(clock, Session("guest-1", guest = true)),
            mockSettings(),
            MockConfigRepository(),
            clock,
            TEST_ZONE,
        )

        assertTrue(noSession.state.first().guest)
        assertTrue(guestSession.state.first().guest)
    }

    @Test
    fun `本级完成比例取当前级别考纲已掌握占比`() = runTest {
        val model = MeModel(
            meRepositories(syllabus = TestSyllabusRepository(testLevelPoints())),
            mockAccount(clock),
            mockSettings(),
            MockConfigRepository(),
            clock,
            TEST_ZONE,
        )
        val state = model.state.first()

        assertEquals(3, state.equivalentLevel)
        assertEquals(80, state.levelPercent)
        assertEquals("Urusan sehari-hari: bank, dokter, transportasi.", state.canDo["id"])
    }

    @Test
    fun `考纲为空时本级完成比例为null`() = runTest {
        val model = MeModel(meRepositories(), mockAccount(clock), mockSettings(), MockConfigRepository(), clock, TEST_ZONE)
        val state = model.state.first()

        assertEquals(null, state.levelPercent)
    }

    @Test
    fun `没有目标时目标考试日期与水平为空`() = runTest {
        val model = MeModel(meRepositories(goal = null), mockAccount(clock), mockSettings(), MockConfigRepository(), clock, TEST_ZONE)
        val state = model.state.first()

        assertTrue(state.loaded)
        assertNull(state.goal)
        assertNull(state.examMs)
        assertEquals(TEST_WEEK, state.week)
        assertEquals(3, state.equivalentLevel, "最新预计分数仍能给出水平")
        assertEquals(14, state.calendar.size, "没有目标也画 14 天日历")
    }

    @Test
    fun `当前课程优先用设置里选过的课程`() = runTest {
        val settings = mockSettings().apply {
            settings.value = settings.value.copy(currentCourseId = "missing")
        }
        val model = MeModel(meRepositories(), mockAccount(clock), settings, MockConfigRepository(), clock, TEST_ZONE)
        val state = model.state.first()

        assertEquals("hsk3", state.courseId, "设置里的课程不存在时回退到目标等级的课程")
        assertEquals("Kursus ujian HSK 3", state.courseTitle["id"])
    }

    @Test
    fun `没有课程时不崩课程行为空`() = runTest {
        val emptyCourses = object : com.echinese.core.data.api.CourseRepository by TestCourses {
            override suspend fun courses() = emptyList<com.echinese.core.model.course.CourseSummary>()
        }
        val model = MeModel(
            meRepositories(courses = emptyCourses),
            mockAccount(clock),
            mockSettings(),
            MockConfigRepository(),
            clock,
            TEST_ZONE,
        )
        val state = model.state.first()

        assertEquals("", state.courseId)
        assertTrue(state.courseTitle["id"].isBlank())
    }

    @Test
    fun `保存学习目的写回目标且不改其他字段`() = runTest {
        val repos = meRepositories()
        val model = MeModel(repos, mockAccount(clock), mockSettings(), MockConfigRepository(), clock, TEST_ZONE)

        model.savePurposes(listOf(Purpose.WORK, "unknown", Purpose.WORK))
        assertEquals(listOf(Purpose.WORK), repos.study.goal().value?.purposes)
        assertEquals(3, repos.study.goal().value?.level)
        assertEquals("2027-03-12", repos.study.goal().value?.examDate)
        assertEquals(15, repos.study.goal().value?.dailyMinutes)
    }

    @Test
    fun `联系渠道来自 AppConfig`() = runTest {
        val config = MockConfigRepository(
            AppConfig(support = SupportContact(whatsapp = "+6281234567890")),
        )
        val state = MeModel(meRepositories(), mockAccount(clock), mockSettings(), config, clock, TEST_ZONE).state.first()

        assertEquals("+6281234567890", state.support.whatsapp)
        assertTrue(state.support.any)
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

    @Test
    fun `REQ-022 已登录融合云端7日足迹与今日分钟数_离线404保留本地足迹`() = runTest {
        val fakeCloud = object : CloudLearningApi by NoopCloudLearningApi {
            override suspend fun overview(): CloudLearningOverviewDto = CloudLearningOverviewDto(
                todayCompletedLessons = 2,
                todayStudyMinutes = 25,
                // 2026-11-18 本机原本为 0 分钟，云端活跃后应点亮；2026-11-22 今日分钟由 12 提升为 25
                activeDates7d = listOf("2026-11-18", "2026-11-22"),
                reviewSummary = CloudReviewSummaryDto(dailyStreak = 9),
            )
        }
        val model = MeModel(
            meRepositories(),
            mockAccount(clock),
            mockSettings(),
            MockConfigRepository(),
            clock,
            TEST_ZONE,
            cloudLearning = fakeCloud,
        )
        val state = model.state.first()

        assertEquals(25, state.todayMinutes)
        assertEquals(9, state.streakDays)
        // 2026-11-18（下标 9）由 0 → 1（Light）；今日 2026-11-22（下标 13）由 12 → 25（Full）
        assertEquals(FootprintLevel.Light, state.calendar[9].level)
        assertEquals(25, state.calendar[13].minutes)
        assertEquals(FootprintLevel.Full, state.calendar[13].level)
        assertEquals(80 + 1 + (25 - 12), state.weekMinutes)

        // 404/离线降级保持原样
        val fallback = MeModel(
            meRepositories(),
            mockAccount(clock),
            mockSettings(),
            MockConfigRepository(),
            clock,
            TEST_ZONE,
            cloudLearning = NoopCloudLearningApi,
        ).state.first()
        assertEquals(12, fallback.todayMinutes)
        assertEquals(80, fallback.weekMinutes)
        assertEquals(6, fallback.streakDays)
    }

    @Test
    fun `REQ-022 syncPreferencesToCloud同步目标与讲解语并静默处理游客与异常`() = runTest {
        val sent = mutableListOf<UpdateCloudPreferencesRequestDto>()
        val fakeCloud = object : CloudLearningApi by NoopCloudLearningApi {
            override suspend fun updatePreferences(request: UpdateCloudPreferencesRequestDto): CloudLearningPreferencesDto {
                sent += request
                return CloudLearningPreferencesDto(
                    primaryGoal = request.primaryGoal,
                    dailyGoalType = request.dailyGoalType ?: CloudDailyGoalType.MINUTES,
                    dailyGoalTarget = request.dailyGoalTarget ?: 15,
                    explanationLocale = request.explanationLocale,
                )
            }
        }
        val signedIn = Session("u-1", guest = false, accessToken = "tok")
        val guest = Session("u-guest", guest = true)
        val workGoal = Goal(level = 2, purposes = listOf(Purpose.WORK), dailyMinutes = 20)

        val updated = syncPreferencesToCloud(fakeCloud, signedIn, workGoal, explainLang = "en", pinnedCourseId = "cr_biz")
        assertNotNull(updated)
        assertEquals(1, sent.size)
        assertEquals(CloudLearnerGoal.WORKPLACE, sent.single().primaryGoal)
        assertEquals(CloudDailyGoalType.MINUTES, sent.single().dailyGoalType)
        assertEquals(20, sent.single().dailyGoalTarget)
        assertEquals("en", sent.single().explanationLocale)
        assertEquals("cr_biz", sent.single().pinnedCourseId)

        // 游客不发送
        assertNull(syncPreferencesToCloud(fakeCloud, guest, workGoal, explainLang = "id"))
        assertEquals(1, sent.size)

        // 异常静默降级不抛错
        val brokenApi = object : CloudLearningApi by NoopCloudLearningApi {
            override suspend fun updatePreferences(request: UpdateCloudPreferencesRequestDto): CloudLearningPreferencesDto? {
                throw IllegalStateException("network boom")
            }
        }
        assertNull(syncPreferencesToCloud(brokenApi, signedIn, workGoal, explainLang = "zh"))
    }
}
