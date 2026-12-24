package com.echinese.feature.learn.study

import com.echinese.core.data.api.DefaultConfig
import com.echinese.core.data.api.DiscoveredCourse
import com.echinese.core.data.api.DiscoveredCourseDetail
import com.echinese.core.data.api.MemoryAccount
import com.echinese.core.data.api.MemorySettings
import com.echinese.core.data.api.NoEntitlements
import com.echinese.core.data.api.NoEvents
import com.echinese.core.data.api.NoLookup
import com.echinese.core.data.api.NoPlay
import com.echinese.core.data.api.NoResume
import com.echinese.core.data.api.NoUiStrings
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RichCourseCatalogDiscovery
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.learning.CloudCourseOverviewDto
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.data.learning.CloudLearningPreferencesDto
import com.echinese.core.data.learning.CloudReviewSummaryDto
import com.echinese.core.data.learning.NoopCloudLearningApi
import com.echinese.core.data.mock.MockSpeechRepository
import com.echinese.core.data.study.LocalStudyRepository
import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LearnerHomeStrategyTest {

    private val nowMs = 1_798_027_200_000L // 2026-12-23T12:00:00Z

    private fun buildRepos(
        session: Session?,
        overview: CloudLearningOverviewDto?,
        discovered: List<DiscoveredCourseDetail> = emptyList(),
        onFlush: () -> Unit = {},
    ): Repositories {
        val content = MockContentApi()
        val syllabus = CachedSyllabusRepository(content, null)
        val courses = CachedCourseRepository(content, null)
        val study = LocalStudyRepository(MemoryStudyStore(), courses, syllabus, Clock { nowMs })
        val cloud = if (overview != null) {
            object : CloudLearningApi by NoopCloudLearningApi {
                override suspend fun overview(): CloudLearningOverviewDto = overview
            }
        } else {
            null
        }
        val catalog = object : RichCourseCatalogDiscovery {
            override suspend fun catalogCourses(): List<DiscoveredCourse> = discovered.map {
                DiscoveredCourse(it.courseId, it.packId, it.title, it.level, it.contentVersion, it.version)
            }
            override suspend fun catalogCourseDetails(): List<DiscoveredCourseDetail> = discovered
            override suspend fun catalogCourseDetail(courseId: String): DiscoveredCourseDetail? =
                discovered.firstOrNull { it.courseId == courseId }
        }
        return Repositories(
            syllabus = syllabus,
            courses = courses,
            study = study,
            speech = MockSpeechRepository(),
            play = NoPlay,
            events = NoEvents,
            lookup = NoLookup,
            account = MemoryAccount(session),
            settings = MemorySettings(),
            entitlements = NoEntitlements,
            config = DefaultConfig,
            strings = NoUiStrings,
            resume = NoResume,
            catalog = catalog,
            cloudLearning = cloud,
            flushLearnEvents = { onFlush() },
        )
    }

    @Test
    fun `andi停学16天登录新设备时按云端lastActiveAt识别回归热身态且先冲刷学习队列`() = runTest {
        var flushed = false
        val discovered = listOf(
            DiscoveredCourseDetail(
                courseId = "cr_acgu4s58pdeq",
                packId = "pack-1",
                title = LocalizedText.of(Langs.ZH to "HSK 1 · 问候与自我介绍"),
                level = 1,
                contentVersion = "0.1.1",
                version = 1001,
                lessonCount = 4,
            ),
        )
        val repos = buildRepos(
            session = Session(userId = "u-andi", displayName = "Andi", accessToken = "tok"),
            overview = CloudLearningOverviewDto(
                totalCompletedLessons = 2,
                completedLessonIds = listOf("ls_1", "ls_2"),
                lastActiveAt = "2026-12-07T10:00:00Z", // 16 天前
                courses = listOf(
                    CloudCourseOverviewDto(
                        courseId = "cr_acgu4s58pdeq",
                        startedLessons = 2,
                        completedLessons = 2,
                        lastLessonId = "ls_2",
                    ),
                ),
                preferences = CloudLearningPreferencesDto(
                    primaryGoal = "textbook",
                    pinnedCourseId = "cr_acgu4s58pdeq",
                    onboardingCompleted = true,
                ),
            ),
            discovered = discovered,
            onFlush = { flushed = true },
        )
        val model = LearnerHomeModel(repos, Clock { nowMs }, TimeZone.UTC)
        val state = model.state.first { it.loaded }
        assertTrue(flushed, "加载首页前应冲刷本地待发学习事件")
        assertEquals(true, state.hero?.returningAfter7Days, "距云端 lastActiveAt 16 天应识别为 ≥7 天回归热身态")
    }

    @Test
    fun `sari学到第3课一半且连续活跃5天与rizky今日达标均精确映射`() = runTest {
        val discovered = listOf(
            DiscoveredCourseDetail(
                courseId = "cr_acgu4s58pdeq",
                packId = "pack-1",
                title = LocalizedText.of(Langs.ZH to "HSK 1 · 问候与自我介绍"),
                level = 1,
                contentVersion = "0.1.1",
                version = 1001,
                lessonCount = 4,
            ),
        )
        val repos = buildRepos(
            session = Session(userId = "u-sari", displayName = "Sari", accessToken = "tok"),
            overview = CloudLearningOverviewDto(
                todayCompletedLessons = 2,
                totalCompletedLessons = 2,
                completedLessonIds = listOf("ls_1", "ls_2"),
                activeDates7d = listOf("2026-12-19", "2026-12-20", "2026-12-21", "2026-12-22", "2026-12-23"),
                lastActiveAt = "2026-12-23T08:00:00Z",
                courses = listOf(
                    CloudCourseOverviewDto(
                        courseId = "cr_acgu4s58pdeq",
                        startedLessons = 3,
                        completedLessons = 2,
                        lastLessonId = "ls_3",
                    ),
                ),
                preferences = CloudLearningPreferencesDto(
                    primaryGoal = "textbook",
                    pinnedCourseId = "cr_acgu4s58pdeq",
                    dailyGoalType = "lessons",
                    dailyGoalTarget = 2,
                    onboardingCompleted = true,
                ),
                reviewSummary = CloudReviewSummaryDto(dueCount = 4),
            ),
            discovered = discovered,
        )
        val model = LearnerHomeModel(repos, Clock { nowMs }, TimeZone.UTC)
        val state = model.state.first { it.loaded }
        assertEquals(5, state.activeDaysCount)
        assertTrue(state.dailyGoalMet)
        assertEquals(true, state.hero?.inProgressLesson)
        assertEquals("ls_3", state.hero?.targetLessonId)
        assertFalse(state.hero?.returningAfter7Days ?: true)
    }

    @Test
    fun `nina未完成引导且零学习记录时onboardingCompleted为false且不误绑主修课`() = runTest {
        val discovered = listOf(
            DiscoveredCourseDetail(
                courseId = "cr_work",
                packId = "pack-w",
                title = LocalizedText.of(Langs.ZH to "职场微课"),
                level = 1,
                contentVersion = "0.1.0",
                version = 1000,
                tags = listOf("scenario:workplace", "purpose:micro"),
            ),
        )
        val repos = buildRepos(
            session = Session(userId = "u-nina", displayName = "Nina", accessToken = "tok"),
            overview = CloudLearningOverviewDto(
                totalCompletedLessons = 0,
                preferences = CloudLearningPreferencesDto(onboardingCompleted = false),
            ),
            discovered = discovered,
        )
        val model = LearnerHomeModel(repos, Clock { nowMs }, TimeZone.UTC)
        val state = model.state.first { it.loaded }
        assertFalse(state.onboardingCompleted)
        assertNull(state.hero)
    }

    @Test
    fun `云端多课程目录渲染首页时不触发全量课程大纲课包下载`() = runTest {
        val lessons = listOf(
            com.echinese.core.model.learn.LearnCatalogLessonSummary(
                lessonId = "ls_1",
                title = mapOf("zh-Hans" to "第 1 课 · 你好"),
                order = 1,
            ),
            com.echinese.core.model.learn.LearnCatalogLessonSummary(
                lessonId = "ls_2",
                title = mapOf("zh-Hans" to "第 2 课 · 谢谢"),
                order = 2,
            ),
        )
        val discovered = (1..11).map { idx ->
            DiscoveredCourseDetail(
                courseId = "cr_cloud_$idx",
                packId = "pack-$idx",
                title = LocalizedText.of(Langs.ZH to "HSK 1 · 课程 $idx"),
                level = 1,
                contentVersion = "0.1.0",
                version = 1000,
                lessonCount = 2,
                lessons = lessons,
            )
        }
        var outlineCalls = 0
        val baseRepos = buildRepos(
            session = Session(userId = "u-fast", displayName = "Fast", accessToken = "tok"),
            overview = CloudLearningOverviewDto(
                totalCompletedLessons = 1,
                completedLessonIds = listOf("ls_1"),
                courses = listOf(
                    CloudCourseOverviewDto(
                        courseId = "cr_cloud_1",
                        startedLessons = 1,
                        completedLessons = 1,
                        lastLessonId = "ls_1",
                    ),
                ),
                preferences = CloudLearningPreferencesDto(
                    primaryGoal = "textbook",
                    pinnedCourseId = "cr_cloud_1",
                    onboardingCompleted = true,
                ),
            ),
            discovered = discovered,
        )
        val guardedCourses = object : com.echinese.core.data.api.CourseRepository by baseRepos.courses {
            override suspend fun outline(courseId: String): com.echinese.core.model.course.CourseOutline {
                outlineCalls++
                return baseRepos.courses.outline(courseId)
            }
        }
        val repos = baseRepos.copy(courses = guardedCourses)
        val model = LearnerHomeModel(repos, Clock { nowMs }, TimeZone.UTC)
        val state = model.state.first { it.loaded }
        assertEquals(0, outlineCalls, "云端目录已含课时摘要时首页应零次拉取完整课包大纲")
        assertEquals("ls_2", state.hero?.targetLessonId)
        assertEquals(2, state.hero?.lessonPills?.size)
    }
}
