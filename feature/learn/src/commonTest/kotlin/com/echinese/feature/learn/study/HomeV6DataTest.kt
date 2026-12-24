package com.echinese.feature.learn.study

import com.echinese.core.data.api.MemoryAccount
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.data.learning.CloudReviewSummaryDto
import com.echinese.core.data.learning.NoopCloudLearningApi
import com.echinese.core.model.account.Session
import com.echinese.core.model.study.DailySummaries
import com.echinese.core.model.study.DaySummary
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** REQ-012 & REQ-022：首页「待复习」本地 due <= now 口径及云端 review/summary 与 overview 融合/降级。 */
class HomeV6DataTest {

    @Test
    fun `REQ-012 homeDueCount只统计due小于等于now的考点`() {
        val now = 1_000_000L
        val states = listOf(
            // 已过期：计入
            KnowledgeState(pointId = "W-overdue", mastery = 0.5, due = now - 1L),
            // 刚好到期（due == now）：计入
            KnowledgeState(pointId = "W-exact", mastery = 0.9, due = now),
            // 未到期（即使 mastery 很低）：不计入
            KnowledgeState(pointId = "W-future", mastery = 0.1, due = now + 1L),
            // 已标熟（due == null）：不计入
            KnowledgeState(pointId = "W-familiar", mastery = 1.0, familiar = true, due = null),
            // 未排期（due == null）：不计入
            KnowledgeState(pointId = "W-none", mastery = 0.0, due = null),
        )

        assertEquals(2, homeDueCount(states, now))
        assertEquals(0, homeDueCount(emptyList(), now))
    }

    @Test
    fun `REQ-022 已登录时融合云端review_summary待复习数与overview今日分钟和课数`() = runTest {
        // DONE_DEC_17 = 2026-12-17（周四，Asia/Jakarta）
        val clock = FakeClock(DONE_DEC_17)
        val repos = studyRepositories(
            summaries = DailySummaries(
                streakDays = 2,
                days = listOf(DaySummary(date = "2026-12-17", minutes = 5, lessons = 1, attempts = 4)),
            ),
        ).copy(
            account = MemoryAccount(Session(userId = "u-1", guest = false, displayName = "Rina", accessToken = "tok")),
        )
        val fakeCloud = object : CloudLearningApi by NoopCloudLearningApi {
            override suspend fun overview(): CloudLearningOverviewDto = CloudLearningOverviewDto(
                todayCompletedLessons = 3,
                todayStudyMinutes = 18,
                activeDates7d = listOf("2026-12-14", "2026-12-16", "2026-12-17"),
            )

            override suspend fun reviewSummary(subject: String?): CloudReviewSummaryDto = CloudReviewSummaryDto(
                dueCount = 9,
                reviewedToday = 4,
                dailyStreak = 5,
            )
        }

        val extras = loadHomeV6Extras(repos, clock, "hsk1", 1, zone = JAKARTA, cloudLearning = fakeCloud)

        assertFalse(extras.guest)
        assertEquals(9, extras.dueReviewCount)
        assertEquals(18, extras.todayStudyMinutes)
        assertEquals(3, extras.todayCompletedLessons)
        // 本周周一 2026-12-14、周三 2026-12-16、周四 2026-12-17 均点亮
        assertTrue(extras.weekActiveDays[0])
        assertFalse(extras.weekActiveDays[1])
        assertTrue(extras.weekActiveDays[2])
        assertTrue(extras.weekActiveDays[3])
    }

    @Test
    fun `REQ-022 云端404或游客时保留本地待复习数与统计`() = runTest {
        val clock = FakeClock(DONE_DEC_17)
        val repos = studyRepositories(
            summaries = DailySummaries(
                streakDays = 1,
                days = listOf(DaySummary(date = "2026-12-17", minutes = 7, lessons = 1, attempts = 3)),
            ),
        ).copy(
            account = MemoryAccount(Session(userId = "u-1", guest = false, accessToken = "tok")),
        )

        val offlineExtras = loadHomeV6Extras(repos, clock, "hsk1", 1, zone = JAKARTA, cloudLearning = NoopCloudLearningApi)
        assertEquals(0, offlineExtras.dueReviewCount)
        assertEquals(7, offlineExtras.todayStudyMinutes)
        assertEquals(1, offlineExtras.todayCompletedLessons)
    }
}
