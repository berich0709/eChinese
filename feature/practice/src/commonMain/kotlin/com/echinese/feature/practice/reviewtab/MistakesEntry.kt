package com.echinese.feature.practice.reviewtab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSegmentedSwitch
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Web Learner 错题本页（`#/mistakes`，[Route.MistakesRoute]）：
 * 插件自声明 `shellMode = Browse`、`ownerTab = "me"`，优先拉取 `GET /v1/learning/mistakes` 并支持状态更新。
 */
class MistakesEntry(
    private val repos: Repositories,
    private val clock: Clock,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.MistakesRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val ownerTab: String = "me"
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.MistakesRoute
        val model = remember(repos) { ReviewMistakesModel(repos, clock) }
        val data by model.state.collectAsState(initial = model.last)
        val scope = rememberCoroutineScope()
        MistakesPageScreen(
            data = data,
            initialSource = r.source,
            nav = nav,
            onSetMastered = { entry, mastered ->
                scope.launch { model.setMistakeMastered(entry, mastered) }
            },
        )
    }
}

@Composable
internal fun MistakesPageScreen(
    data: ReviewMistakesData,
    initialSource: String,
    nav: Navigator,
    onSetMastered: (MistakeEntryUi, Boolean) -> Unit,
) {
    val t = LocalTokens.current
    val c = t.colors

    var sourceFilter by rememberSaveable(initialSource) { mutableStateOf(initialSource.ifBlank { "all" }) }
    var statusTab by rememberSaveable { mutableStateOf("active") }
    var expandedAiId by remember { mutableStateOf<String?>(null) }
    var pendingUndoEntry by remember { mutableStateOf<MistakeEntryUi?>(null) }

    LaunchedEffect(pendingUndoEntry?.id) {
        if (pendingUndoEntry != null) {
            delay(5_000L)
            pendingUndoEntry = null
        }
    }

    val filtered = remember(data.mistakes, sourceFilter, statusTab) {
        data.mistakes.filter { entry ->
            val matchStatus = if (statusTab == "active") entry.active else !entry.active
            val matchSource = sourceFilter == "all" || entry.sourceKind == sourceFilter
            matchStatus && matchSource
        }
    }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EText(
                            text = str("learner.review.mistakes_title"),
                            style = TextStyles.H1.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                            color = c.ink,
                        )
                        EText(
                            text = str("learner.review.mistakes_subtitle"),
                            style = TextStyles.Small,
                            color = c.ink2,
                        )
                    }
                    LearnerSegmentedSwitch(
                        options = listOf(
                            "review" to str("learner.review.tab_review"),
                            "mistakes" to str("learner.review.tab_mistakes"),
                        ),
                        selectedKey = "mistakes",
                        onSelect = { key -> if (key == "review") nav.go(Route.MicroReviewRoute) },
                    )
                }
            }

            if (!data.loaded) return@LazyColumn

            if (!data.signedIn && !data.hasLocalData) {
                item(key = "guest") {
                    ReviewCenteredStateCard(
                        showCheckIcon = false,
                        title = str("learner.review.mistakes_guest_title"),
                        description = str("learner.review.mistakes_guest_subtitle"),
                    ) {
                        LearnerTactileButton(
                            text = str("learner.review.mistakes_guest_signin"),
                            trailingIcon = LearnerIcons.ArrowRight,
                            onClick = { nav.go(Route.LoginRoute()) },
                        )
                    }
                }
                return@LazyColumn
            }

            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "all" to "learner.review.filter_all",
                            "lesson" to "learner.review.filter_lesson",
                            "exam" to "learner.review.filter_exam",
                            "placement" to "learner.review.filter_placement",
                        ).forEach { (value, key) ->
                            LearnerFilterPill(
                                text = str(key),
                                active = sourceFilter == value,
                                small = true,
                                softActive = true,
                                onClick = { sourceFilter = value },
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearnerFilterPill(
                            text = str("learner.review.status_active"),
                            active = statusTab == "active",
                            small = true,
                            softActive = true,
                            onClick = { statusTab = "active" },
                        )
                        LearnerFilterPill(
                            text = str("learner.review.status_mastered"),
                            active = statusTab == "mastered",
                            small = true,
                            softActive = true,
                            onClick = { statusTab = "mastered" },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty") {
                    val activeMode = statusTab == "active"
                    ReviewCenteredStateCard(
                        showCheckIcon = activeMode,
                        title = if (activeMode) str("learner.review.empty_active_title") else str("learner.review.empty_mastered_title"),
                        description = if (activeMode) str("learner.review.empty_active_subtitle") else str("learner.review.empty_mastered_subtitle"),
                    ) {
                        LearnerPillCta(
                            text = str("learner.review.action_go_review"),
                            style = LearnerPillStyle.Soft,
                            onClick = { nav.go(Route.MicroReviewRoute) },
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    val activeMode = statusTab == "active"
                    val aiOpen = expandedAiId == entry.id
                    MistakeItemCard(
                        entry = entry,
                        activeTab = activeMode,
                        aiOpen = aiOpen,
                        onRetry = {
                            val rem = entry.remedial
                            when {
                                entry.attemptId != null -> nav.go(
                                    Route.AttemptReviewRoute(
                                        paperId = entry.courseId ?: entry.attemptId,
                                        attemptId = entry.attemptId,
                                    ),
                                )
                                rem != null -> nav.go(
                                    Route.LessonRoute(rem.courseId, PlayIds.NODE, PlayIds.lesson(rem.lessonId)),
                                )
                                !entry.lastWrongItemId.isNullOrBlank() -> nav.go(
                                    Route.LessonRoute(
                                        "review",
                                        PlayIds.NODE,
                                        PlayIds.items("mistake:${entry.pointId}", listOf(entry.lastWrongItemId)),
                                    ),
                                )
                                else -> nav.go(Route.MicroReviewRoute)
                            }
                        },
                        onToggleAi = { expandedAiId = if (aiOpen) null else entry.id },
                        onToggleMastered = {
                            if (activeMode) {
                                onSetMastered(entry, true)
                                pendingUndoEntry = entry
                            } else {
                                onSetMastered(entry, false)
                            }
                        },
                    )
                }
            }

            item(key = "bottom_space") { Spacer(Modifier.height(56.dp)) }
        }

        pendingUndoEntry?.let { target ->
            val toastShape = RoundedCornerShape(t.radii.pill)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .clip(toastShape)
                    .background(c.exam, toastShape)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EText(text = str("learner.review.undo_toast"), style = TextStyles.Small, color = c.onBrand)
                Box(
                    modifier = Modifier
                        .clip(toastShape)
                        .background(c.card, toastShape)
                        .defaultMinSize(minHeight = 30.dp)
                        .clickable(role = Role.Button) {
                            onSetMastered(target, false)
                            pendingUndoEntry = null
                        }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EText(
                        text = str("learner.review.undo_action"),
                        style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = c.brand,
                    )
                }
            }
        }
    }
}
