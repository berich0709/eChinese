package com.echinese.feature.practice.reviewtab

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerRadiusLg
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiSlots
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MistakeItemCard(
    entry: MistakeEntryUi,
    activeTab: Boolean,
    aiOpen: Boolean,
    onRetry: () -> Unit,
    onToggleAi: () -> Unit,
    onToggleMastered: () -> Unit,
) {
    val c = LocalTokens.current.colors
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val meaning = entry.meaning[explainLang].ifBlank { entry.meaning[s.lang] }

    LearnerSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val srcKey = when (entry.sourceKind) {
                    "exam" -> "learner.review.filter_exam"
                    "placement" -> "learner.review.filter_placement"
                    else -> "learner.review.filter_lesson"
                }
                LearnerSoftTag(text = str(srcKey), tone = LearnerTagTone.Brand)
                LearnerSoftTag(
                    text = s.format("learner.review.wrong_count_badge", entry.wrongCount),
                    tone = LearnerTagTone.Gold,
                )
                if (entry.consecutiveCorrect > 0) {
                    LearnerSoftTag(
                        text = s.format("learner.review.consecutive_badge", entry.consecutiveCorrect),
                        tone = LearnerTagTone.Green,
                    )
                }
            }
            EText(
                text = str(entry.outcomeKey),
                style = TextStyles.Small.copy(fontSize = 12.sp),
                color = c.muted,
            )
        }

        val wordShape = RoundedCornerShape(LearnerRadiusLg)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(wordShape)
                .background(c.bg, wordShape)
                .border(1.dp, c.lineSubtle, wordShape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EText(
                text = entry.hanzi,
                style = TextStyles.H2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = c.ink,
            )
            if (entry.pinyin.isNotBlank()) {
                EText(
                    text = entry.pinyin,
                    style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
                    color = c.brand,
                )
            }
            if (meaning.isNotBlank()) {
                EText(
                    text = meaning,
                    style = TextStyles.Small,
                    color = c.ink2,
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LearnerPillCta(
                text = str("learner.review.action_retry"),
                style = LearnerPillStyle.Soft,
                onClick = onRetry,
            )
            LearnerPillCta(
                text = if (aiOpen) str("learner.review.action_hide_ai") else str("learner.review.action_ask_ai"),
                style = LearnerPillStyle.Outline,
                onClick = onToggleAi,
            )
            LearnerPillCta(
                text = if (activeTab) str("learner.review.action_master") else str("learner.review.action_restore"),
                style = LearnerPillStyle.Outline,
                onClick = onToggleMastered,
            )
        }

        if (aiOpen) {
            val payload = remember(entry.id) {
                buildJsonObject {
                    put("pointId", entry.pointId)
                    put("word", entry.hanzi)
                    entry.questionId?.let { put("questionId", it) }
                    entry.lastWrongItemId?.let { put("lastWrongItemId", it) }
                    entry.attemptId?.let { put("attemptId", it) }
                    entry.courseId?.let { put("courseId", it) }
                    entry.contentVersion?.let { put("contentVersion", it) }
                    entry.lessonId?.let { put("lessonId", it) }
                }
            }
            AiSlot(slot = AiSlots.NOTEBOOK_ITEM, payload = payload)
        }
    }
}
