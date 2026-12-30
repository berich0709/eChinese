package com.echinese.feature.practice.reviewtab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSegmentedSwitch
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.learner.LearnerThinBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Web Learner 每日 3 分钟微复习 Tab（`type = "review"`，对应 `#/review` `ReviewPage.tsx`）。
 */
class ReviewTab(
    private val repos: Repositories,
    private val clock: Clock,
    private val onlineFlow: StateFlow<Boolean>? = null,
) : TabEntry {
    override val type: String = "review"
    override val labelKey: String = "nav.review"

    private val model = ReviewMistakesModel(repos, clock)

    override fun badgeCount(): Flow<Int> = model.state.map { it.totalDueCount }

    @Composable
    override fun Icon(selected: Boolean) {
        val c = LocalTokens.current.colors
        EIcon(LearnerIcons.History, if (selected) c.brand else c.muted)
    }

    @Composable
    override fun Root(nav: Navigator) {
        val data by model.state.collectAsState(initial = model.last)
        val online = onlineFlow?.collectAsState()?.value ?: true
        val scope = rememberCoroutineScope()
        ReviewPageScreen(
            data = data,
            online = online,
            clock = clock,
            nav = nav,
            onRate = { card, rating, durationMs ->
                scope.launch { model.submitRating(card, rating, durationMs) }
            },
            onSuspend = { card ->
                scope.launch { model.suspendCard(card) }
            },
            onAnotherRound = model::reload,
        )
    }
}

