package com.echinese.feature.practice.speaking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.learning.CloudSpeakingTurnDto
import com.echinese.core.data.learning.FinishSpeakingSessionResponseDto
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Web `#/speaking` 2 分钟真 AI 情景开口微对话练习页（[Route.SpeakingHubRoute]）：
 * - 公开加载 `/v1/learning/speaking/scenarios` 与单情景详情（含文化护栏标签 `清真友好 / 东南亚贴合`）；
 * - 已登录且验真账号直连 `POST /v1/learning/speaking/sessions` → `.../turns` → `.../finish` 多轮会话，
 *   游客或未验真账号无感降级为真实情景引导跟读，支持 TTS 朗读（1.0× / 0.8×）与本机麦克风试读回放。
 */
class SpeakingHubEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer? = null,
    private val recorder: Recorder? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.SpeakingHubRoute::class
    override val fullScreen: Boolean = true
    override val shellMode: ScreenShellMode = ScreenShellMode.Immersive
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.SpeakingHubRoute
        val s = LocalStrings.current
        val explainLang = LocalExplainLang.current
        InterceptBack { nav.back() }
        val scenarios by produceState(
            initialValue = emptyList<SpeakingScenarioCardUi>(),
            key1 = repos,
            key2 = explainLang,
        ) {
            value = loadSpeakingScenarioCards(repos, explainLang, s)
        }
        if (scenarios.isNotEmpty()) {
            SpeakingHubScreen(
                repos = repos,
                scenarios = scenarios,
                initialScenarioId = r.scenarioId,
                audio = audio,
                recorder = recorder,
                nav = nav,
            )
        } else {
            val c = LocalTokens.current.colors
            Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(c.card).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LearnerBackLink(text = str("learner.speaking.back"), onClick = nav::back)
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    EText(text = str("learner.speaking.loading"), style = TextStyles.Small, color = c.muted)
                }
            }
        }
    }
}

