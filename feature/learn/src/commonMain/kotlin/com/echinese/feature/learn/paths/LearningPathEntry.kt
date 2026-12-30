package com.echinese.feature.learn.paths

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RichCourseCatalogDiscovery
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.paths.ActiveUserLearningPathDto
import com.echinese.core.data.paths.PublicLearningPathDetailDto
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerBarTone
import com.echinese.core.designsystem.components.learner.LearnerMiniCard
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.learner.LearnerThinBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.LocalHasShellBackBar
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Web `#/path/:slug` 2–4 周分阶段微路径详情页（支持游客完整预览大纲、登录态一键激活主路线与阶段建议跳过）。
 */
class LearningPathEntry(
    private val repos: Repositories,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.LearningPathRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val ownerTab: String = "courses"
    override val skinTier: Int = 1

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val slug = (route as Route.LearningPathRoute).slug
        val session by repos.account.session.collectAsState()
        val signedIn = session != null && session?.guest == false
        val scope = rememberCoroutineScope()
        var loaded by remember(slug) { mutableStateOf(false) }
        var detail by remember(slug) { mutableStateOf<PublicLearningPathDetailDto?>(null) }
        var activePath by remember(slug, signedIn) { mutableStateOf<ActiveUserLearningPathDto?>(null) }
        var courseTitles by remember { mutableStateOf<Map<String, LocalizedText>>(emptyMap()) }
        var scenarioTitles by remember { mutableStateOf<Map<String, LocalizedText>>(emptyMap()) }
        var busy by remember { mutableStateOf(false) }

        LaunchedEffect(slug, signedIn) {
            loaded = false
            val pub = safePathCall { repos.learningPaths?.publicPathDetail(slug) }
            val act = if (signedIn) safePathCall { repos.learningPaths?.activePath() } else null
            val rich = (repos.catalog as? RichCourseCatalogDiscovery)?.let {
                safePathCall { it.cachedCatalogCourseDetails().ifEmpty { it.catalogCourseDetails() } }
            }.orEmpty().associate { it.courseId to it.title }
            val spk = safePathCall { repos.cloudLearning?.speakingScenarioListV2() }
                .orEmpty().associate { it.slug to normalizedLocalizedText(it.title) }
            detail = pub
            activePath = act?.takeIf { it.pathSlug == slug && it.status != "paused" }
            courseTitles = rich
            scenarioTitles = spk
            loaded = true
        }

        LearningPathDetailScreen(
            loaded = loaded,
            detail = detail,
            activePath = activePath,
            courseTitles = courseTitles,
            scenarioTitles = scenarioTitles,
            signedIn = signedIn,
            busy = busy,
            onToggleActive = {
                if (!signedIn) {
                    nav.go(Route.LoginRoute("save_progress"))
                } else if (!busy) {
                    busy = true
                    scope.launch {
                        if (activePath != null) {
                            safePathCall { repos.learningPaths?.deactivatePath(slug) }
                            activePath = null
                        } else {
                            activePath = safePathCall { repos.learningPaths?.activatePath(slug, applyPlacementSkips = true) }
                        }
                        busy = false
                    }
                }
            },
            onToggleStageSkip = { stageId, nextSkip ->
                if (signedIn && !busy) {
                    busy = true
                    scope.launch {
                        val updated = safePathCall { repos.learningPaths?.updateStageSkip(slug, stageId, nextSkip) }
                        if (updated != null) activePath = updated
                        busy = false
                    }
                }
            },
            nav = nav,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearningPathDetailScreen(
    loaded: Boolean,
    detail: PublicLearningPathDetailDto?,
    activePath: ActiveUserLearningPathDto?,
    courseTitles: Map<String, LocalizedText>,
    scenarioTitles: Map<String, LocalizedText>,
    signedIn: Boolean,
    busy: Boolean,
    onToggleActive: () -> Unit,
    onToggleStageSkip: (String, Boolean) -> Unit,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val hasShellBack = LocalHasShellBackBar.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!hasShellBack) {
            item(key = "back") {
                LearnerBackLink(text = str("nav.back"), onClick = nav::back)
            }
        }

        if (!loaded) {
            item(key = "loading") {
                LearnerSurfaceCard {
                    SkeletonBlock(Modifier.fillMaxWidth(0.55f).padding(vertical = 8.dp))
                    SkeletonBlock(Modifier.fillMaxWidth(0.85f).padding(vertical = 6.dp))
                }
            }
            return@LazyColumn
        }

        if (detail == null) {
            item(key = "missing") {
                LearnerSurfaceCard {
                    EText(text = str("learner.path.missing"), style = TextStyles.Body, color = c.muted)
                }
            }
            return@LazyColumn
        }

        val uiLoc = s.lang
        val title = normalizedLocalizedText(detail.title)[uiLoc].ifBlank { normalizedLocalizedText(detail.title)[explainLang] }.ifBlank { detail.slug }
        val subtitle = normalizedLocalizedText(detail.subtitle)[uiLoc].ifBlank { normalizedLocalizedText(detail.subtitle)[explainLang] }
        val summary = normalizedLocalizedText(detail.summary)[uiLoc].ifBlank { normalizedLocalizedText(detail.summary)[explainLang] }
        val activeStageMap = activePath?.stages.orEmpty().associateBy { it.stageId }

        item(key = "header") {
            LearnerSurfaceCard(gap = 12.dp) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LearnerSoftTag(text = formatPathLevelBadge(detail.levelTag), tone = LearnerTagTone.Brand)
                    LearnerSoftTag(
                        text = s.format("learner.path.rail_meta", detail.stages.size, detail.courseCount.coerceAtLeast(1)),
                        tone = LearnerTagTone.Neutral,
                    )
                    if (activePath != null) {
                        LearnerSoftTag(text = str("learner.path.active_badge"), tone = LearnerTagTone.Green)
                    }
                }
                EText(
                    text = title,
                    style = TextStyles.H1.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold),
                    color = c.ink,
                )
                if (subtitle.isNotBlank()) {
                    EText(text = subtitle, style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold), color = c.brand)
                }
                if (summary.isNotBlank()) {
                    EText(text = summary, style = TextStyles.Small, color = c.ink2)
                }
                if (activePath != null) {
                    val ratio = activePath.progressRatio.toFloat().coerceIn(0f, 1f)
                    LearnerThinBar(progress = ratio.coerceAtLeast(0.06f), tone = LearnerBarTone.Green)
                    EText(
                        text = s.format(
                            "learner.path.progress_label",
                            activePath.completedStages,
                            activePath.totalStages.coerceAtLeast(detail.stages.size),
                        ),
                        style = TextStyles.Small.copy(fontSize = 12.sp),
                        color = c.muted,
                    )
                }
                if (!signedIn) {
                    LearnerTactileButton(text = str("learner.path.signin_activate"), fullWidth = true, onClick = onToggleActive)
                } else if (activePath != null) {
                    LearnerPillCta(
                        text = str("learner.path.deactivate_cta"),
                        style = LearnerPillStyle.Outline,
                        enabled = !busy,
                        fullWidth = true,
                        onClick = onToggleActive,
                    )
                } else {
                    LearnerTactileButton(
                        text = str("learner.path.activate_cta"),
                        enabled = !busy,
                        fullWidth = true,
                        onClick = onToggleActive,
                    )
                }
            }
        }

        items(detail.stages.sortedBy { it.ordinal }, key = { "stage:${it.id}" }) { stage ->
            val actStage = activeStageMap[stage.id]
            val stageTitle = normalizedLocalizedText(stage.title)[uiLoc]
                .ifBlank { normalizedLocalizedText(stage.title)[explainLang] }
                .ifBlank { s.format("learner.path.stage_title", stage.ordinal) }
            val goalText = normalizedLocalizedText(stage.milestoneGoal)[uiLoc]
                .ifBlank { normalizedLocalizedText(stage.milestoneGoal)[explainLang] }
            val isSkipped = actStage?.skipped == true
            val isDone = actStage?.completed == true

            LearnerSurfaceCard(gap = 10.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (isDone) c.okBg else c.brandSoft, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            EText(
                                text = stage.ordinal.toString(),
                                style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                                color = if (isDone) c.okDark else c.brand,
                            )
                        }
                        EText(
                            text = stageTitle,
                            style = TextStyles.H2.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            color = c.ink,
                        )
                    }
                    when {
                        isDone -> LearnerSoftTag(text = str("learner.path.stage_done"), tone = LearnerTagTone.Green)
                        isSkipped -> LearnerSoftTag(text = str("learner.path.stage_skipped"), tone = LearnerTagTone.Neutral)
                        else -> EText(
                            text = s.format("learner.path.stage_days", stage.estimatedDays),
                            style = TextStyles.Small.copy(fontSize = 12.sp),
                            color = c.muted,
                        )
                    }
                }

                if (goalText.isNotBlank()) {
                    EText(text = goalText, style = TextStyles.Small, color = c.ink2)
                }

                if (actStage?.recommendedSkip == true && !isSkipped && !isDone) {
                    LearnerSoftTag(text = str("learner.path.skip_suggest"), tone = LearnerTagTone.Gold)
                }

                val cIds = (stage.courses.map { it.courseId } + stage.courseIds).filter { it.isNotBlank() }.distinct()
                cIds.forEach { cid ->
                    val brief = stage.courses.firstOrNull { it.courseId == cid }
                        ?: actStage?.courses?.firstOrNull { it.courseId == cid }
                    val cTitle = brief?.let {
                        normalizedLocalizedText(it.localizedTitle, it.title)[uiLoc]
                            .ifBlank { normalizedLocalizedText(it.localizedTitle, it.title)[explainLang] }
                    }?.takeIf { it.isNotBlank() }
                        ?: courseTitles[cid]?.get(uiLoc)?.takeIf { it.isNotBlank() }
                        ?: courseTitles[cid]?.get(explainLang)?.takeIf { it.isNotBlank() }
                        ?: brief?.title?.takeIf { it.isNotBlank() }
                        ?: cid
                    LearnerMiniCard(onClick = { nav.go(Route.CourseRoute(cid)) }) {
                        EText(
                            text = cTitle,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                        )
                        EText(
                            text = str("learner.courses.open_course"),
                            style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                            color = c.brand,
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stage.speakingScenarioSlugs.filter { it.isNotBlank() }.forEach { spSlug ->
                        val spLabel = scenarioTitles[spSlug]?.let { it[uiLoc].ifBlank { it[explainLang] } }
                            ?.takeIf { it.isNotBlank() } ?: spSlug.replace('-', ' ')
                        val chipShape = RoundedCornerShape(LearnerRadiusLg)
                        Box(
                            modifier = Modifier
                                .clip(chipShape)
                                .background(c.brandSoft, chipShape)
                                .border(1.dp, c.infoBorder, chipShape)
                                .clickable(role = Role.Button) { nav.go(Route.SpeakingHubRoute(spSlug)) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            EText(
                                text = s.format("learner.path.speaking_chip", spLabel),
                                style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = c.brand,
                            )
                        }
                    }
                    stage.milestoneExamId?.takeIf { it.isNotBlank() }?.let { examId ->
                        LearnerPillCta(
                            text = str("learner.path.exam_chip"),
                            style = LearnerPillStyle.Soft,
                            onClick = { nav.go(Route.ExamDetailRoute(examId)) },
                        )
                    }
                }

                if (activePath != null && !isDone) {
                    LearnerPillCta(
                        text = str(if (isSkipped) "learner.path.unskip_action" else "learner.path.skip_action"),
                        style = LearnerPillStyle.Outline,
                        enabled = !busy,
                        onClick = { onToggleStageSkip(stage.id, !isSkipped) },
                    )
                }
            }
        }
    }
}

private suspend fun <T> safePathCall(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
