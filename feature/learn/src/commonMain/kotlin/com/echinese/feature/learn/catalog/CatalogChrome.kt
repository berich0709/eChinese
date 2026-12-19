package com.echinese.feature.learn.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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

/**
 * 小节标题（关键句 / 生词与语法）：纸墨样式的批注标题——琥珀金竖条 + 宋体标题 + 一条细横线。
 * 只用在单元要点页；目录页不用标题条。
 */
@Composable
internal fun CatalogSectionTitle(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = t.spacing.md, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.dp).height(14.dp).background(t.colors.gold))
        EText(
            text = text,
            modifier = Modifier.padding(start = t.spacing.sm),
            style = TextStyles.SerifSmall,
            color = t.colors.ink,
            maxLines = 1,
        )
        Box(
            Modifier
                .weight(1f)
                .padding(start = t.spacing.sm)
                .height(1.dp)
                .background(t.colors.line),
        )
    }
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