@Composable
private fun SpeakingHubScreen(
    repos: Repositories,
    scenarios: List<SpeakingScenarioCardUi>,
    initialScenarioId: String,
    audio: AudioPlayer?,
    recorder: Recorder?,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val session by repos.account.session.collectAsState()
    val signedIn = session != null && session?.guest == false
    val scope = rememberCoroutineScope()

    var categoryFilter by rememberSaveable { mutableStateOf("all") }
    val visibleScenarios = remember(scenarios, categoryFilter) {
        if (categoryFilter == "all") scenarios
        else scenarios.filter { it.category.equals(categoryFilter, ignoreCase = true) }.ifEmpty { scenarios }
    }
    var selectedSlug by rememberSaveable(initialScenarioId) { mutableStateOf(initialScenarioId) }
    val activeScenario = remember(visibleScenarios, selectedSlug) {
        visibleScenarios.firstOrNull {
            it.slug == selectedSlug || (selectedSlug.isNotBlank() && it.slug.contains(selectedSlug, ignoreCase = true))
        } ?: visibleScenarios.first()
    }

    var showPinyin by rememberSaveable { mutableStateOf(true) }
    var showTrans by rememberSaveable { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(false) }
    var typingMode by rememberSaveable { mutableStateOf(false) }
    var typedInput by rememberSaveable { mutableStateOf("") }

    var liveSessionId by remember { mutableStateOf<String?>(null) }
    var turnIndex by remember { mutableIntStateOf(0) }
    var currentTurn by remember { mutableStateOf<CloudSpeakingTurnDto?>(activeScenario.turns.firstOrNull()) }
    var bubbles by remember { mutableStateOf<List<SpeakingBubbleUi>>(emptyList()) }
    var usedReplies by remember { mutableStateOf<Set<String>>(emptySet()) }
    var hitWords by remember { mutableStateOf<Set<String>>(emptySet()) }
    var coachFeedback by remember { mutableStateOf("") }
    var isFinished by remember { mutableStateOf(false) }
    var finishReport by remember { mutableStateOf<FinishSpeakingSessionResponseDto?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var lastRecordedUri by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(bubbles.size, coachFeedback, isFinished) {
        val last = listState.layoutInfo.totalItemsCount - 1
        if (last >= 0 && bubbles.size > 1) listState.animateScrollToItem(last)
    }

    suspend fun resetAndStart(sc: SpeakingScenarioCardUi) {
        val first = sc.turns.firstOrNull()
        turnIndex = 0
        currentTurn = first
        bubbles = if (first != null) {
            listOf(SpeakingBubbleUi(fromAi = true, pinyin = first.aiPinyin, hanzi = first.aiHanzi, translation = first.aiTranslation, turnIndex = 0))
        } else {
            emptyList()
        }
        usedReplies = emptySet()
        hitWords = emptySet()
        coachFeedback = ""
        isFinished = first == null
        finishReport = null
        showHint = false
        typedInput = ""
        liveSessionId = if (signedIn && sc.fromV2) tryStartLiveSpeakingSession(repos, sc.slug, explainLang) else null
    }

    LaunchedEffect(activeScenario.slug, signedIn) {
        resetAndStart(activeScenario)
    }

    fun sendReply(text: String, chipIdx: Int?) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || submitting || isFinished) return
        val step = turnIndex
        submitting = true
        typedInput = ""
        showHint = false
        val prevUsed = usedReplies
        usedReplies = usedReplies + trimmed
        bubbles = bubbles + SpeakingBubbleUi(fromAi = false, pinyin = "", hanzi = trimmed, turnIndex = step + 1)
        scope.launch {
            val outcome = submitSpeakingReply(
                repos = repos,
                sessionId = liveSessionId,
                scenario = activeScenario,
                turnIndex = step,
                userText = trimmed,
                chipIndex = chipIdx,
                usedReplies = prevUsed,
            )
            hitWords = hitWords + outcome.hitWordLabels
            if (outcome.coachFeedback.isNotBlank()) coachFeedback = outcome.coachFeedback
            if (outcome.finishReport != null) finishReport = outcome.finishReport
            val next = outcome.nextTurn
            if (next != null) {
                bubbles = bubbles + SpeakingBubbleUi(
                    fromAi = true,
                    pinyin = next.aiPinyin,
                    hanzi = next.aiHanzi,
                    translation = next.aiTranslation,
                    turnIndex = step + 1,
                )
            }
            if (!outcome.finished && next != null) {
                currentTurn = next
                turnIndex = step + 1
            } else {
                isFinished = true
                currentTurn = null
            }
            submitting = false
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(c.card).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LearnerBackLink(text = str("learner.speaking.back"), onClick = nav::back)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LearnerFilterPill(
                    text = str(if (showPinyin) "learner.speaking.pinyin_on" else "learner.speaking.pinyin_off"),
                    active = showPinyin,
                    small = true,
                    softActive = true,
                    onClick = { showPinyin = !showPinyin },
                )
                LearnerFilterPill(
                    text = str("learner.speaking.trans_toggle"),
                    active = showTrans,
                    small = true,
                    softActive = true,
                    onClick = { showTrans = !showTrans },
                )
                if (liveSessionId != null && !isFinished && turnIndex >= 1) {
                    LearnerPillCta(
                        text = str("learner.speaking.finish_btn"),
                        style = LearnerPillStyle.Soft,
                        onClick = {
                            val sid = liveSessionId ?: return@LearnerPillCta
                            scope.launch {
                                finishReport = safeSpeakingCall { repos.cloudLearning?.finishSpeakingSession(sid) }
                                isFinished = true
                            }
                        },
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "scenario_header") {
                SpeakingScenarioHeader(
                    categoryFilter = categoryFilter,
                    onCategoryChange = { categoryFilter = it },
                    visibleScenarios = visibleScenarios,
                    activeScenario = activeScenario,
                    liveSessionActive = liveSessionId != null,
                    onSelectScenario = { selectedSlug = it },
                    hitWords = hitWords,
                )
            }

            if (activeScenario.fromV2 && liveSessionId == null) {
                item(key = "guided_notice") {
                    LearnerCalloutBar(text = str("learner.speaking.guided_hint"), tone = LearnerCalloutTone.Info)
                }
            }

            itemsIndexed(bubbles, key = { idx, _ -> "bubble-$idx" }) { _, bubble ->
                SpeakingChatBubbleRow(
                    bubble = bubble,
                    showPinyin = showPinyin,
                    showTrans = showTrans,
                    onPlayNormal = if (audio != null && bubble.hanzi.isNotBlank()) {
                        { audio.play(MediaRef("tts:${bubble.hanzi}"), speed = 1.0f) }
                    } else null,
                    onPlaySlow = if (audio != null && bubble.hanzi.isNotBlank()) {
                        { audio.play(MediaRef("tts:${bubble.hanzi}"), speed = 0.78f) }
                    } else null,
                )
            }

            if (coachFeedback.isNotBlank()) {
                item(key = "coach_feedback") {
                    LearnerCalloutBar(
                        text = "${str("learner.speaking.coach_title")}: $coachFeedback",
                        tone = LearnerCalloutTone.Info,
                    )
                }
            }

            if (submitting) {
                item(key = "submitting") {
                    EText(text = str("learner.speaking.sending"), style = TextStyles.Small, color = c.muted)
                }
            }

            if (isFinished) {
                item(key = "done") {
                    LearnerSurfaceCard(gap = 10.dp) {
                        EText(text = str("learner.speaking.done_banner"), style = TextStyles.Body, color = c.okDark)
                        EText(
                            text = s.format("learner.speaking.hit_summary", hitWords.size, activeScenario.targetWords.size.coerceAtLeast(1)),
                            style = TextStyles.Small,
                            color = c.ink2,
                        )
                        val remedial = finishReport?.remedialLessons?.firstOrNull()
                        if (remedial != null && remedial.courseId.isNotBlank() && remedial.lessonId.isNotBlank()) {
                            val lTitle = normalizedLocalizedText(remedial.lessonTitle)[explainLang].ifBlank { remedial.lessonId }
                            LearnerPillCta(
                                text = s.format("learner.speaking.remedial_cta", lTitle),
                                style = LearnerPillStyle.Solid,
                                onClick = {
                                    nav.go(Route.LessonRoute(remedial.courseId, PlayIds.NODE, PlayIds.lesson(remedial.lessonId)))
                                },
                            )
                        }
                        LearnerPillCta(
                            text = str("learner.speaking.restart"),
                            style = LearnerPillStyle.Soft,
                            onClick = { scope.launch { resetAndStart(activeScenario) } },
                        )
                    }
                }
            }
        }

        if (!isFinished) {
            SpeakingReplyComposer(
                turn = currentTurn,
                showHint = showHint,
                onToggleHint = { showHint = !showHint },
                typingMode = typingMode,
                onToggleTypingMode = { typingMode = !typingMode },
                typedInput = typedInput,
                onTypedInputChange = { typedInput = it },
                recording = recording,
                hasRecordedClip = lastRecordedUri != null,
                onToggleRecord = if (recorder != null) {
                    {
                        scope.launch {
                            if (recording) {
                                val clip = recorder.stop()
                                recording = false
                                lastRecordedUri = clip?.localPath?.let { "file://$it" }
                            } else if (recorder.requestPermission()) {
                                recording = recorder.start()
                            }
                        }
                    }
                } else null,
                onReplayMine = if (audio != null && lastRecordedUri != null) {
                    { lastRecordedUri?.let { audio.play(MediaRef(it), speed = 1.0f) } }
                } else null,
                submitting = submitting,
                onSubmitChip = { idx, hz -> sendReply(hz, idx) },
                onSubmitText = { txt -> sendReply(txt, null) },
            )
        }
    }
}
