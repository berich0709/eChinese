package com.echinese.feature.practice.speaking

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.learning.CloudSpeakingScenarioDto
import com.echinese.core.data.learning.CloudSpeakingTurnDto
import com.echinese.core.designsystem.components.learner.LearnerFilterPill
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeakingScenarioHeader(
    categoryFilter: String,
    onCategoryChange: (String) -> Unit,
    visibleScenarios: List<CloudSpeakingScenarioDto>,
    activeScenario: CloudSpeakingScenarioDto,
    onSelectScenario: (String) -> Unit,
    hitWords: Set<String>,
) {
    val c = LocalTokens.current.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "all" to "learner.speaking.cat_all",
                "daily" to "learner.speaking.cat_daily",
                "travel" to "learner.speaking.cat_travel",
                "work" to "learner.speaking.cat_work",
            ).forEach { (cat, key) ->
                LearnerFilterPill(
                    text = str(key),
                    active = categoryFilter == cat,
                    small = true,
                    softActive = true,
                    onClick = { onCategoryChange(cat) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            visibleScenarios.forEach { sc ->
                LearnerFilterPill(
                    text = sc.title,
                    active = sc.id == activeScenario.id,
                    small = true,
                    onClick = { onSelectScenario(sc.id) },
                )
            }
        }

        LearnerSoftCard(gap = 8.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LearnerSoftTag(text = str("learner.speaking.badge"), tone = LearnerTagTone.Brand)
                if (activeScenario.level.isNotBlank()) {
                    LearnerSoftTag(text = activeScenario.level, tone = LearnerTagTone.Gold)
                }
            }
            EText(
                text = activeScenario.subtitle.ifBlank { activeScenario.title },
                style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = c.ink,
            )
            if (activeScenario.targetWords.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EText(text = str("learner.speaking.target_words"), style = TextStyles.Small, color = c.muted)
                    activeScenario.targetWords.forEach { w ->
                        val hit = w in hitWords
                        LearnerSoftTag(
                            text = if (hit) "✓ $w" else w,
                            tone = if (hit) LearnerTagTone.Green else LearnerTagTone.Neutral,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SpeakingChatBubbleRow(
    bubble: SpeakingBubbleUi,
    showPinyin: Boolean,
    showTrans: Boolean,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    val bg = if (bubble.fromAi) c.card else c.brandSoft
    val border = if (bubble.fromAi) c.line else c.infoBorder
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (bubble.fromAi) Arrangement.Start else Arrangement.End,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .clip(shape)
                .background(bg, shape)
                .border(1.dp, border, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showPinyin && bubble.pinyin.isNotBlank()) {
                EText(text = bubble.pinyin, style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), color = c.brand)
            }
            EText(text = bubble.hanzi, style = TextStyles.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold), color = c.ink)
            if (showTrans && bubble.translation.isNotBlank()) {
                EText(text = bubble.translation, style = TextStyles.Small.copy(fontSize = 12.sp), color = c.muted)
            }
        }
    }
}

@Composable
internal fun SpeakingReplyComposer(
    turn: CloudSpeakingTurnDto?,
    showHint: Boolean,
    onToggleHint: () -> Unit,
    typingMode: Boolean,
    onToggleTypingMode: () -> Unit,
    typedInput: String,
    onTypedInputChange: (String) -> Unit,
    submitting: Boolean,
    onSubmit: (String) -> Unit,
) {
    val c = LocalTokens.current.colors
    Column(
        modifier = Modifier.fillMaxWidth().background(c.card).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (turn != null && turn.hint.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LearnerPillCta(
                    text = str("learner.speaking.hint_btn"),
                    style = LearnerPillStyle.Outline,
                    onClick = onToggleHint,
                )
                if (showHint) {
                    EText(text = turn.hint, style = TextStyles.Small, color = c.brandInk, modifier = Modifier.weight(1f))
                }
            }
        }

        if (!typingMode && turn != null && turn.quickReplies.isNotEmpty()) {
            EText(text = str("learner.speaking.quick_label"), style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = c.muted)
            turn.quickReplies.forEach { hz ->
                val chipShape = RoundedCornerShape(LearnerRadiusMd)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(chipShape)
                        .background(c.brandSoft, chipShape)
                        .border(1.dp, c.infoBorder, chipShape)
                        .clickable(enabled = !submitting, role = Role.Button) { onSubmit(hz) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EIcon(EIcons.Mic, c.brand, size = 18.dp)
                    EText(text = hz, style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = c.ink, modifier = Modifier.weight(1f))
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val fieldShape = RoundedCornerShape(LearnerRadiusMd)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 42.dp)
                        .clip(fieldShape)
                        .background(c.sunken, fieldShape)
                        .border(1.dp, c.line, fieldShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (typedInput.isEmpty()) {
                        EText(text = str("learner.speaking.input_placeholder"), style = TextStyles.Small, color = c.muted)
                    }
                    BasicTextField(
                        value = typedInput,
                        onValueChange = onTypedInputChange,
                        singleLine = true,
                        textStyle = TextStyles.Body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.brand),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                LearnerPillCta(
                    text = str("learner.speaking.send"),
                    enabled = typedInput.isNotBlank() && !submitting,
                    onClick = { onSubmit(typedInput) },
                )
            }
        }

        Box(Modifier.clickable(role = Role.Button, onClick = onToggleTypingMode).padding(vertical = 2.dp)) {
            EText(
                text = str(if (typingMode) "learner.speaking.voice_mode" else "learner.speaking.type_mode"),
                style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = c.brand,
            )
        }
    }
}