@Composable
internal fun ReviewPageScreen(
    data: ReviewMistakesData,
    online: Boolean,
    clock: Clock,
    nav: Navigator,
    onRate: (ReviewCardUi, Int, Long) -> Unit,
    onSuspend: (ReviewCardUi) -> Unit,
    onAnotherRound: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current

    var sessionCards by remember(data.loaded, data.roundCards.firstOrNull()?.pointId, data.roundCards.size) {
        mutableStateOf(data.roundCards)
    }
    var currentIndex by remember(sessionCards) { mutableIntStateOf(0) }
    var revealed by remember(sessionCards, currentIndex) { mutableStateOf(false) }
    var localReviewedDelta by remember { mutableIntStateOf(0) }
    var roundDone by remember(sessionCards) { mutableStateOf(false) }
    var offlineQueued by remember(data.pendingOfflineCount) { mutableIntStateOf(data.pendingOfflineCount) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    val cardShownAt = remember(currentIndex, sessionCards) { clock.nowMs() }
    val listState = rememberLazyListState()

    LaunchedEffect(revealed, currentIndex) {
        if (revealed) {
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last >= 0) listState.animateScrollToItem(last)
        }
    }

    val currentCard = sessionCards.getOrNull(currentIndex)
    val advance = {
        localReviewedDelta++
        if (!online) offlineQueued++
        if (currentIndex + 1 >= sessionCards.size) {
            roundDone = true
        } else {
            currentIndex++
            revealed = false
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(c.bg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    EText(
                        text = str("learner.review.title"),
                        style = TextStyles.H1.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                    )
                    EText(
                        text = str("learner.review.subtitle"),
                        style = TextStyles.Small,
                        color = c.ink2,
                    )
                }
                LearnerSegmentedSwitch(
                    options = listOf(
                        "review" to str("learner.review.tab_review"),
                        "mistakes" to str("learner.review.tab_mistakes"),
                    ),
                    selectedKey = "review",
                    onSelect = { key -> if (key == "mistakes") nav.go(Route.MistakesRoute()) },
                )
                if ((!online && offlineQueued > 0) || data.pendingOfflineCount > 0) {
                    val count = maxOf(offlineQueued, data.pendingOfflineCount)
                    LearnerCalloutBar(
                        text = s.format("learner.review.queued_offline_hint", count),
                        tone = LearnerCalloutTone.Warning,
                    )
                }
                statusNotice?.let { msg ->
                    LearnerCalloutBar(text = msg, tone = LearnerCalloutTone.Info)
                }
            }
        }

        if (!data.loaded) return@LazyColumn

        if (!data.signedIn && !data.hasLocalData) {
            item(key = "guest") {
                ReviewCenteredStateCard(
                    showCheckIcon = false,
                    title = str("learner.review.guest_title"),
                    description = str("learner.review.guest_subtitle"),
                ) {
                    LearnerTactileButton(
                        text = str("learner.review.guest_signin"),
                        trailingIcon = LearnerIcons.ArrowRight,
                        onClick = { nav.go(Route.LoginRoute()) },
                    )
                    LearnerPillCta(
                        text = str("learner.review.go_courses"),
                        style = LearnerPillStyle.Soft,
                        onClick = { nav.switchTab("courses") },
                    )
                }
            }
            return@LazyColumn
        }

        if (roundDone) {
            val remaining = (data.totalDueCount - sessionCards.size).coerceAtLeast(0)
            item(key = "done") {
                ReviewCenteredStateCard(
                    showCheckIcon = true,
                    title = str("learner.review.done_title"),
                    description = s.format("learner.review.done_subtitle", sessionCards.size) +
                        if (remaining > 0) "\n" + s.format("learner.review.done_more", remaining) else "",
                ) {
                    if (remaining > 0) {
                        LearnerPillCta(
                            text = str("learner.review.practice_more"),
                            onClick = {
                                roundDone = false
                                currentIndex = 0
                                revealed = false
                                onAnotherRound()
                            },
                        )
                    }
                    LearnerPillCta(
                        text = str("learner.review.go_mistakes"),
                        style = LearnerPillStyle.Soft,
                        onClick = { nav.go(Route.MistakesRoute()) },
                    )
                    LearnerPillCta(
                        text = str("learner.review.back_home"),
                        style = LearnerPillStyle.Outline,
                        onClick = { nav.switchTab("learn") },
                    )
                }
            }
            return@LazyColumn
        }

        if (currentCard == null) {
            item(key = "empty") {
                ReviewCenteredStateCard(
                    showCheckIcon = true,
                    title = str("learner.review.empty_title"),
                    description = str("learner.review.empty_subtitle"),
                ) {
                    LearnerPillCta(
                        text = str("learner.review.go_courses"),
                        onClick = { nav.switchTab("courses") },
                    )
                    LearnerPillCta(
                        text = str("learner.review.go_mistakes"),
                        style = LearnerPillStyle.Soft,
                        onClick = { nav.go(Route.MistakesRoute()) },
                    )
                }
            }
            return@LazyColumn
        }

        item(key = "progress") {
            val progress = (currentIndex.toFloat() / sessionCards.size.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            val reviewedTotal = data.reviewedTodayCount + localReviewedDelta
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LearnerSoftTag(
                        text = s.format("learner.review.progress", currentIndex + 1, sessionCards.size),
                        tone = LearnerTagTone.Brand,
                    )
                    EText(
                        text = s.format("learner.review.due_summary", data.totalDueCount, reviewedTotal),
                        style = TextStyles.Small.copy(fontSize = 12.sp),
                        color = c.muted,
                    )
                }
                LearnerThinBar(progress = progress, height = 8.dp)
                if (data.totalDueCount > sessionCards.size) {
                    LearnerCalloutBar(
                        text = s.format("learner.review.session_cap_hint", sessionCards.size),
                        tone = LearnerCalloutTone.Info,
                    )
                }
            }
        }

        item(key = "flashcard:${currentCard.reviewItemId ?: currentCard.pointId}") {
            ReviewFlashcard(
                card = currentCard,
                revealed = revealed,
                onReveal = { revealed = true },
                onOpenRemedial = { rem ->
                    nav.go(Route.LessonRoute(rem.courseId, PlayIds.NODE, PlayIds.lesson(rem.lessonId)))
                },
                onRate = { rating ->
                    onRate(currentCard, rating, clock.nowMs() - cardShownAt)
                    advance()
                },
                onSuspend = {
                    statusNotice = s["learner.review.suspended_toast"]
                    onSuspend(currentCard)
                    advance()
                },
            )
        }

        item(key = "bottom_space") { Spacer(Modifier.height(12.dp)) }
    }
}
