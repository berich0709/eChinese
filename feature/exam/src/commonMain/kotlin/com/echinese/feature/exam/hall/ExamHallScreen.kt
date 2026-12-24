package com.echinese.feature.exam.hall

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.CoverHeroCard
import com.echinese.core.designsystem.components.basic.CoverHeroTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.basic.StyleACoverCard
import com.echinese.core.designsystem.components.basic.StyleACoverTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * Figma v6 模考大厅 Tab（M-B5 登录态 / M-B6 游客态 · 绝不首屏撞登录墙）。
 */
@Composable
internal fun ExamHallScreen(state: ExamHallUiState, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var filter by remember { mutableStateOf(ExamHallFilter.All) }
    val filtered = remember(state.papers, filter) { filterExamHallPapers(state.papers, filter) }
    val firstPaper = state.papers.firstOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.sm,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "header") {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EText(
                    text = s["exam.hall.title"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.PageTitle,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                IconButton(
                    icon = EIcons.Bell,
                    contentDescription = s["exam.hall.notif"],
                    onClick = { nav.go(Route.NotificationsRoute) },
                )
                if (state.guest) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(t.radii.pill))
                            .background(t.colors.brand)
                            .clickable(role = Role.Button) { nav.go(Route.LoginRoute("save_progress")) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        EText(s["exam.hall.login"], style = TextStyles.Micro, color = t.colors.onBrand, maxLines = 1)
                    }
                } else {
                    StatusBadge(text = s["exam.hall.badge"], tone = BadgeTone.Exam)
                }
            }
        }

        // 置顶未交卷安全网（M-B5）
        val draft = state.activeDraft
        if (draft != null) {
            item(key = "draft-banner") {
                ECard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { nav.go(Route.PaperRoute(draft.id, "exam")) },
                    background = t.colors.goldSoft,
                    borderColor = t.colors.gold,
                    padding = PaddingValues(14.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            EText(s["exam.hall.draft.kicker"], style = TextStyles.Micro, color = t.colors.goldDark, maxLines = 1)
                            EText(draft.title[s.lang].ifBlank { draft.id }, style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                        }
                        StatusBadge(text = s["exam.hall.draft.cta"], tone = BadgeTone.Gold)
                    }
                }
            }
        }

        if (!state.guest) {
            // 我的考情速览条
            item(key = "stats-bar") {
                ECard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { nav.go(Route.ScoreRoute) },
                    padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EText(
                            text = if (state.takenCount > 0) {
                                s.format("exam.hall.stats.title", state.takenCount, state.passedCount)
                            } else {
                                s["exam.hall.stats.empty"]
                            },
                            style = TextStyles.Title,
                            color = t.colors.ink,
                            maxLines = 1,
                        )
                        state.latestScore?.let { sc ->
                            EText(
                                text = s.format("exam.hall.stats.latest", sc),
                                style = TextStyles.Micro,
                                color = t.colors.brandInk,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // exams_hero 方案 1 封面 Hero
            item(key = "exam-hero") {
                CoverHeroCard(
                    badge = s["exam.hall.hero.badge"],
                    title = s["exam.hall.hero.title"],
                    subtitle = s["exam.hall.hero.sub"],
                    actionLabel = s["exam.hall.hero.cta"],
                    onAction = {
                        if (firstPaper != null) nav.go(Route.ExamPrepRoute(firstPaper.id, "exam"))
                        else nav.go(Route.QuickCheckRoute())
                    },
                    tone = CoverHeroTone.Exam,
                )
            }
        } else {
            // 游客态：M-B6 公开摘要（不撞墙）
            item(key = "guest-hero") {
                CoverHeroCard(
                    badge = s["exam.hall.guest.hero.badge"],
                    title = s["exam.hall.guest.hero.title"],
                    subtitle = s["exam.hall.guest.hero.sub"],
                    actionLabel = s["exam.hall.guest.hero.cta"],
                    onAction = { nav.go(Route.QuickCheckRoute()) },
                    tone = CoverHeroTone.Exam,
                )
            }
            item(key = "guest-tip") {
                ECard(
                    modifier = Modifier.fillMaxWidth(),
                    background = t.colors.brandSoft,
                    borderColor = t.colors.brandSoft,
                    padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    EText(s["exam.hall.guest.tip"], style = TextStyles.Small, color = t.colors.brandInk)
                }
            }
        }

        // 全部上线考试标题 + 错题本快捷入口 + 分类筛选
        item(key = "list-header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(
                        text = s.format("exam.hall.section.all", filtered.size),
                        style = TextStyles.Title,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    EText(
                        text = s["exam.hall.mistakes"],
                        style = TextStyles.Micro,
                        color = t.colors.brandInk,
                        modifier = Modifier.clickable(role = Role.Button) { nav.go(Route.BookRoute("mistakes")) },
                        maxLines = 1,
                    )
                }
                if (!state.guest) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ExamHallFilter.entries, key = { it.name }) { chip ->
                            Chip(
                                text = s[chip.labelKey],
                                tone = if (chip == filter) ChipTone.Brand else ChipTone.Grey,
                                onClick = { filter = chip },
                            )
                        }
                    }
                }
            }
        }

        if (state.loaded && filtered.isEmpty()) {
            item(key = "empty") {
                EText(s["exam.hall.empty"], style = TextStyles.Body, color = t.colors.muted)
            }
        } else {
            items(filtered, key = { it.id }) { paper ->
                val meta = paper.durationMinutes?.let { min ->
                    s.format("exam.hall.meta", paper.questionCount, min)
                } ?: s.format("exam.hall.meta_q", paper.questionCount)
                val statusLabel = when {
                    paper.lastScore != null && paper.passed -> s.format("exam.hall.status.passed", paper.lastScore)
                    paper.lastScore != null -> s.format("exam.hall.status.done", paper.lastScore)
                    paper.kind == "mock" -> s["exam.hall.status.hot"]
                    else -> s["exam.hall.status.new"]
                }
                val statusTone = when {
                    paper.passed -> BadgeTone.Ok
                    paper.lastScore != null -> BadgeTone.Gold
                    paper.kind == "mock" -> BadgeTone.Danger
                    else -> BadgeTone.Brand
                }
                val actionLabel = if (paper.lastScore != null && !state.guest) {
                    s["exam.hall.action.report"]
                } else {
                    s["exam.hall.action.start"]
                }
                StyleACoverCard(
                    coverTag = "HSK ${paper.level}",
                    title = paper.title[s.lang].ifBlank { paper.id },
                    subtitle = meta,
                    coverTone = if (paper.kind == "mock") StyleACoverTone.Exam else StyleACoverTone.Brand,
                    statusLabel = statusLabel,
                    statusTone = statusTone,
                    actionLabel = actionLabel,
                    onClick = {
                        if (paper.lastScore != null && !state.guest) {
                            nav.go(Route.PaperReportRoute(paper.id))
                        } else {
                            nav.go(Route.ExamPrepRoute(paper.id, "exam"))
                        }
                    },
                )
            }
        }

        if (state.guest) {
            item(key = "guest-footer") {
                ECard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EText(s["exam.hall.guest.footer.title"], style = TextStyles.Title, color = t.colors.ink)
                        EText(s["exam.hall.guest.footer.sub"], style = TextStyles.Small, color = t.colors.muted)
                        PrimaryButton(
                            text = s["exam.hall.guest.footer.cta"],
                            onClick = { nav.go(Route.LoginRoute("save_progress")) },
                        )
                    }
                }
            }
        }
    }
}
