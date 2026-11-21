package com.echinese.interactions.speaking.record

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Palette
import com.echinese.core.model.content.MediaRef
import com.echinese.engine.step.api.StepHost

/** 截图 / 单测定位用的语义标记。 */
internal object RecordTags {
    const val Panel = "record.panel"
    const val Appeal = "record.appeal"
    const val AppealSent = "record.appeal.sent"

    fun char(index: Int): String = "record.char.$index"
}

/** 点开一个问题字时面板要显示的数据：字、拼音、问题（带声调字段）。 */
internal data class RecordCharPanel(
    val index: Int,
    val char: String,
    val pinyin: String?,
    val issue: RecordIssue,
)

/** 问题说明文案的选择结果：[key] 来自文案表，[args] 是 {0} / {1} 的替换值。 */
internal data class IssueNote(val key: String, val args: List<Any> = emptyList())

/**
 * 问题说明文案（三语模板）的选择：
 * - tone 有 expectedTone / heardTone 时用带数字的句子，缺字段时退回「声调不准」；
 * - initial / final / fluency 各自一句；
 * - 不认识的类型没有说明，只保留拼音、标准音和申诉。
 */
internal fun RecordIssue.note(): IssueNote? = when (kind) {
    RecordIssueKind.Tone ->
        if (expectedTone != null && heardTone != null) {
            IssueNote("speaking.record.issue.tone.detail", listOf(expectedTone, heardTone))
        } else {
            IssueNote("speaking.record.issue.tone.plain")
        }
    RecordIssueKind.Initial -> IssueNote("speaking.record.issue.initial.detail")
    RecordIssueKind.Final -> IssueNote("speaking.record.issue.final.detail")
    RecordIssueKind.Fluency -> IssueNote("speaking.record.issue.fluency.detail")
    RecordIssueKind.Unknown -> null
}

/** 问题字颜色：声调红、声母 / 韵母橙、流利度灰（不认识的类型也按灰处理，不装作知道原因）。 */
internal fun issueColor(kind: RecordIssueKind, colors: Palette): Color = when (kind) {
    RecordIssueKind.Tone -> colors.bad
    RecordIssueKind.Initial, RecordIssueKind.Final -> colors.flame
    RecordIssueKind.Fluency, RecordIssueKind.Unknown -> colors.muted
}

/**
 * 逐字反馈小面板：字 + 拼音 + 问题说明 + 标准音 / 慢速 + 「我读对了」。
 * 面板跟在句子卡片下方（不是全屏弹层），低端机不需要额外的遮罩和动画；
 * 申诉成功后原地显示「已提交，老师会复核」，按钮消失，避免重复提交。
 *
 * 标准音按单字走 TTS（内容里的 `tts:` 约定）；慢速是同一段语音的 0.6×。
 */
@Composable
internal fun RecordIssuePanel(
    panel: RecordCharPanel,
    host: StepHost,
    appealed: Boolean,
    onAppeal: () -> Unit,
    onDismiss: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val accent = issueColor(panel.issue.kind, t.colors)
    val audio = remember(panel.char) { MediaRef("tts:${panel.char}") }
    val note = panel.issue.note()

    ECard(
        modifier = Modifier.fillMaxWidth().testTag(RecordTags.Panel),
        borderColor = accent,
        radius = t.radii.xl,
        padding = PaddingValues(t.spacing.md),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CharTile(panel.char, accent)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    panel.pinyin?.let { pinyin ->
                        EText(pinyin, style = TextStyles.Pinyin, color = t.colors.brandInk, maxLines = 1)
                    }
                    panel.issue.kind.labelKey?.let { key ->
                        EText(str(key), style = TextStyles.Micro, color = accent, maxLines = 1)
                    }
                }
                IconButton(
                    icon = EIcons.X,
                    contentDescription = str("speaking.record.panel.close"),
                    onClick = onDismiss,
                    tint = t.colors.muted,
                )
            }
            if (note != null) {
                Spacer(Modifier.height(t.spacing.sm))
                EText(
                    text = strings.format(note.key, *note.args.toTypedArray()),
                    style = TextStyles.Body,
                    color = t.colors.ink2,
                )
            }
            Spacer(Modifier.height(t.spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                SmallButton(
                    text = str("speaking.record.play_standard"),
                    onClick = { host.audio.play(audio, 1f) },
                    primary = true,
                )
                SmallButton(
                    text = str("speaking.record.slow"),
                    onClick = { host.audio.play(audio, 0.6f) },
                )
            }
            Spacer(Modifier.height(t.spacing.md))
            if (appealed) {
                Row(
                    modifier = Modifier.testTag(RecordTags.AppealSent),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EIcon(EIcons.Check, tint = t.colors.okDark, size = 16.dp)
                    EText(
                        text = str("speaking.record.appeal.sent"),
                        style = TextStyles.Small,
                        color = t.colors.okDark,
                    )
                }
            } else {
                SmallButton(
                    text = str("speaking.record.appeal"),
                    onClick = onAppeal,
                    modifier = Modifier.testTag(RecordTags.Appeal),
                    primary = true,
                )
            }
        }
    }
}

@Composable
private fun CharTile(char: String, accent: Color) {
    val t = LocalTokens.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(t.radii.md))
            .background(t.colors.bg),
        contentAlignment = Alignment.Center,
    ) {
        EText(char, style = TextStyles.HanziS, color = accent, maxLines = 1)
    }
}
