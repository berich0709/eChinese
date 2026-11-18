package com.echinese.interactions.objective.stroketrace

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/** 工具行（原型 .trace-tools）：笔顺演示、提示、显示 / 隐藏模板。 */
@Composable
internal fun TraceTools(
    answering: Boolean,
    templateVisible: Boolean,
    hintVisible: Boolean,
    onDemo: () -> Unit,
    onHint: () -> Unit,
    onTemplate: () -> Unit,
) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md, Alignment.CenterHorizontally),
    ) {
        ToolButton(EIcons.Sync, str("stroketrace.tool.order"), enabled = answering, onClick = onDemo)
        ToolButton(EIcons.Spark, str("stroketrace.tool.hint"), enabled = answering, selected = hintVisible, onClick = onHint)
        ToolButton(
            EIcons.Grid,
            str("stroketrace.tool.template"),
            enabled = answering,
            selected = !templateVisible,
            onClick = onTemplate,
        )
    }
}

/**
 * 工具小按钮。designsystem 里没有「图标 + 文字」的小按钮（SmallButton 只有文字、
 * LineButton 是整行大按钮），这里按原型 .trace-tools button 的尺寸做一个局部组件，
 * 颜色 / 圆角 / 间距全部取 LocalTokens。
 */
@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    val edge = if (selected) t.colors.brand else t.colors.line
    val content = when {
        !enabled -> t.colors.muted
        selected -> t.colors.brandInk
        else -> t.colors.ink2
    }
    Row(
        Modifier
            .padding(bottom = 3.dp)
            .drawBehind {
                drawRoundRect(
                    color = edge,
                    topLeft = Offset(0f, 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(t.radii.md.toPx()),
                )
            }
            .clip(shape)
            .background(t.colors.card, shape)
            .border(2.dp, edge, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = rememberVectorPainter(icon),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            colorFilter = ColorFilter.tint(content),
        )
        EText(label, style = TextStyles.Small, color = content, maxLines = 1)
    }
}
