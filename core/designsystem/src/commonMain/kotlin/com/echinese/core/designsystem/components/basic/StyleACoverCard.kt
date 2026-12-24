package com.echinese.core.designsystem.components.basic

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/** Style A 封面色板语义（对应课程分级 / 模考类型）。 */
enum class StyleACoverTone { Brand, Exam, Ok, Warm }

/**
 * Figma v6 课程广场与模考大厅通用的 Style A 封面卡片（M-B4 / M-B5 / R-14 / R-15）：
 * 左侧带 16:9 比例的水粉氛围封面缩略块（含角标），右侧呈现状态标签、标题、副说明与标签组。
 */
@Composable
fun StyleACoverCard(
    coverTag: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverTone: StyleACoverTone = StyleACoverTone.Brand,
    statusLabel: String? = null,
    statusTone: BadgeTone = BadgeTone.Brand,
    onStatusClick: (() -> Unit)? = null,
    meta: String? = null,
    actionLabel: String? = null,
) {
    val t = LocalTokens.current
    val c = t.colors
    val (scrim, accent, glow) = when (coverTone) {
        StyleACoverTone.Brand -> Triple(c.exam, c.brand, c.gold)
        StyleACoverTone.Exam -> Triple(c.exam, c.exam2, c.gold)
        StyleACoverTone.Ok -> Triple(c.brandDark, c.ok, c.goldSoft)
        StyleACoverTone.Warm -> Triple(c.brandDark, c.flame, c.gold)
    }

    ECard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        padding = PaddingValues(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左侧 16:9 视觉封面缩略块
            Box(
                Modifier
                    .width(96.dp)
                    .height(60.dp)
                    .clip(RoundedCornerShape(t.radii.md)),
                contentAlignment = Alignment.BottomStart,
            ) {
                StyleAGouacheArtwork(scrim = scrim, accent = accent, glow = glow)
                Box(
                    Modifier
                        .padding(6.dp)
                        .clip(RoundedCornerShape(t.radii.xs))
                        .background(scrim.copy(alpha = 0.72f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    EText(coverTag, style = TextStyles.Micro, color = c.onBrand, maxLines = 1)
                }
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!statusLabel.isNullOrBlank()) {
                        if (onStatusClick != null) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(t.radii.pill))
                                    .clickable(role = Role.Button, onClick = onStatusClick),
                            ) {
                                StatusBadge(text = statusLabel, tone = statusTone)
                            }
                        } else {
                            StatusBadge(text = statusLabel, tone = statusTone)
                        }
                    } else if (!meta.isNullOrBlank()) {
                        EText(meta, style = TextStyles.Micro, color = c.muted, maxLines = 1)
                    }
                    if (!actionLabel.isNullOrBlank()) {
                        EText(actionLabel, style = TextStyles.Micro, color = c.brandInk, maxLines = 1)
                    } else {
                        EIcon(EIcons.ChevR, c.muted, size = 16.dp)
                    }
                }
                EText(title, style = TextStyles.Title, color = c.ink, maxLines = 2)
                if (subtitle.isNotBlank()) {
                    EText(subtitle, style = TextStyles.Small, color = c.muted, maxLines = 2)
                }
                if (!statusLabel.isNullOrBlank() && !meta.isNullOrBlank()) {
                    EText(meta, style = TextStyles.Micro, color = c.muted, maxLines = 1)
                }
            }
        }
    }
}
