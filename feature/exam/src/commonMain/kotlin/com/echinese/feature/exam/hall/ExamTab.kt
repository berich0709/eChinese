package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.learner.FigmaAssetBentoTile
import com.echinese.core.designsystem.components.learner.FigmaDiscoveryCard
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerCoverArt
import com.echinese.core.designsystem.components.learner.LearnerCoverArtwork
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusXl
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Figma `M-E0` 考试大厅 Tab（`type = "exam"`）：
 * 整合云端真实在线考试、`exams_hero` 运营展位（已摸底自动折叠）、4 类用途筛选胶囊与目标考期冲刺倒计时。
 */
class ExamTab(
    private val repos: Repositories,
    private val clock: Clock = Clock { 1_766_000_000_000L },
) : TabEntry {
    override val type: String = "exam"
    override val labelKey: String = "nav.exams"

    private val lastState = MutableStateFlow(LearnerExamHallUiState())

    @Composable
    override fun Icon(selected: Boolean) {
        val c = LocalTokens.current.colors
        EIcon(EIcons.Exam, if (selected) c.brand else c.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val session by repos.account.session.collectAsState()
        val settings by repos.settings.settings.collectAsState()
        val scope = rememberCoroutineScope()
        val signedIn = session != null && session?.guest == false
        var reloadKey by remember { mutableStateOf(0) }
        val state by produceState(
            initialValue = lastState.value,
            key1 = repos,
            key2 = session?.userId,
            key3 = reloadKey,
        ) {
            loadLearnerExamHallFlow(repos, signedIn).collect { next ->
                lastState.value = next
                value = next
            }
        }
        LearnerExamHallScreen(
            state = state,
            signedIn = signedIn,
            targetExamDate = settings.targetExamDate,
            nowMs = clock.nowMs(),
            onSelectTargetDays = { plusDays ->
                scope.launch {
                    val nextIso = plusDays?.let { computeTargetExamIso(clock.nowMs(), it) }
                    repos.settings.update { it.copy(targetExamDate = nextIso) }
                }
            },
            onRetry = { reloadKey += 1 },
            nav = nav,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LearnerExamHallScreen(
    state: LearnerExamHallUiState,
    signedIn: Boolean,
    targetExamDate: String? = null,
    nowMs: Long = 1_766_000_000_000L,
    onSelectTargetDays: (Int?) -> Unit = {},
    onRetry: () -> Unit,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    var purposeFilter by rememberSaveable { mutableStateOf("all") }
    val (isoDate, daysLeft) = remember(targetExamDate, nowMs) {
        parseTargetExamCountdown(targetExamDate, nowMs)
    }
    val visibleExams = remember(state.exams, purposeFilter) {
        if (purposeFilter == "all") state.exams else state.exams.filter { it.purpose == purposeFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "header_sprint") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EText(
                    text = s["learner.exam.hall_title"],
                    style = TextStyles.H1.copy(fontSize = 23.sp, fontWeight = FontWeight.Bold),
                    color = c.ink,
                )

                state.cmsHero?.let { cmsHero ->
                    ExamsCmsHeroBanner(hero = cmsHero, signedIn = signedIn, nav = nav)
                }

                val heroShape = RoundedCornerShape(LearnerRadiusXl)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(heroShape)
                        .background(c.card, heroShape)
                        .padding(top = if (state.cmsHero != null) 14.dp else 0.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.cmsHero == null) {
                        LearnerCoverArtwork(
                            art = LearnerCoverArt.ExamStudio,
                            modifier = Modifier.fillMaxWidth().height(108.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LearnerSoftTag(text = s["learner.exam.countdown_badge"], tone = LearnerTagTone.Gold)
                        EText(
                            text = when {
                                isoDate != null && daysLeft != null -> s.format("learner.exam.countdown_date", isoDate, daysLeft)
                                daysLeft != null -> s.format("learner.exam.countdown_days", daysLeft)
                                else -> s["learner.exam.countdown_unset"]
                            },
                            style = TextStyles.H2.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                            color = c.ink,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                30 to "learner.exam.preset_30",
                                60 to "learner.exam.preset_60",
                                90 to "learner.exam.preset_90",
                            ).forEach { (days, key) ->
                                val presetIso = remember(nowMs, days) { computeTargetExamIso(nowMs, days) }
                                val isActive = targetExamDate == presetIso || targetExamDate == days.toString()
                                LearnerFilterPill(
                                    text = s[key],
                                    active = isActive,
                                    small = true,
                                    softActive = true,
                                    onClick = { onSelectTargetDays(if (isActive) null else days) },
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FigmaAssetBentoTile(
                        icon = EIcons.Cards,
                        title = s["learner.exam.quick_mistakes"],
                        valueText = s["learner.exam.tag"],
                        subtitle = s["learner.exam.quick_mistakes_sub"],
                        tileIndex = 1,
                        onClick = { nav.go(Route.MistakesRoute("exam")) },
                        modifier = Modifier.weight(1f),
                    )
                    FigmaAssetBentoTile(
                        icon = EIcons.Target,
                        title = s["learner.exam.quick_placement"],
                        valueText = s["learner.figma.asset_check_val"],
                        subtitle = s["learner.exam.quick_placement_sub"],
                        tileIndex = 2,
                        onClick = { nav.go(Route.QuickCheckRoute()) },
                        modifier = Modifier.weight(1f),
                    )
                }

                if (!signedIn) {
                    LearnerCalloutBar(
                        text = s["learner.exam.guest_history_hint"],
                        tone = LearnerCalloutTone.Info,
                    )
                }
            }
        }

        val active = state.activeAttempt
        if (signedIn && active != null) {
            item(key = "active-attempt") {
                LearnerCalloutBar(
                    text = s.format(
                        "learner.exam.active_desc",
                        resolveExamTitle(active.title, active.level, s),
                    ),
                    tone = LearnerCalloutTone.Warning,
                    trailing = {
                        LearnerPillCta(
                            text = s["learner.exam.continue"],
                            style = LearnerPillStyle.Solid,
                            onClick = {
                                if (active.isOnline) {
                                    nav.go(Route.OnlineExamRoute(active.paperId, active.attemptId))
                                } else {
                                    nav.go(Route.PaperRoute(active.paperId, "exam"))
                                }
                            },
                        )
                    },
                )
            }
        }

        if (state.loaded && state.failed) {
            item(key = "error") {
                LearnerSurfaceCard {
                    EText(text = s["learner.exam.load_failed"], style = TextStyles.Body, color = c.bad)
                    LearnerPillCta(
                        text = s["learner.exam.retry"],
                        style = LearnerPillStyle.Solid,
                        onClick = onRetry,
                    )
                }
            }
            return@LazyColumn
        }

        item(key = "exams-head") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LearnerSectionHead(title = s["learner.exam.public_list"])
                ExamPurposeFilterRow(
                    selectedPurpose = purposeFilter,
                    onSelect = { purposeFilter = it },
                )
            }
        }

        if (state.loaded && visibleExams.isEmpty()) {
            item(key = "exams-empty") {
                LearnerSurfaceCard {
                    EText(text = s["learner.exam.empty_public"], style = TextStyles.Body, color = c.muted)
                }
            }
        } else {
            items(visibleExams, key = { "exam-${it.id}" }) { exam ->
                val purposeLabel = when (exam.purpose) {
                    "drill" -> s["learner.exam.purpose_drill"]
                    "quiz" -> s["learner.exam.purpose_quiz"]
                    else -> s["learner.exam.purpose_mock"]
                }
                val passSignal = when {
                    exam.hasActiveDraft -> s["learner.exam.in_progress_tag"]
                    else -> purposeLabel
                }
                val passMeta = exam.passLine?.let { s.format("learner.exam.pass_line", it) }.orEmpty()
                FigmaDiscoveryCard(
                    title = resolveExamTitle(exam.title, exam.level, s),
                    signalLabel = passSignal,
                    metaLabel = passMeta,
                    subtitle = s.format(
                        "learner.exam.summary_meta",
                        exam.questionCount,
                        exam.durationMinutes,
                        exam.totalScore,
                    ),
                    ctaLabel = s["learner.exam.view_detail"],
                    showCtaArrow = true,
                    coverUrl = exam.coverUrl,
                    levelBadge = exam.level.takeIf { it > 0 }?.let { "HSK $it" },
                    supplyBadge = if (exam.supplyBadge == "new_release") s["learner.exam.badge_new"] else null,
                    coverArt = LearnerCoverArt.ExamStudio,
                    isExam = true,
                    onClick = { nav.go(Route.ExamDetailRoute(exam.id)) },
                )
            }
        }

        if (!signedIn) {
            item(key = "guest-history") {
                GuestExamHistoryCard(onSignIn = { nav.go(Route.LoginRoute("exam")) })
            }
        } else {
            item(key = "my-results") {
                SignedInResultsSection(
                    attempts = state.attempts,
                    onOpenAttempt = { attempt ->
                        when {
                            attempt.isOnline -> nav.go(Route.OnlineExamRoute(attempt.paperId, attempt.attemptId))
                            attempt.inProgress -> nav.go(Route.PaperRoute(attempt.paperId, "exam"))
                            else -> nav.go(Route.PaperReportRoute(attempt.paperId))
                        }
                    },
                )
            }
        }
    }
}
