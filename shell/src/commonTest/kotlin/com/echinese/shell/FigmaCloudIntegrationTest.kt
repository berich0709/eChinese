package com.echinese.shell

import com.echinese.core.data.api.ApiConfig
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudLearningOverviewDto
import com.echinese.core.data.learning.CloudLearningPreferencesDto
import com.echinese.core.data.learning.NoopCloudLearningApi
import com.echinese.core.data.learning.UpdateCloudPreferencesRequestDto
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.account.Session
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FigmaCloudIntegrationTest {

    @Test
    fun `插件自声明契约与四栏十主题默认配置完整生效`() = withGraph(AppGraph(fakePlatform())) { graph ->
        assertEquals(listOf("learn", "courses", "exam", "me"), AppConfig().tabs)
        assertEquals(10, AppConfig().skins.size)
        assertEquals(12, Skins.all.size)

        val screensByRoute = Plugins.screens(graph).associateBy { it.route }
        assertEquals(ScreenShellMode.Browse, screensByRoute.getValue(Route.CourseRoute::class).shellMode)
        assertEquals("courses", screensByRoute.getValue(Route.CourseRoute::class).ownerTab)

        assertEquals(ScreenShellMode.Browse, screensByRoute.getValue(Route.ExamDetailRoute::class).shellMode)
        assertEquals("exam", screensByRoute.getValue(Route.ExamDetailRoute::class).ownerTab)

        assertEquals(ScreenShellMode.Browse, screensByRoute.getValue(Route.MistakesRoute::class).shellMode)
        assertEquals("me", screensByRoute.getValue(Route.MistakesRoute::class).ownerTab)

        assertEquals(ScreenShellMode.Browse, screensByRoute.getValue(Route.VocabBookRoute::class).shellMode)
        assertEquals("me", screensByRoute.getValue(Route.VocabBookRoute::class).ownerTab)

        assertEquals(ScreenShellMode.Browse, screensByRoute.getValue(Route.ThemeStoreRoute::class).shellMode)
        assertEquals("me", screensByRoute.getValue(Route.ThemeStoreRoute::class).ownerTab)

        assertEquals(ScreenShellMode.Browse, screensByRoute.getValue(Route.NotificationsRoute::class).shellMode)
        assertEquals(ScreenShellMode.Browse, screensByRoute.getValue(Route.GlobalSearchRoute::class).shellMode)

        assertEquals(ScreenShellMode.Reading, screensByRoute.getValue(Route.StaticPageRoute::class).shellMode)
        assertEquals(ScreenShellMode.Onboarding, screensByRoute.getValue(Route.OnboardingRoute::class).shellMode)

        assertEquals(ScreenShellMode.Immersive, screensByRoute.getValue(Route.SpeakingHubRoute::class).shellMode)
        assertEquals(ScreenShellMode.Immersive, screensByRoute.getValue(Route.MicroReviewRoute::class).shellMode)
        assertEquals(ScreenShellMode.Immersive, screensByRoute.getValue(Route.OnlineExamRoute::class).shellMode)
        assertEquals(ScreenShellMode.Immersive, screensByRoute.getValue(Route.AttemptReviewRoute::class).shellMode)
    }

    @Test
    fun `登录后安全回填云端扩展偏好并在本地变更时静默同步PUT偏好`() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val graph = AppGraph(
            services = fakePlatform(),
            scope = backgroundScope,
            mode = DataSourceMode.Mock,
            ioDispatcher = dispatcher,
        )
        val fakeCloud = FakeCloudLearningApi(
            overviewResponse = CloudLearningOverviewDto(
                preferences = CloudLearningPreferencesDto(
                    primaryGoal = "exam",
                    pinnedCourseId = "cr_u7tavy3vy2xm",
                    themeId = "tangerine-pop",
                    colorMode = "dark",
                    targetExamDate = "2027-05-15",
                    starredEntryIds = listOf("w-101", "w-102"),
                    notificationsReadAt = "2026-12-20T08:00:00Z",
                ),
                activeMistakeCount = 4,
                savedVocabCount = 12,
            ),
        )
        val bridge = AppGraphCloudBridge(
            apiConfig = ApiConfig(baseUrl = ""),
            db = null,
            account = graph.repos.account,
            localOwner = { "u-test" },
            clock = graph.platform.clock,
            ioDispatcher = dispatcher,
            cloudLearningOverride = fakeCloud,
        )
        try {
            assertNotNull(bridge.cloudLearning)
            bridge.start(backgroundScope, graph.repos.study, graph.repos.settings)
            runCurrent()
            advanceUntilIdle()

            graph.repos.account.signIn(Session(userId = "u-test", displayName = "Rina", accessToken = "jwt.tok"))
            runCurrent()
            advanceUntilIdle()

            assertEquals("u-test", graph.repos.account.session.value?.userId)
            assertEquals(1, fakeCloud.overviewCalls, "登录后应拉取 1 次 overview")
            val hydrated = graph.repos.settings.settings.value
            assertEquals("cr_u7tavy3vy2xm", hydrated.pinnedCourseId)
            assertEquals("tangerine-pop", hydrated.skinId)
            assertEquals("dark", hydrated.darkMode)
            assertEquals("2027-05-15", hydrated.targetExamDate)
            assertTrue("w-101" in hydrated.starredVocabIds && "w-102" in hydrated.starredVocabIds)
            assertEquals("2026-12-20T08:00:00Z", hydrated.notificationsReadAt)
            assertEquals(0, fakeCloud.updatedRequests.size, "回填自身不应反向触发 PUT /v1/learning/preferences")

            // 用户本地修改主题、目标考期、收藏生词与 explainFollowUi = true
            graph.repos.settings.update { cur ->
                cur.copy(
                    skinId = "matcha-soda",
                    darkMode = "light",
                    targetExamDate = "2027-08-01",
                    starredVocabIds = cur.starredVocabIds + "w-205",
                    explainFollowUi = true,
                    notificationsReadAt = "2026-12-23T10:00:00Z",
                )
            }
            runCurrent()

            assertEquals(1, fakeCloud.updatedRequests.size)
            val req = fakeCloud.updatedRequests.single()
            assertEquals("matcha-soda", req.themeId)
            assertEquals("light", req.colorMode)
            assertEquals("2027-08-01", req.targetExamDate)
            assertEquals(listOf("w-101", "w-102", "w-205"), req.starredEntryIds)
            assertEquals("2026-12-23T10:00:00Z", req.notificationsReadAt)
            assertNull(req.explanationLocale)
            assertTrue(req.clearExplanationLocale)
        } finally {
            bridge.close()
            graph.close()
        }
    }

    private class FakeCloudLearningApi(
        private val overviewResponse: CloudLearningOverviewDto,
    ) : CloudLearningApi by NoopCloudLearningApi {
        var overviewCalls = 0
        val updatedRequests = mutableListOf<UpdateCloudPreferencesRequestDto>()

        override suspend fun overview(): CloudLearningOverviewDto {
            overviewCalls += 1
            return overviewResponse
        }

        override suspend fun updatePreferences(request: UpdateCloudPreferencesRequestDto): CloudLearningPreferencesDto {
            updatedRequests += request
            return overviewResponse.preferences
        }
    }
}
