package com.echinese.interactions.cards.dialogue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens

/** 顶部开关行：拼音 / 翻译（开关）、全文连播、0.6× 慢速。 */
@Composable
internal fun DialogueToggles(
    state: DialogueUiState,
    hasAudio: Boolean,
    onTogglePinyin: () -> Unit,
    onToggleTranslation: () -> Unit,
    onTogglePlayAll: () -> Unit,
    onToggleSlow: () -> Unit,
) {
    val t = LocalTokens.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Chip(
            text = str(if (state.pinyinVisible) "cards.dialogue.pinyin_on" else "cards.dialogue.pinyin_off"),
            tone = if (state.pinyinVisible) ChipTone.Brand else ChipTone.Grey,
            onClick = onTogglePinyin,
            modifier = Modifier.testTag(DialogueTags.PinyinToggle),
        )
        Chip(
            text = str(if (state.translationVisible) "cards.dialogue.translation_on" else "cards.dialogue.translation_off"),
            tone = if (state.translationVisible) ChipTone.Brand else ChipTone.Grey,
            onClick = onToggleTranslation,
            modifier = Modifier.testTag(DialogueTags.TranslationToggle),
        )
        Spacer(Modifier.weight(1f))
        Chip(
            text = str("cards.dialogue.play_all"),
            tone = if (state.playingAll) ChipTone.Brand else ChipTone.Grey,
            onClick = if (hasAudio) onTogglePlayAll else null,
            modifier = Modifier.testTag(DialogueTags.PlayAll),
        )
        Chip(
            text = str("cards.dialogue.slow"),
            tone = if (state.slow) ChipTone.Brand else ChipTone.Grey,
            onClick = onToggleSlow,
            modifier = Modifier.testTag(DialogueTags.Slow),
        )
    }
}
