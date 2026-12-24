package com.echinese.feature.learn.study

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerRadiusSm
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * Web Learner 工作台抽屉：今日节奏（双 KPI + 7 日曜日方块）、学习资产与工具书快捷入口、本阶段路线、学习偏好与同步。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeWorkbenchSection(
    state: LearnerHomeUiState,
    online: Boolean,
    nav: Navigator,
    onDismissSheet: () -> Unit = {},
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current

    LearnerSurfaceCard {
        LearnerSectionHead(
            title = str("learner.home.rhythm_title"),
            trailing = if (state.hasAnyActivity) {
                {
                    LearnerSoftTag(
                        text = s.format("learner.home.week_footprint", state.activeDaysCount),
                        tone = LearnerTagTone.Brand,
                    )
                }
            } else {
                null
            },
        )
        if (!state.hasAnyActivity) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EText(
                    text = str("learner.home.zero_record_title"),
                    style = TextStyles.Body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                )
                EText(
                    text = str("learner.home.zero_record_subtitle"),
                    style = TextStyles.Small,
                    color = c.muted,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                KpiBox(
                    value = "${state.todayLessons} / ${state.dailyGoalTarget}",
                    label = s.format("learner.home.today_lessons", state.todayLessons),
                    modifier = Modifier.weight(1f),
                )
                val secondVal = if (state.todayMinutes > 0) "${state.todayMinutes}m" else state.totalCompletedLessons.toString()
                val secondLabel = if (state.todayMinutes > 0) {
                    s.format("learner.home.today_minutes", state.todayMinutes)
                } else {
                    str("learner.home.completed_lessons")
                }
                KpiBox(
                    value = secondVal,
                    label = secondLabel,
                    modifier = Modifier.weight(1f),
                )
            }
            if (state.footprint.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    state.footprint.forEach { day ->
                        FootprintDaySquare(day = day, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    LearnerSurfaceCard {
        LearnerSectionHead(title = str("learner.home.assets_title"))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LearnerPillCta(
                text = str("learner.home.slide_review"),
                style = LearnerPillStyle.Soft,
                onClick = {
                    onDismissSheet()
                    nav.go(Route.MicroReviewRoute)
                },
            )
            LearnerPillCta(
                text = str("learner.vocab.title") + " · " + s.format("learner.home.asset_vocab_val", state.savedVocabCount),
                style = LearnerPillStyle.Soft,
                onClick = {
                    onDismissSheet()
                    nav.go(Route.VocabBookRoute)
                },
            )
            LearnerPillCta(
                text = str("learner.home.mistakes_cta") + " · " + s.format("learner.home.asset_mistakes_val", state.activeMistakeCount),
                style = LearnerPillStyle.Soft,
                onClick = {
                    onDismissSheet()
                    nav.go(Route.MistakesRoute())
                },
            )
            LearnerPillCta(
                text = str("learner.home.speaking_badge"),
                style = LearnerPillStyle.Outline,
                onClick = {
                    onDismissSheet()
                    nav.go(Route.SpeakingHubRoute("coffee"))
                },
            )
            LearnerPillCta(
                text = str("learner.home.asset_bookshelf"),
                style = LearnerPillStyle.Outline,
                onClick = {
                    onDismissSheet()
                    nav.go(Route.BookRoute("pinyin"))
                },
            )
        }
    }

    val roadmapDone = (if (state.step1Done) 1 else 0) + (if (state.step2Done) 1 else 0) + (if (state.step3Done) 1 else 0)
    LearnerSurfaceCard {
        LearnerSectionHead(
            title = str("learner.home.roadmap_title"),
            trailing = {
                EText(
                    text = "$roadmapDone / 3",
                    style = TextStyles.Small.copy(fontSize = 12.sp),
                    color = c.muted,
                )
            },
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RoadmapItemRow(number = 1, done = state.step1Done, text = str("learner.home.roadmap_step1"))
            RoadmapItemRow(number = 2, done = state.step2Done, text = str("learner.home.roadmap_step2"))
            RoadmapItemRow(number = 3, done = state.step3Done, text = str("learner.home.roadmap_step3"))
        }
    }

    LearnerSurfaceCard {
        EText(
            text = str("learner.home.sync_title"),
            style = TextStyles.H2.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = c.ink,
        )
        val explainText = when {
            state.explainFollowUi -> str("learner.home.explain_follow_ui")
            state.explainLang == Langs.ZH -> str("learner.home.explain_zh")
            state.explainLang == Langs.EN -> str("learner.home.explain_en")
            else -> str("learner.home.explain_id")
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            KvRow(label = str("learner.home.explain_label")) {
                EText(
                    text = explainText,
                    style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                )
            }
            KvRow(label = str("learner.home.sync_label")) {
                val (syncText, syncTone) = when {
                    !online -> str("learner.home.sync_offline") to LearnerTagTone.Gold
                    state.signedIn -> str("learner.home.sync_online") to LearnerTagTone.Green
                    else -> str("learner.home.sync_signin") to LearnerTagTone.Gold
                }
                LearnerSoftTag(text = syncText, tone = syncTone)
            }
        }
        if (!state.signedIn) {
            LearnerPillCta(
                text = str("learner.home.signin_register"),
                style = LearnerPillStyle.Soft,
                onClick = {
                    onDismissSheet()
                    nav.go(Route.LoginRoute())
                },
            )
        }
    }
}

@Composable
private fun KpiBox(value: String, label: String, modifier: Modifier = Modifier) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    Column(
        modifier = modifier
            .clip(shape)
            .background(c.sunken, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EText(
            text = value,
            style = TextStyles.H2.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = c.ink,
        )
        EText(
            text = label,
            style = TextStyles.Small.copy(fontSize = 12.sp),
            color = c.muted,
        )
    }
}

@Composable
private fun FootprintDaySquare(day: FootprintDayUi, modifier: Modifier = Modifier) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusSm)
    val (bg, borderColor, fg) = when {
        day.active -> Triple(c.brand, c.brand, c.onBrand)
        day.isToday -> Triple(c.goldSoft, c.gold, c.goldDark)
        else -> Triple(c.sunken, c.sunken, c.muted)
    }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 34.dp)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = str("learner.home.weekday.${day.weekdayIndex}"),
            style = TextStyles.Small.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun RoadmapItemRow(number: Int, done: Boolean, text: String) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.sunken, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (done) c.okBg else c.card, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (done) {
                EIcon(EIcons.Check, c.okDark, size = 14.dp)
            } else {
                EText(
                    text = number.toString(),
                    style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = c.muted,
                )
            }
        }
        EText(
            text = text,
            modifier = Modifier.weight(1f),
            style = TextStyles.Small.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = c.ink,
        )
    }
}

@Composable
private fun KvRow(label: String, trailing: @Composable () -> Unit) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.sunken, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        EText(
            text = label,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = TextStyles.Small.copy(fontSize = 12.sp),
            color = c.muted,
        )
        trailing()
    }
}
