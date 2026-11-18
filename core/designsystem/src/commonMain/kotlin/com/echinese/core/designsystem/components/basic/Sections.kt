package com.echinese.core.designsystem.components.basic

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 分区标题（原型 .sec-t）：18sp 加粗，上 24dp / 下 12dp 外边距直接内置，
 * 让各板块的滚动列表保持同样的分区节奏。文案由调用方传入。
 */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    EText(
        text = text,
        modifier = modifier.padding(top = t.spacing.xxl, bottom = t.spacing.md),
        style = TextStyles.H2,
        color = t.colors.ink,
    )
}

/**
 * 题型徽标（原型 .kind）：brandSoft 底、brandInk 字、10dp 圆角、字母大写。
 * [icon] 是 16dp 的题型图标（由 D-03 图标集提供），没有图标时只显示文字。
 * 题型文案由题型插件通过 LocalStrings 取好后传入，本组件不写死任何字符串。
 */
@Composable
fun KindBadge(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    Row(
        modifier
            .clip(shape)
            .background(t.colors.brandSoft, shape)
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(
                painter = rememberVectorPainter(icon),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
        EText(text.uppercase(), style = TextStyles.Micro, color = t.colors.brandInk, maxLines = 1)
    }
}
