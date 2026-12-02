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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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

/**
 * 首次使用第二步（产品设计 v1 / sop/21 第 05 节）：「完全零基础吗」二选一。
 *
 * 零基础 → 跳过定级测试、级别写 HSK 1，结果页推荐先看拼音表再上第一课；
 * 学过一些 → 进入目标页，之后照常做定级测试。两张卡都是直接动作，没有额外的「继续」按钮。
 */
@Composable
internal fun ZeroBasisEntry(
    onZeroBasis: () -> Unit,
    onSomeBasics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.page),
    ) {
        Spacer(Modifier.height(t.spacing.sm))
        EText(
            text = strings["account.onboard.zero.title"],
            style = TextStyles.SerifDisplay,
            color = t.colors.ink,
        )
        Spacer(Modifier.height(t.spacing.sm))
        EText(
            text = strings["account.onboard.zero.subtitle"],
            style = TextStyles.Body,
            color = t.colors.muted,
        )
        Spacer(Modifier.height(t.spacing.lg))
        ZeroBasisCard(
            icon = EIcons.Tone,
            title = strings["account.onboard.zero.option.zero"],
            hint = strings["account.onboard.zero.option.zero_hint"],
            onClick = onZeroBasis,
        )
        Spacer(Modifier.height(t.spacing.sm))
        ZeroBasisCard(
            icon = EIcons.Book,
            title = strings["account.onboard.zero.option.some"],
            hint = strings["account.onboard.zero.option.some_hint"],
            onClick = onSomeBasics,
        )
        Spacer(Modifier.height(t.spacing.md))
        EText(
            text = strings["account.onboard.zero.note"],
            style = TextStyles.Small,
            color = t.colors.muted,
        )
        Spacer(Modifier.height(t.spacing.xl))
    }
}

/** 一张二选一卡：左侧圆形图标，右侧标题 + 说明，末尾浅色箭头（与书的入口同一语言）。 */
@Composable
private fun ZeroBasisCard(
    icon: ImageVector,
    title: String,
    hint: String,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        raised = true,
        radius = t.radii.md,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            Box(
                Modifier.size(BadgeSize).clip(CircleShape).background(t.colors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                EIcon(icon, t.colors.brandInk, size = BadgeIconSize)
            }
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(title, style = TextStyles.Title, color = t.colors.ink, maxLines = 2)
                EText(hint, style = TextStyles.Small, color = t.colors.muted, maxLines = 3)
            }
            EIcon(EIcons.ChevR, t.colors.muted, size = 18.dp)
        }
    }
}

private val BadgeSize = 40.dp
private val BadgeIconSize = 20.dp
