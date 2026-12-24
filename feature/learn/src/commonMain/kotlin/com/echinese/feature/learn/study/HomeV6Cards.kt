package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/** Figma R-01：今日 3 分钟微复习条件任务卡（挂在 Hero 下方，右上直达错题本）。 */
@Composable
internal fun MicroReviewBannerCard(dueCount: Int, nav: Navigator) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { nav.go(Route.MicroReviewRoute("due")) },
        raised = true,
        padding = PaddingValues(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(t.radii.md))
                    .background(t.colors.goldSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Bolt, t.colors.goldDark, size = 20.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                EText(s["learn.v6.micro.title"], style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                EText(
                    text = if (dueCount > 0) {
                        s.format("learn.v6.micro.sub", dueCount)
                    } else {
                        s["learn.v6.micro.sub_ready"]
                    },
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusBadge(text = s["learn.v6.micro.action"], tone = BadgeTone.Brand)
                EText(
                    text = s["learn.v6.mistakes.link"],
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    modifier = Modifier.clickable(role = Role.Button) { nav.go(Route.BookRoute("mistakes")) },
                    maxLines = 1,
                )
            }
        }
    }
}

/** Figma M-B1 / M-B1b：本课生词速听横向卡片列。 */
@Composable
internal fun VocabQuickListenSection(
    items: List<HomeVocabItem>,
    workMode: Boolean,
    nav: Navigator,
) {
    if (items.isEmpty()) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(
                text = s[if (workMode) "learn.v6.vocab.work_title" else "learn.v6.vocab.title"],
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = s["learn.v6.vocab.all"],
                style = TextStyles.Micro,
                color = t.colors.brandInk,
                modifier = Modifier.clickable(role = Role.Button) { nav.go(Route.BookRoute("words")) },
                maxLines = 1,
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.pointId }) { word ->
                ECard(
                    modifier = Modifier.width(126.dp),
                    onClick = { nav.go(Route.PointRoute(word.pointId)) },
                    raised = true,
                    padding = PaddingValues(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EText(word.pinyin, style = TextStyles.Micro, color = t.colors.muted, maxLines = 1)
                            EIcon(EIcons.Speaker, t.colors.brand, size = 14.dp)
                        }
                        EText(word.hanzi, style = TextStyles.HanziS, color = t.colors.ink, maxLines = 1)
                        EText(
                            text = word.meaning[explainLang].ifBlank { word.meaning[s.lang] },
                            style = TextStyles.Micro,
                            color = t.colors.muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Figma M-B1 / M-B2：今日节奏 + 学考衔接（AI 随身私教统一收归「探索」Tab，避免与首页重叠）。 */
@Composable
internal fun HomeV6SupportDeck(
    state: StudyHomeUiState,
    extras: HomeV6Extras,
    nav: Navigator,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val activeDaysCount = extras.weekActiveDays.count { it }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ECard(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EText(s["learn.v6.rhythm.title"], style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                    EText(
                        s.format("learn.v6.rhythm.active", activeDaysCount),
                        style = TextStyles.Micro,
                        color = t.colors.brandInk,
                        maxLines = 1,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { day ->
                        val active = extras.weekActiveDays.getOrNull(day - 1) == true
                        Box(
                            Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(t.radii.sm))
                                .background(if (active) t.colors.brand else t.colors.bg)
                                .border(
                                    1.dp,
                                    if (active) t.colors.brand else t.colors.line,
                                    RoundedCornerShape(t.radii.sm),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            EText(
                                text = s["learn.v6.day.$day"],
                                style = TextStyles.Micro,
                                color = if (active) t.colors.onBrand else t.colors.muted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        ECard(
            modifier = Modifier.fillMaxWidth(),
            onClick = { nav.go(Route.BookRoute("papers")) },
            raised = true,
            padding = PaddingValues(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    EText(s["learn.v6.bridge.title"], style = TextStyles.Title, color = t.colors.ink, maxLines = 1)
                    EText(
                        text = extras.latestExamScore?.let { s.format("learn.v6.bridge.score", it) }
                            ?: s["learn.v6.bridge.sub"],
                        style = TextStyles.Micro,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusBadge(text = s["learn.v6.bridge.action"], tone = BadgeTone.Exam)
            }
        }
    }
}
