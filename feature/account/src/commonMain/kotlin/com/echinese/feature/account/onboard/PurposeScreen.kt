package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.study.Purpose

/**
 * 首次使用第一步：为什么学中文（考级 / 职场 / 日常生活，最多 3 项，第一项为主）。
 *
 * 只读 [PurposeUiState]；点卡片把目的 id 交给 [onToggle]，顺序由 [PurposeUiState.toggle] 维护。
 * 卡片是纸墨样式（原型 .opt）：未选 = 纸底细描边，已选 = 墨绿描边 + 浅绿底 + 左侧圆形序号。
 * 颜色 / 圆角 / 间距全部来自 LocalTokens；标题与说明来自 OnboardStrings。
 */
@Composable
internal fun PurposeScreen(
    state: PurposeUiState,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        EText(
            text = strings["account.onboard.purpose.subtitle"],
            style = TextStyles.Small,
            color = t.colors.muted,
        )
        Spacer(Modifier.height(t.spacing.xs))
        Purpose.ALL.forEach { purpose ->
            PurposeCard(
                purpose = purpose,
                order = state.orderOf(purpose),
                onClick = { onToggle(purpose) },
            )
        }
        if (state.limitHit) {
            EText(
                text = strings["account.onboard.purpose.limit"],
                modifier = Modifier.padding(top = t.spacing.xs),
                style = TextStyles.Small,
                color = t.colors.bad,
            )
        }
    }
}

@Composable
private fun PurposeCard(purpose: String, order: Int, onClick: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val selected = order > 0
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        borderColor = if (selected) t.colors.brand else t.colors.line,
        background = if (selected) t.colors.brandSoft else t.colors.card,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            // 原型 .opt .no：已选是墨绿实心圆 + 顺序号，未选是空描边圆。
            Box(
                Modifier
                    .size(ORDER_BADGE)
                    .clip(CircleShape)
                    .background(if (selected) t.colors.brand else t.colors.card),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    EText(
                        text = order.toString(),
                        style = TextStyles.Small,
                        color = t.colors.onBrand,
                        maxLines = 1,
                    )
                } else {
                    EIcon(purposeIcon(purpose), t.colors.muted, size = PURPOSE_ICON)
                }
            }
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = strings["account.onboard.purpose.$purpose"],
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 2,
                )
                EText(
                    text = strings["account.onboard.purpose.${purpose}_hint"],
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 2,
                )
            }
        }
    }
}

/** 每个目的一个图标：考级用靶心、职场用楼房、日常生活用地球（出行 / 日常交流）。 */
private fun purposeIcon(purpose: String): ImageVector = when (purpose) {
    Purpose.WORK -> EIcons.Building
    Purpose.DAILY -> EIcons.Globe
    else -> EIcons.Target
}

private val PURPOSE_ICON = 20.dp
private val ORDER_BADGE = 28.dp
