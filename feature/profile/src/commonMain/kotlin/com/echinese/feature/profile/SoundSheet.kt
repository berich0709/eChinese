package com.echinese.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 「我的」→「声音与震动」面板：音效、震动两个开关，写回 UserSettings.soundOn / hapticsOn。
 * 开关只向上回调，不读仓库；面板不关闭，设置流回推后开关状态立即更新。
 */
@Composable
internal fun SoundSheet(
    soundOn: Boolean,
    hapticsOn: Boolean,
    onDismiss: () -> Unit,
    onSoundOn: (Boolean) -> Unit,
    onHapticsOn: (Boolean) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = strings["profile.sound.title"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            SoundToggleRow(
                title = strings["profile.sound.effects"],
                description = strings["profile.sound.effects_desc"],
                checked = soundOn,
                onCheckedChange = onSoundOn,
            )
            SoundToggleRow(
                title = strings["profile.sound.haptics"],
                description = strings["profile.sound.haptics_desc"],
                checked = hapticsOn,
                onCheckedChange = onHapticsOn,
            )
        }
    }
}

/** 一行开关：标题 + 灰色说明 + 右侧开关；整行可点（语义是 Switch）。 */
@Composable
private fun SoundToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    ECard(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(source)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        borderColor = t.colors.line,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(ROW_GAP),
            ) {
                EText(
                    text = title,
                    style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = description,
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 3,
                )
            }
            ToggleTrack(checked)
        }
    }
}

/** 开关轨道：品牌色 / 灰色 + 白色滑块。designsystem 没有 Switch，这里按 token 画一个最小实现（见执行报告）。 */
@Composable
private fun ToggleTrack(checked: Boolean) {
    val t = LocalTokens.current
    val trackShape = RoundedCornerShape(TRACK_HEIGHT / 2)
    Box(
        modifier = Modifier
            .width(TRACK_WIDTH)
            .height(TRACK_HEIGHT)
            .clip(trackShape)
            .background(if (checked) t.colors.brand else t.colors.line),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(THUMB_INSET)
                .size(THUMB_SIZE)
                .clip(CircleShape)
                .background(if (checked) t.colors.onBrand else t.colors.card),
        )
    }
}

private val ROW_GAP = 2.dp
private val TRACK_WIDTH = 46.dp
private val TRACK_HEIGHT = 28.dp
private val THUMB_SIZE = 22.dp
private val THUMB_INSET = 3.dp
