package com.echinese.feature.learn.speak

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode

/**
 * 一个话题组：话题名 + 组内总时长，下面是这一话题下的情景对话行。
 * 组标题与场景说明来自数据（按界面语言取），「跟读」是界面文案。
 */
@Composable
internal fun SpeakTopicCard(topic: SpeakTopicUi, onDialogue: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = s.lang
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                EText(
                    text = topic.title[lang],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                if (topic.minutes > 0) {
                    EText(
                        text = s.format("speak.topic.minutes", topic.minutes),
                        style = TextStyles.Micro,
                        color = t.colors.goldDark,
                        maxLines = 1,
                    )
                }
            }
            topic.dialogues.forEachIndexed { index, dialogue ->
                if (index > 0) SpeakDivider()
                SpeakDialogueRow(
                    dialogue = dialogue,
                    lang = lang,
                    onClick = { onDialogue(dialogue.lessonId) },
                )
            }
        }
    }
}

/** 一条情景对话：麦克风图标 + 课名 + 场景说明 + 「跟读」标签，点整行进课时播放器。 */
@Composable
private fun SpeakDialogueRow(dialogue: SpeakDialogueUi, lang: LangCode, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        Box(
            Modifier.size(RowIconBox).clip(RoundedCornerShape(t.radii.md)).background(t.colors.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(EIcons.Mic, t.colors.brand, size = RowIconSize)
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = dialogue.title[lang],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                    color = t.colors.ink,
                    maxLines = 2,
                )
                EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
            }
            val scene = dialogue.scene[lang]
            if (scene.isNotBlank()) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    EText(
                        text = scene,
                        modifier = Modifier.weight(1f),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 2,
                    )
                    Chip(text = s["speak.row.shadow"], tone = ChipTone.Brand)
                }
            }
        }
    }
}

@Composable
private fun SpeakDivider() {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
}

/** 空态：一句话居中（这一级还没有对话）。 */
@Composable
internal fun SpeakEmpty(text: String) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().padding(t.spacing.xxl), contentAlignment = Alignment.Center) {
        EText(
            text = text,
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}

/** 没有目标：一张引导卡去设定目标（目标级别决定默认展示哪一级）。 */
@Composable
internal fun SpeakGoalGuide(modifier: Modifier, onGoal: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        onClick = onGoal,
        radius = t.radii.card,
        padding = PaddingValues(t.spacing.xxl),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(GuideIconSize).clip(CircleShape).background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(EIcons.Mic, t.colors.brand, size = GuideIconSize / 2)
            }
            EText(
                text = s["speak.no_goal.title"],
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.lg),
                style = TextStyles.H1,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            EText(
                text = s["speak.no_goal.sub"],
                modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            PrimaryButton(
                text = s["speak.no_goal.action"],
                onClick = onGoal,
                modifier = Modifier.padding(top = t.spacing.xl),
            )
        }
    }
}

private val RowIconBox = 36.dp
private val RowIconSize = 18.dp
private val GuideIconSize = 72.dp
