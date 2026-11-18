package com.echinese.feature.learn.nodes.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.PulseRing
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.feature.learn.nodes.NodeStrings
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState

/** 节点在路径上的三种视觉状态：完成、当前、锁定（Unknown 也按锁定画）。 */
internal enum class NodePhase { Done, Current, Locked }

internal fun nodePhase(state: NodeState): NodePhase = when (state) {
    is NodeState.Done -> NodePhase.Done
    NodeState.Available, is NodeState.InProgress -> NodePhase.Current
    is NodeState.Locked, NodeState.Unknown -> NodePhase.Locked
}

/**
 * 所有节点的公共底座（原型 .node）：圆形底座 + 完成星级 / 当前气泡和标题 / 锁定。
 * 只画节点自己（约 70dp 圆和下方元素），位置由 PathLayout 决定。图标由各节点插件传入。
 */
@Composable
internal fun NodeBase(
    node: Node,
    state: NodeState,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val strings = LocalStrings.current
    val phase = nodePhase(state)
    val title = if (phase == NodePhase.Current) nodeTitle(node, strings.lang) else ""
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (phase == NodePhase.Current) {
            StartBubble(strings[NodeStrings.START])
            Spacer(Modifier.height(4.dp))
        }
        NodeCircle(phase, icon)
        when (phase) {
            NodePhase.Done -> StarRow((state as NodeState.Done).stars)
            NodePhase.Current -> if (title.isNotBlank()) TitleCapsule(title)
            NodePhase.Locked -> Unit
        }
    }
}

@Composable
private fun NodeCircle(phase: NodePhase, icon: ImageVector) {
    val t = LocalTokens.current
    val current = phase == NodePhase.Current
    val size = if (current) 76.dp else 70.dp
    val depth = 5.dp
    val container = when (phase) {
        NodePhase.Locked -> t.colors.lock
        else -> t.colors.brand
    }
    val shadow = when (phase) {
        NodePhase.Locked -> t.colors.lockDark
        else -> t.colors.brandDark
    }
    val content = when (phase) {
        NodePhase.Locked -> t.colors.lockInk
        else -> t.colors.onBrand
    }
    val glyph = when (phase) {
        NodePhase.Done -> EIcons.Check
        NodePhase.Locked -> EIcons.Lock
        NodePhase.Current -> icon
    }
    Box(Modifier.size(width = size, height = size + depth)) {
        if (current) {
            // 静态光环保证 Off / Reduced 档位也能看出「当前」；呼吸由 designsystem 的 PulseRing 负责。
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(size + 8.dp)
                    .drawBehind {
                        drawCircle(
                            color = t.colors.brand.copy(alpha = 0.5f),
                            style = Stroke(width = 5.dp.toPx()),
                        )
                    },
            )
            PulseRing(
                modifier = Modifier.align(Alignment.Center).size(size + 16.dp),
                active = true,
                color = t.colors.brand,
                strokeWidth = 5.dp,
            )
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = depth)
                .size(size)
                .clip(CircleShape)
                .background(shadow),
        )
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .size(size)
                .clip(CircleShape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(glyph, tint = content, size = if (current) 34.dp else 32.dp)
        }
    }
}

/** 当前节点上方的 MULAI 气泡（原型 .bub），带一个向下的尖角。 */
@Composable
private fun StartBubble(text: String) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .clip(shape)
                .background(t.colors.card)
                .border(2.dp, t.colors.line, shape)
                .padding(horizontal = t.spacing.md, vertical = 6.dp),
        ) {
            EText(text, style = TextStyles.Label, color = t.colors.brandInk, maxLines = 1)
        }
        Canvas(Modifier.size(width = 14.dp, height = 6.dp)) {
            val tail = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(size.width / 2f, size.height)
                close()
            }
            drawPath(tail, t.colors.card)
            val stroke = 2.dp.toPx()
            drawLine(t.colors.line, Offset(0f, 0f), Offset(size.width / 2f, size.height), stroke)
            drawLine(t.colors.line, Offset(size.width, 0f), Offset(size.width / 2f, size.height), stroke)
        }
    }
}

/** 当前节点下方的标题胶囊（原型 .nlabel）。标题来自节点内容，按界面语言取。 */
@Composable
private fun TitleCapsule(title: String) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    Box(
        Modifier
            .padding(top = t.spacing.sm)
            .clip(shape)
            .background(t.colors.card)
            .border(2.dp, t.colors.line, shape)
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
    ) {
        EText(title, style = TextStyles.Small, color = t.colors.ink2, maxLines = 1)
    }
}

/** 完成节点的三颗星（原型 .stars）：亮的 gold，暗的 lockDark。 */
@Composable
private fun StarRow(stars: Int) {
    val t = LocalTokens.current
    val filled = stars.coerceIn(0, 3)
    Row(
        modifier = Modifier.padding(top = t.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        repeat(3) { index ->
            EIcon(
                EIcons.Star,
                tint = if (index < filled) t.colors.gold else t.colors.lockDark,
                size = 16.dp,
            )
        }
    }
}

/** 节点标题（原型「点菜 · Memesan」）：中文标题 + 界面语言标题；界面是中文或没有中文标题时只显示一个。 */
internal fun nodeTitle(node: Node, lang: String): String {
    val local = node.title[lang].trim()
    val zh = node.title.values["zh"]?.trim().orEmpty()
    return when {
        zh.isEmpty() || lang == "zh" || zh == local -> local
        local.isEmpty() -> zh
        else -> "$zh · $local"
    }
}
