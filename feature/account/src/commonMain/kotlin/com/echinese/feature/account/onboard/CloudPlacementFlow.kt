package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.data.ai.CloudAiResult
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.net.ApiAuth
import com.echinese.core.data.placement.CloudPlacementApi
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.launch

@Composable
internal fun CloudPlacementFlowContent(
    repos: Repositories,
    cloudApi: CloudPlacementApi,
    audio: AudioPlayer?,
    clock: Clock,
    nav: Navigator,
) {
    val session by repos.account.session.collectAsState()
    val settings by repos.settings.settings.collectAsState()
    val audioState = audio?.state?.collectAsState()?.value ?: AudioState.Idle
    val scope = rememberCoroutineScope()
    val s = LocalStrings.current
    val c = LocalTokens.current.colors
    val signedIn = session != null && session?.guest == false

    var reloadSeq by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf(CloudPlacementFlowState()) }
    var questionStartMs by remember { mutableLongStateOf(clock.nowMs()) }
    var aiDiagnosis by remember { mutableStateOf<PlacementAiDiagnosisUiState>(PlacementAiDiagnosisUiState.Hidden) }

    DisposableEffect(audio) {
        onDispose { audio?.stop() }
    }

    LaunchedEffect(cloudApi, reloadSeq) {
        state = state.copy(phase = CloudPlacementPhase.Loading, submitError = false)
        when (val res = cloudApi.activePackage(subject = "zh", session = session)) {
            is CloudAiResult.Success -> {
                state = state.copy(
                    phase = CloudPlacementPhase.Background,
                    pkg = res.value,
                    questionIndex = 0,
                    selectedOptionId = null,
                    stage1Answers = emptyList(),
                    stage2Answers = emptyList(),
                    routedBranch = null,
                    scoreResult = null,
                    clientAttemptId = generatePlacementUuid(),
                )
            }
            is CloudAiResult.Failure -> {
                state = state.copy(phase = CloudPlacementPhase.Error)
            }
        }
    }

    LaunchedEffect(state.phase, state.questionIndex) {
        audio?.stop()
        questionStartMs = clock.nowMs()
    }

    LaunchedEffect(state.scoreResult?.attemptId, session?.userId) {
        val score = state.scoreResult ?: return@LaunchedEffect
        val authed = session?.takeIf { ApiAuth.bearerToken(it) != null }
        val summary = scoreToAttemptSummary(score)
        if (authed != null && summary != null) {
            aiDiagnosis = PlacementAiDiagnosisUiState.Available(summary)
        } else {
            aiDiagnosis = PlacementAiDiagnosisUiState.Hidden
        }
    }

    val exitToHome: () -> Unit = {
        audio?.stop()
        nav.replaceAll(LEARN_TAB, emptyList())
    }

    InterceptBack {
        if (state.phase == CloudPlacementPhase.Result) {
            exitToHome()
        } else if (! nav.backOrNull()) {
            exitToHome()
        }
    }

    val pkg = state.pkg
    when (state.phase) {
        CloudPlacementPhase.Loading -> PlacementCenterStatus(text = s["learner.placement.loading"])
        CloudPlacementPhase.Routing -> PlacementCenterStatus(text = s["learner.placement.routing"])
        CloudPlacementPhase.Scoring -> PlacementCenterStatus(text = s["learner.placement.scoring"])
        CloudPlacementPhase.Error -> Box(
            modifier = Modifier.fillMaxSize().background(c.bg).padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            LearnerSurfaceCard(gap = 12.dp) {
                EText(text = s["learner.placement.error_title"], style = TextStyles.H2.copy(fontWeight = FontWeight.Bold), color = c.ink)
                EText(text = s["learner.placement.error_body"], style = TextStyles.Small, color = c.ink2)
                RowActions(
                    retryText = s["learner.placement.retry"],
                    skipText = s["learner.placement.skip_home"],
                    onRetry = { reloadSeq += 1 },
                    onSkip = exitToHome,
                )
            }
        }
        CloudPlacementPhase.Background -> CloudPlacementBackgroundStep(
            selectedBackground = state.background,
            onSelectBackground = { bg -> state = state.copy(background = bg) },
            onStart = {
                state = state.copy(
                    phase = CloudPlacementPhase.Stage1,
                    questionIndex = 0,
                    selectedOptionId = null,
                    stage1Answers = emptyList(),
                    stage2Answers = emptyList(),
                )
            },
            onSkipHome = exitToHome,
            onBack = { nav.back() },
        )
        CloudPlacementPhase.Stage1, CloudPlacementPhase.Stage2 -> {
            if (pkg == null) return
            val stage1List = remember(pkg) { flattenPlacementPart(pkg, pkg.routingPart, cloudApi) }
            val stage2List = remember(pkg, state.routedBranch) {
                flattenPlacementPart(pkg, resolveBranchPart(pkg, state.routedBranch), cloudApi)
            }
            val activeList = if (state.phase == CloudPlacementPhase.Stage1) stage1List else stage2List
            val currentItem = activeList.getOrNull(state.questionIndex) ?: return
            val totalEst = (stage1List.size + stage2List.size).coerceAtLeast(1)
            val displayNum = if (state.phase == CloudPlacementPhase.Stage1) {
                state.questionIndex + 1
            } else {
                stage1List.size + state.questionIndex + 1
            }
            val badge = if (state.phase == CloudPlacementPhase.Stage1) {
                s.format("learner.placement.stage1_badge", state.questionIndex + 1, stage1List.size.coerceAtLeast(1))
            } else {
                s.format("learner.placement.stage2_badge", displayNum, totalEst)
            }
            val isPlayingThis = (audioState as? AudioState.Playing)?.url == currentItem.audioUrl ||
                (audioState as? AudioState.Loading)?.url == currentItem.audioUrl

            val triggerRoute: (List<com.echinese.core.data.placement.CloudPlacementAnswerInputDto>) -> Unit = { s1 ->
                scope.launch {
                    state = state.copy(phase = CloudPlacementPhase.Routing, stage1Answers = s1, submitError = false)
                    val branch = submitCloudRoute(cloudApi, pkg, state.background, s1, session)
                    if (branch != null) {
                        state = state.copy(
                            phase = CloudPlacementPhase.Stage2,
                            routedBranch = branch,
                            questionIndex = 0,
                            selectedOptionId = null,
                        )
                    } else {
                        state = state.copy(phase = CloudPlacementPhase.Stage1, submitError = true, failedRouteSubmit = true)
                    }
                }
            }

            val triggerScore: (List<com.echinese.core.data.placement.CloudPlacementAnswerInputDto>) -> Unit = { s2 ->
                scope.launch {
                    val branch = state.routedBranch ?: "mid"
                    state = state.copy(phase = CloudPlacementPhase.Scoring, stage2Answers = s2, submitError = false)
                    val scored = submitCloudScore(
                        api = cloudApi,
                        claimStore = repos.pendingPlacementClaim,
                        pkg = pkg,
                        clientAttemptId = state.clientAttemptId,
                        background = state.background,
                        routedBranch = branch,
                        allAnswers = state.stage1Answers + s2,
                        locale = settings.explainLang.ifBlank { settings.uiLang },
                        session = session,
                        nowMs = clock.nowMs(),
                    )
                    if (scored != null) {
                        val recCourseId = scored.recommendedCourses.firstOrNull()?.courseId
                        if (!recCourseId.isNullOrBlank()) {
                            runCatching {
                                repos.settings.update { cur ->
                                    cur.copy(currentCourseId = recCourseId, pinnedCourseId = cur.pinnedCourseId ?: recCourseId)
                                }
                            }
                        }
                        state = state.copy(phase = CloudPlacementPhase.Result, scoreResult = scored)
                    } else {
                        state = state.copy(phase = CloudPlacementPhase.Stage2, submitError = true, failedRouteSubmit = false)
                    }
                }
            }

            val advance: (Boolean) -> Unit = { skipped ->
                val dur = (clock.nowMs() - questionStartMs).toInt().coerceAtLeast(0)
                val dto = buildChoiceAnswerDto(currentItem.question.id, state.selectedOptionId, skipped, dur)
                if (state.phase == CloudPlacementPhase.Stage1) {
                    val nextS1 = state.stage1Answers.filterNot { it.questionId == dto.questionId } + dto
                    if (state.questionIndex + 1 < stage1List.size) {
                        state = state.copy(stage1Answers = nextS1, questionIndex = state.questionIndex + 1, selectedOptionId = null)
                    } else {
                        triggerRoute(nextS1)
                    }
                } else {
                    val nextS2 = state.stage2Answers.filterNot { it.questionId == dto.questionId } + dto
                    if (state.questionIndex + 1 < stage2List.size) {
                        state = state.copy(stage2Answers = nextS2, questionIndex = state.questionIndex + 1, selectedOptionId = null)
                    } else {
                        triggerScore(nextS2)
                    }
                }
            }

            CloudPlacementQuestionStep(
                item = currentItem,
                badgeText = badge,
                progressFraction = displayNum.toFloat() / totalEst.toFloat(),
                selectedOptionId = state.selectedOptionId,
                isFinalQuestion = state.phase == CloudPlacementPhase.Stage2 && state.questionIndex + 1 == stage2List.size,
                audioPlaying = isPlayingThis,
                submitError = state.submitError,
                onToggleAudio = {
                    val url = currentItem.audioUrl ?: return@CloudPlacementQuestionStep
                    if (isPlayingThis) audio?.stop() else audio?.play(MediaRef(url = url))
                },
                onSelectOption = { optId -> state = state.copy(selectedOptionId = optId, submitError = false) },
                onSkipQuestion = { advance(true) },
                onNextQuestion = { advance(false) },
                onRetrySubmit = {
                    if (state.failedRouteSubmit) triggerRoute(state.stage1Answers) else triggerScore(state.stage2Answers)
                },
                onBack = exitToHome,
            )
        }
        CloudPlacementPhase.Result -> {
            val score = state.scoreResult ?: return
            CloudPlacementResultView(
                score = score,
                signedIn = signedIn,
                aiDiagnosis = aiDiagnosis,
                onGenerateDiagnosis = {
                    val authed = session?.takeIf { ApiAuth.bearerToken(it) != null } ?: return@CloudPlacementResultView
                    val cur = aiDiagnosis
                    val att = when (cur) {
                        is PlacementAiDiagnosisUiState.Available -> cur.attempt
                        is PlacementAiDiagnosisUiState.Failed -> cur.attempt
                        else -> return@CloudPlacementResultView
                    }
                    scope.launch {
                        aiDiagnosis = PlacementAiDiagnosisUiState.Loading(att)
                        aiDiagnosis = when (val res = cloudApi.diagnose(authed, att.id, settings.explainLang, cur is PlacementAiDiagnosisUiState.Failed)) {
                            is CloudAiResult.Success -> PlacementAiDiagnosisUiState.Ready(att, res.value)
                            is CloudAiResult.Failure -> PlacementAiDiagnosisUiState.Failed(att, res.error.kind)
                        }
                    }
                },
                onOpenCourse = { courseId ->
                    scope.launch {
                        runCatching { repos.settings.update { it.copy(currentCourseId = courseId, pinnedCourseId = courseId) } }
                        nav.replaceAll(LEARN_TAB, listOf(Route.CourseRoute(courseId)))
                    }
                },
                onOpenLesson = { courseId, lessonId ->
                    nav.replaceAll(LEARN_TAB, listOf(Route.LessonRoute(courseId, PlayIds.NODE, PlayIds.lesson(lessonId))))
                },
                onRequireLogin = { nav.go(Route.LoginRoute("register_first")) },
                onRetake = { reloadSeq += 1 },
                onFinishHome = exitToHome,
            )
        }
    }
}

@Composable
private fun PlacementCenterStatus(text: String) {
    val c = LocalTokens.current.colors
    Box(Modifier.fillMaxSize().background(c.bg).padding(24.dp), contentAlignment = Alignment.Center) {
        EText(text = text, style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold), color = c.ink2, align = TextAlign.Center)
    }
}

@Composable
private fun RowActions(retryText: String, skipText: String, onRetry: () -> Unit, onSkip: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LearnerPillCta(text = retryText, style = LearnerPillStyle.Solid, fullWidth = true, onClick = onRetry)
        LearnerPillCta(text = skipText, style = LearnerPillStyle.Outline, fullWidth = true, onClick = onSkip)
    }
}

private fun Navigator.backOrNull(): Boolean {
    back()
    return true
}
