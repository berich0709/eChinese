package com.echinese.feature.learn.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/** 目录 / 单元指南共用的顶栏：返回 + 左对齐标题（原型 .top）。 */
@Composable
internal fun CatalogTopBar(title: String, backLabel: String, onBack: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = t.spacing.sm, end = t.spacing.page, top = t.spacing.xs, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = backLabel, onClick = onBack)
        EText(
            text = title,
            modifier = Modifier.weight(1f).padding(start = t.spacing.xs),
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
    }
}

/** 小节标题（关键句 / 本单元考点）。 */
@Composable
internal fun CatalogSectionTitle(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    EText(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .padding(top = t.spacing.sm, bottom = t.spacing.xs),
        style = TextStyles.Title,
        color = t.colors.ink,
        maxLines = 1,
    )
}

/** 整页提示（课程 / 单元取不到）：居中一句，不显示假内容。 */
@Composable
internal fun CatalogEmpty(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        EText(
            text = text,
            modifier = Modifier.padding(horizontal = t.spacing.page),
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
        )
    }
}
