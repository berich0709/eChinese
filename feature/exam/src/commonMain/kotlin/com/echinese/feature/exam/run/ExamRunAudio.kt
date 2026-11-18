package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.StemBlock
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.step.api.StepHost

private const val DISABLED_ALPHA = 0.6f

/**
 * 题组材料音频条（原型 .once）：次数未用完时整条可点，播放前先记 [ExamSession.onAudioPlayed] 再交给宿主播放。
 * 次数用完（或交卷后）整条禁用并显示「音频只能播放一次」。
 */
@Composable
internal fun ExamAudioBar(
    block: StemBlock,
    groupId: String,
    session: ExamSession,
    host: StepHost,
) {
    val ref = remember(block) { materialAudioRef(block) } ?: return
    val t = LocalTokens.current
    val s = LocalStrings.current
    val canPlay = session.canPlayAudio(groupId)
    val shape = RoundedCornerShape(t.radii.md)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (canPlay) t.colors.examSoft else t.colors.examSoft.copy(alpha = DISABLED_ALPHA), shape)
            .clickable(enabled = canPlay) {
                session.onAudioPlayed(groupId)
                host.audio.play(ref)
            }
            .padding(horizontal = t.spacing.md, vertical = t.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(EIcons.Speaker, if (canPlay) t.colors.exam2 else t.colors.muted, size = 24.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(
                text = s["exam.run.audio_once"],
                style = TextStyles.Small.copy(fontWeight = FontWeight.Bold),
                color = if (canPlay) t.colors.exam2 else t.colors.muted,
                maxLines = 1,
            )
            EText(
                text = s[if (canPlay) "exam.run.audio_play" else "exam.run.audio_used"],
                style = TextStyles.Micro,
                color = t.colors.muted,
                maxLines = 1,
            )
        }
    }
}
