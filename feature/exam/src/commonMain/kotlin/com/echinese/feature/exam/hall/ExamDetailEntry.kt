package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTactileButton
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.slot.LocalHasShellBackBar
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlin.reflect.KClass

/**
 * Web `#/exams/:examId` 考试详情页（插件自声明 `shellMode = Browse`、`ownerTab = "exam"`）：
 * - 游客态可查看试卷结构与题量时长，点「开始考试」进入 `Route.LoginRoute("exam")`；
 * - 登录态：云端在线考试直接进入 `Route.OnlineExamRoute`（完整走预下载/开考/续考/交卷/AI 模考诊断），
 *   本地离线模拟卷进入 `Route.PaperRoute`（续考）或 `Route.ExamNoticeRoute`（试音须知）。
 */
class ExamDetailEntry(
    private val repos: Repositories,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.ExamDetailRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val ownerTab: String = "exam"
    override val skinTier: Int = 1

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val examId = (route as Route.ExamDetailRoute).examId
        val session by repos.account.session.collectAsState()
        val signedIn = session != null && session?.guest == false
        val state by produceState(
            initialValue = LearnerExamDetailUiState(),
            key1 = repos,
            key2 = examId,
            key3 = session?.userId,
        ) {
            value = loadLearnerExamDetailState(repos, examId, signedIn)
        }
        ExamDetailScreen(
            state = state,
            signedIn = signedIn,
            nav = nav,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExamDetailScreen(
    state: LearnerExamDetailUiState,
    signedIn: Boolean,
    nav: Navigator,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current

    val hasShellBack = LocalHasShellBackBar.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.bg),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!hasShellBack) {
            item(key = "back") {
                LearnerBackLink(
                    text = s["learner.exam.back"],
                    onClick = nav::back,
                )
            }
        }

        if (!state.loaded) return@LazyColumn

        if (!state.found) {
            item(key = "not-found") {
                LearnerSurfaceCard {
                    EText(
                        text = s["learner.exam.detail_not_found"],
                        style = TextStyles.H2,
                        color = c.ink,
                    )
                    LearnerTactileButton(
                        text = s["learner.exam.back"],
                        onClick = nav::back,
                    )
                }
            }
            return@LazyColumn
        }

        item(key = "summary-card") {
            LearnerSurfaceCard(gap = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isOnline) {
                        LearnerSoftTag(text = s["learner.exam.online_badge"], tone = LearnerTagTone.Brand)
                    }
                    EText(
                        text = resolveExamTitle(state.title, state.level, s),
                        style = TextStyles.H1.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        color = c.ink,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        EText(
                            text = s.format(
                                "learner.exam.summary_meta",
                                state.questionCount,
                                state.durationMinutes,
                                state.totalScore,
                            ),
                            style = TextStyles.Small,
                            color = c.muted,
                        )
                        if (state.passLine != null) {
                            LearnerSoftTag(
                                text = s.format("learner.exam.pass_line", state.passLine),
                                tone = LearnerTagTone.Green,
                            )
                        }
                    }
                }

                if (signedIn && state.hasActiveDraft) {
                    LearnerCalloutBar(
                        text = s["learner.exam.detail_in_progress"],
                        tone = LearnerCalloutTone.Warning,
                    )
                    LearnerTactileButton(
                        text = s["learner.exam.continue"],
                        trailingIcon = LearnerIcons.ArrowRight,
                        onClick = {
                            if (state.isOnline) {
                                nav.go(Route.OnlineExamRoute(state.examId, state.activeAttemptId))
                            } else {
                                nav.go(Route.PaperRoute(state.examId, "exam"))
                            }
                        },
                    )
                } else {
                    LearnerTactileButton(
                        text = s["learner.exam.start"],
                        trailingIcon = LearnerIcons.ArrowRight,
                        onClick = {
                            when {
                                !signedIn -> nav.go(Route.LoginRoute("exam"))
                                state.isOnline -> nav.go(Route.OnlineExamRoute(state.examId, state.activeAttemptId))
                                else -> nav.go(Route.ExamNoticeRoute(state.examId))
                            }
                        },
                    )
                }
            }
        }

        item(key = "parts-card") {
            LearnerSurfaceCard(padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp), gap = 0.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(
                        text = s["learner.exam.col_part"],
                        modifier = Modifier.weight(1.4f),
                        style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                        color = c.muted,
                    )
                    EText(
                        text = s["learner.exam.col_count"],
                        modifier = Modifier.weight(0.8f),
                        style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                        color = c.muted,
                    )
                    EText(
                        text = s["learner.exam.col_duration"],
                        modifier = Modifier.weight(0.8f),
                        style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                        color = c.muted,
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                state.parts.forEachIndexed { idx, part ->
                    if (idx > 0) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.lineSubtle))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EText(
                            text = "${part.index}. ${resolvePartTitle(part.partKind, part.index, s, part.customTitle)}",
                            modifier = Modifier.weight(1.4f),
                            style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                        )
                        EText(
                            text = s.format("learner.exam.questions_unit", part.questionCount),
                            modifier = Modifier.weight(0.8f),
                            style = TextStyles.Small,
                            color = c.ink2,
                        )
                        EText(
                            text = s.format("learner.exam.minutes_unit", part.durationMinutes),
                            modifier = Modifier.weight(0.8f),
                            style = TextStyles.Small,
                            color = c.ink2,
                        )
                    }
                }
            }
        }
    }
}
