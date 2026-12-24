package com.echinese.feature.account.onboard

import com.echinese.core.data.ai.CloudAiDiagnosticReportDto
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.placement.CloudPlacementApi
import com.echinese.core.data.placement.CloudPlacementAttemptDetailDto
import com.echinese.core.data.placement.CloudPlacementAttemptListDto
import com.echinese.core.data.placement.CloudPlacementBranchesDto
import com.echinese.core.data.placement.CloudPlacementClaimRequestDto
import com.echinese.core.data.placement.CloudPlacementClaimResponseDto
import com.echinese.core.data.placement.CloudPlacementComponentDto
import com.echinese.core.data.placement.CloudPlacementDimensionScoreDto
import com.echinese.core.data.placement.CloudPlacementInstructionDto
import com.echinese.core.data.placement.CloudPlacementMediaBytes
import com.echinese.core.data.placement.CloudPlacementMediaRefDto
import com.echinese.core.data.placement.CloudPlacementPackageDto
import com.echinese.core.data.placement.CloudPlacementPartDto
import com.echinese.core.data.placement.CloudPlacementQuestionDto
import com.echinese.core.data.placement.CloudPlacementRecommendedCourseDto
import com.echinese.core.data.placement.CloudPlacementRouteRequestDto
import com.echinese.core.data.placement.CloudPlacementRouteResponseDto
import com.echinese.core.data.placement.CloudPlacementScoreRequestDto
import com.echinese.core.data.placement.CloudPlacementScoreResponseDto
import com.echinese.core.data.placement.CloudPlacementSectionDto
import com.echinese.core.data.placement.CloudPlacementStemDto
import com.echinese.core.data.placement.PendingPlacementClaimStore
import com.echinese.core.model.account.Session
import com.echinese.core.platform.api.Clock
import com.echinese.feature.account.login.LoginFlow
import com.echinese.feature.account.login.LoginMode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CloudPlacementFlowTest {

    @Test
    fun registerFirstReasonDefaultsToSignUpMode() {
        val account = MockAccountRepository(Clock { 1_700_000_000_000L }, null)
        val registerFirstFlow = LoginFlow(
            reason = LoginFlow.REASON_REGISTER_FIRST,
            account = account,
            providers = emptyList(),
        )
        assertEquals(LoginMode.SignUp, registerFirstFlow.state.value.mode)

        val defaultFlow = LoginFlow(
            reason = "start",
            account = account,
            providers = emptyList(),
        )
        assertEquals(LoginMode.SignIn, defaultFlow.state.value.mode)
    }

    @Test
    fun cloudPlacementRouteAndGuestScorePersistClaimAndSnapshot() = runTest {
        val q1 = CloudPlacementQuestionDto(
            id = "q_1",
            stem = CloudPlacementStemDto(
                instruction = CloudPlacementInstructionDto(
                    text = mapOf("zh-Hans" to "谢谢你的回答是？", "en" to "Reply to thanks?"),
                ),
            ),
            component = CloudPlacementComponentDto(
                id = "c_1",
                type = "choice",
                publicPayload = buildJsonObject {
                    put(
                        "options",
                        buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("id", JsonPrimitive("opt_a"))
                                    put("text", JsonPrimitive("不客气！"))
                                },
                            )
                            add(
                                buildJsonObject {
                                    put("id", JsonPrimitive("opt_b"))
                                    put(
                                        "text",
                                        buildJsonObject {
                                            put("zh-Hans", JsonPrimitive("老师"))
                                            put("en", JsonPrimitive("Teacher"))
                                        },
                                    )
                                },
                            )
                        },
                    )
                },
            ),
            mediaRefs = listOf(CloudPlacementMediaRefDto(kind = "media", id = "asset_audio_1")),
        )
        val part = CloudPlacementPartDto(
            id = "pt_1",
            sections = listOf(CloudPlacementSectionDto(id = "sec_1", dimension = "oral", questions = listOf(q1))),
        )
        val pkg = CloudPlacementPackageDto(
            configId = "plc_test",
            routingPart = part,
            branches = CloudPlacementBranchesDto(low = part, mid = part, high = part),
        )
        val fakeApi = object : CloudPlacementApi {
            override suspend fun activePackage(subject: String, session: Session?) = CloudAiResult.Success(pkg)
            override fun mediaUrl(configId: String, assetId: String) = "https://14.103.84.225/v1/learning/placement/media/$configId/$assetId"
            override suspend fun fetchMedia(configId: String, assetId: String, rangeHeader: String?): CloudAiResult<CloudPlacementMediaBytes> =
                throw UnsupportedOperationException()
            override suspend fun route(request: CloudPlacementRouteRequestDto, session: Session?) =
                CloudAiResult.Success(CloudPlacementRouteResponseDto(routedBranch = "low"))
            override suspend fun score(request: CloudPlacementScoreRequestDto, session: Session?) =
                CloudAiResult.Success(
                    CloudPlacementScoreResponseDto(
                        attemptId = null,
                        configId = request.configId,
                        routedBranch = request.routedBranch,
                        oral = CloudPlacementDimensionScoreDto(band = "L0", correctCount = 1, totalCount = 2, accuracy = 0.5),
                        literacy = CloudPlacementDimensionScoreDto(band = "HSK 1", correctCount = 2, totalCount = 2, accuracy = 1.0),
                        profileKind = "literacy_ahead",
                        recommendedCourses = listOf(
                            CloudPlacementRecommendedCourseDto(
                                courseId = "cr_acgu4s58pdeq",
                                title = mapOf("zh-Hans" to "HSK 1 · 问候与自我介绍"),
                            ),
                        ),
                        guestClaimToken = "hmac_guest_token_123",
                    ),
                )
            override suspend fun claim(session: Session?, request: CloudPlacementClaimRequestDto): CloudAiResult<CloudPlacementClaimResponseDto> =
                throw UnsupportedOperationException()
            override suspend fun attempts(session: Session?, subject: String?, cursor: String?, limit: Int): CloudAiResult<CloudPlacementAttemptListDto> =
                throw UnsupportedOperationException()
            override suspend fun attemptDetail(session: Session?, attemptId: String, locale: String?): CloudAiResult<CloudPlacementAttemptDetailDto> =
                throw UnsupportedOperationException()
            override suspend fun diagnose(session: Session?, attemptId: String, locale: String, retryFailed: Boolean): CloudAiResult<CloudAiDiagnosticReportDto> =
                throw UnsupportedOperationException()
        }

        val flattened = flattenPlacementPart(pkg, pkg.routingPart, fakeApi)
        assertEquals(1, flattened.size)
        assertEquals("https://14.103.84.225/v1/learning/placement/media/plc_test/asset_audio_1", flattened[0].audioUrl)
        assertEquals("谢谢你的回答是？", resolveQuestionPrompt(q1, "zh", "id"))
        val opts = extractChoiceOptions(q1, "zh", "id")
        assertEquals(listOf("不客气！", "老师"), opts.map { it.label })

        val ansChosen = buildChoiceAnswerDto("q_1", "opt_a", skipped = false, durationMs = 1500)
        val selectedArr = (ansChosen.response as JsonObject)["selectedOptionIds"] as JsonArray
        assertEquals("opt_a", (selectedArr[0] as JsonPrimitive).content)

        val ansSkipped = buildChoiceAnswerDto("q_2", "opt_a", skipped = true, durationMs = 800)
        assertTrue(ansSkipped.skipped)
        assertEquals(JsonNull, ansSkipped.response)

        val branch = submitCloudRoute(fakeApi, pkg, "some_study", listOf(ansChosen), session = null)
        assertEquals("low", branch)

        val claimStore = PendingPlacementClaimStore(db = null, api = fakeApi)
        val uuid = generatePlacementUuid()
        assertEquals(36, uuid.length)
        val score = submitCloudScore(
            api = fakeApi,
            claimStore = claimStore,
            pkg = pkg,
            clientAttemptId = uuid,
            background = "some_study",
            routedBranch = "low",
            allAnswers = listOf(ansChosen, ansSkipped),
            locale = "zh",
            session = null,
            nowMs = 123456L,
        )
        assertNotNull(score)
        assertEquals("hmac_guest_token_123", claimStore.load()?.claimToken)
        assertEquals("HSK 1", claimStore.loadScoreSnapshot()?.literacy?.band)
    }
}
