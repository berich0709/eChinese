package com.echinese.feature.practice.speaking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.echinese.core.data.learning.CloudSpeakingScenarioDto
import com.echinese.core.data.learning.CloudSpeakingTurnDto
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.AudioPlayer
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Figma `M-W2-P2a / M-P2` 2 分钟 AI 情景开口沉浸式练习页（[Route.SpeakingHubRoute]）：
 * 优先从 `GET /v1/learning/speaking/scenarios` 加载情景分类与回合，
 * 提交回复调用 `POST /v1/learning/ai/speaking-turn` 返回真实 `coachFeedback` 与目标词命中高亮（离线无缝回退内置情景）。
 */
class SpeakingHubEntry(
    private val repos: Repositories,
    private val audio: AudioPlayer? = null,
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
            initialValue = fallbackSpeakingScenarios(s),
            key1 = repos,
            key2 = explainLang,
        ) {
            value = loadSpeakingScenarios(repos, explainLang, s)
        }
        SpeakingHubScreen(
            repos = repos,
            scenarios = scenarios,
            initialScenarioId = r.scenarioId,
            onBack = nav::back,
        )
    }
}

@Composable
private fun SpeakingHubScreen(
    repos: Repositories,
    scenarios: List<CloudSpeakingScenarioDto>,
    initialScenarioId: String,
    onBack: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val explainLang = LocalExplainLang.current
    val scope = rememberCoroutineScope()

    var categoryFilter by rememberSaveable { mutableStateOf("all") }
    val visibleScenarios = remember(scenarios, categoryFilter) {
        if (categoryFilter == "all") scenarios
        else scenarios.filter { it.category.equals(categoryFilter, ignoreCase = true) }.ifEmpty { scenarios }
    }
    var selectedId by rememberSaveable(initialScenarioId) { mutableStateOf(initialScenarioId) }
    val activeScenario = remember(visibleScenarios, selectedId) {
        visibleScenarios.firstOrNull { it.id == selectedId || (it.id.contains(selectedId, ignoreCase = true) && selectedId.isNotBlank()) }
            ?: visibleScenarios.first()
    }

    var showPinyin by rememberSaveable { mutableStateOf(true) }
    var showTrans by rememberSaveable { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(false) }
    var typingMode by rememberSaveable { mutableStateOf(false) }
    var typedInput by rememberSaveable { mutableStateOf("") }

    var turnIndex by remember { mutableIntStateOf(0) }
    var currentTurn by remember { mutableStateOf<CloudSpeakingTurnDto?>(activeScenario.turns.firstOrNull()) }
    var bubbles by remember { mutableStateOf<List<SpeakingBubbleUi>>(emptyList()) }
    var hitWords by remember { mutableStateOf<Set<String>>(emptySet()) }
    var coachFeedback by remember { mutableStateOf("") }
    var isFinished by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }

    fun resetToScenario(sc: CloudSpeakingScenarioDto) {
        val first = sc.turns.firstOrNull()
        turnIndex = 0
        currentTurn = first
        bubbles = if (first != null) {
            listOf(SpeakingBubbleUi(fromAi = true, pinyin = first.aiPinyin, hanzi = first.aiHanzi, translation = first.aiTranslation))
        } else {
            emptyList()
        }
        hitWords = emptySet()
        coachFeedback = ""
        isFinished = first == null
        showHint = false
        typedInput = ""
    }

    LaunchedEffect(activeScenario.id, activeScenario.turns.firstOrNull()?.aiHanzi) {
        resetToScenario(activeScenario)
    }

    fun submitUserReply(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || submitting || isFinished) return
        val step = turnIndex
        submitting = true
        typedInput = ""
        showHint = false
        bubbles = bubbles + SpeakingBubbleUi(fromAi = false, pinyin = "", hanzi = trimmed)
        scope.launch {
            val outcome = evaluateSpeakingTurn(
                repos = repos,
                scenario = activeScenario,
                turnIndex = step,
                userText = trimmed,
                explainLang = explainLang,
            )
            hitWords = hitWords + outcome.hitTargetWords
            if (outcome.coachFeedback.isNotBlank()) coachFeedback = outcome.coachFeedback
            val next = outcome.nextTurn
            if (next != null && !outcome.finished) {
                bubbles = bubbles + SpeakingBubbleUi(
                    fromAi = true,
                    pinyin = next.aiPinyin,
                    hanzi = next.aiHanzi,
                    translation = next.aiTranslation,
                )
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
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(c.card).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            LearnerBackLink(text = str("learner.speaking.back"), onClick = onBack)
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
            }
        }

        LazyColumn(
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
                    onSelectScenario = { selectedId = it },
                    hitWords = hitWords,
                )
            }

            itemsIndexed(bubbles, key = { idx, _ -> "bubble-$idx" }) { _, bubble ->
                SpeakingChatBubbleRow(
                    bubble = bubble,
                    showPinyin = showPinyin,
                    showTrans = showTrans,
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
                    LearnerCalloutBar(
                        text = str("learner.speaking.done_banner"),
                        tone = LearnerCalloutTone.Success,
                        trailing = {
                            LearnerPillCta(
                                text = str("learner.speaking.restart"),
                                style = LearnerPillStyle.Soft,
                                onClick = { resetToScenario(activeScenario) },
                            )
                        },
                    )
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
                submitting = submitting,
                onSubmit = ::submitUserReply,
            )
        }
    }
}
