package com.echinese.feature.learn.speak

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.SectionTitle
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.launch

/** 「情景对话」分区在 LazyColumn 里的下标（0 是 AI 卡）：AI 卡的按钮滚到这里。 */
private const val ScenariosIndex = 1

/**
 * 口语 Tab：页头（标题 + 级别 ⇄）+ AI 陪练卡 + 按话题分组的情景对话列表。
 *
 * 整页只读 [SpeakUiState]；点情景对话由壳层拼 LessonRoute（播放 dialogue 环节），
 * 自由对话一期只弹「即将上线」；没有目标时整页一张引导卡。
 */
@Composable
internal fun SpeakScreen(
    state: SpeakUiState,
    onLevel: (Int) -> Unit,
    onDialogue: (String) -> Unit,
    onGoal: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    var toast by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        when {
            !state.loaded -> Unit
            state.goalMissing -> SpeakGoalGuide(Modifier.align(Alignment.Center), onGoal)
            else -> Column(Modifier.fillMaxSize()) {
                SpeakHeader(state = state, onLevel = onLevel)
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = listState,
                    contentPadding = PaddingValues(
                        start = t.spacing.page,
                        end = t.spacing.page,
                        top = t.spacing.sm,
                        bottom = t.spacing.xxl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.md),
                ) {
                    item(key = "ai") {
                        AiTutorCard(
                            onFreeTalk = { toast = true },
                            onScenarioTalk = {
                                scope.launch {
                                    // 低端机 / 省流量时直接跳到列表，不做滚动动画（AGENTS 动效分级）。
                                    if (motion == MotionLevel.Off) {
                                        listState.scrollToItem(ScenariosIndex)
                                    } else {
                                        listState.animateScrollToItem(ScenariosIndex)
                                    }
                                }
                            },
                        )
                    }
                    item(key = "scenarios") { SectionTitle(s["speak.scenarios"]) }
                    if (state.topics.isEmpty()) {
                        item(key = "empty") { SpeakEmpty(text = s["speak.empty"]) }
                    } else {
                        items(state.topics, key = { topic -> topic.id }) { topic ->
                            SpeakTopicCard(topic = topic, onDialogue = onDialogue)
                        }
                    }
                }
            }
        }
        Toast(message = s["speak.ai.soon"], visible = toast, onDismiss = { toast = false })
    }
}

/** 页头：标题 + 级别切换（⇄，默认目标级别）；下面一句页面说明。 */
@Composable
private fun SpeakHeader(state: SpeakUiState, onLevel: (Int) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth().padding(horizontal = t.spacing.page)) {
        Row(
            Modifier.fillMaxWidth().padding(top = t.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            EText(
                text = s["speak.title"],
                modifier = Modifier.weight(1f),
                style = TextStyles.PageTitle,
                color = t.colors.ink,
                maxLines = 1,
            )
            if (state.levels.isNotEmpty()) {
                Chip(
                    text = s.format("speak.level", state.level),
                    tone = ChipTone.Prem,
                    icon = EIcons.Sync,
                    onClick = { onLevel(nextSpeakLevel(state.levels, state.level)) },
                )
            }
        }
        EText(
            text = s["speak.subtitle"],
            modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xs),
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 2,
        )
    }
}

/** AI 陪练卡：标题 + 一句说明 + 两个按钮（自由对话一期只弹「即将上线」，情景对话滚到列表）。 */
@Composable
private fun AiTutorCard(onFreeTalk: () -> Unit, onScenarioTalk: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.card,
        borderColor = t.colors.brand,
        background = t.colors.brandSoft,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                Box(
                    Modifier.size(AiIconBox).clip(RoundedCornerShape(t.radii.lg)).background(t.colors.card),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(EIcons.Spark, t.colors.brand, size = AiIconSize)
                }
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    EText(
                        text = s["speak.ai.title"],
                        style = TextStyles.Title,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    EText(
                        text = s["speak.ai.sub"],
                        style = TextStyles.Small,
                        color = t.colors.brandInk,
                        maxLines = 2,
                    )
                }
            }
            // 两个按钮上下排：印尼语 / 英语文案比中文长，并排会把按钮字挤成省略号。
            LineButton(
                text = s["speak.ai.free"],
                onClick = onFreeTalk,
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
            )
            PrimaryButton(
                text = s["speak.ai.scenario"],
                onClick = onScenarioTalk,
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
            )
        }
    }
}

private val AiIconBox = 44.dp
private val AiIconSize = 24.dp
