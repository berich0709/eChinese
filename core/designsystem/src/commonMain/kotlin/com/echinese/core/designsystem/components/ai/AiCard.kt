package com.echinese.core.designsystem.components.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * AI 卡片的四种状态（docs/sop/19 第 08 节「一种长相」）。
 * - [Entry]：入口，只有一行入口文字，整张卡片可点 → onEntry；
 * - [Loading]：正在生成，正文是静态省略号（不做持续动画）；
 * - [Result]：结果，[actions] 是 (动作 id, 显示文字)，点某一项回调 onAction(id)；同时提供「有帮助 / 没帮助」两个反馈；
 * - [Failed]：失败，只有一句提示（AI 不可用 / 断网），可关闭，不显示重试。
 */
sealed interface AiCardState {
    /** 入口：[label] 是入口文字，例如「生成本课小结」「解释这句」。 */
    data class Entry(val label: String) : AiCardState

    /** 生成中：正文固定为静态省略号，不播放循环动画。 */
    data object Loading : AiCardState

    /** 结果：[text] 是正文；[actions] 的第一项是动作 id（原样传给 onAction），第二项是界面文字。 */
    data class Result(val text: String, val actions: List<Pair<String, String>>) : AiCardState

    /** 失败：[message] 是一句可读的提示，不显示底层错误细节。 */
    data class Failed(val message: String) : AiCardState
}

/**
 * AI 卡片在某个状态下真正可点的元素，独立成纯函数，commonTest 直接断言每种状态暴露哪些点击项：
 * 入口只有入口可点；生成中只能关闭；结果有动作和反馈；失败只能关闭。
 */
internal data class AiCardClickables(
    val entry: Boolean,
    val actionIds: List<String>,
    val feedback: Boolean,
    val close: Boolean,
)

internal fun aiCardClickables(state: AiCardState, closeProvided: Boolean): AiCardClickables = AiCardClickables(
    entry = state is AiCardState.Entry,
    actionIds = (state as? AiCardState.Result)?.actions?.map { it.first }.orEmpty(),
    feedback = state is AiCardState.Result,
    close = closeProvided,
)

private val AiCardPaddingHorizontal = 12.dp
private val AiCardPaddingVertical = 10.dp
private val AiRailWidth = 3.dp
private val AiMarkerSize = 12.dp
private val AiMarkerGap = 4.dp
private val AiCloseSize = 20.dp
private val AiCloseIconSize = 12.dp
private val AiChevronSize = 14.dp
private val AiActionGap = 12.dp
private val ResultGap = 8.dp
private const val LOADING_DOTS = "…"

private val AiCardTitleStyle = TextStyles.Micro
private val AiCardBodyStyle = TextStyles.Small
private val AiCardFeedbackStyle = TextStyles.Micro

/**
 * AI 卡片（原型 .aic）：✦ 标记、aiSoft 底、左侧 3dp AI 蓝紫竖线，全 App 只有这一种 AI 长相。
 * 标题由调用方传入（如「AI 小结」「解释这句」），✦ 标记由组件画；界面文字（有帮助 / 没帮助）取自
 * DesignStrings，其余文案都是数据。
 *
 * 不显示时的处理由调用方决定（设置里整体关掉 AI 就不组合这个组件）；[onClose] 非空时右上角出现关闭按钮。
 * [footnote] 是结果文本下方的一行说明（AI 插槽用「AI 生成 · 有误请反馈」），只有 [AiCardState.Result] 显示。
 */
@Composable
fun AiCard(
    title: String,
    state: AiCardState,
    onEntry: () -> Unit,
    onAction: (String) -> Unit,
    onFeedback: (Boolean) -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    footnote: String? = null,
) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.sm)
    val source = remember { MutableInteractionSource() }
    val clickables = aiCardClickables(state, closeProvided = onClose != null)
    val base = modifier
        .fillMaxWidth()
        .pressable(source, enabled = clickables.entry)
        .clip(shape)
        .background(c.aiSoft, shape)
        .drawBehind { drawRect(c.ai, size = Size(AiRailWidth.toPx(), size.height)) }
    val card = if (clickables.entry) {
        base.clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onEntry)
    } else {
        base
    }
    Column(
        card.padding(horizontal = AiCardPaddingHorizontal, vertical = AiCardPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs + 2.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            EIcon(EIcons.Spark, c.ai, size = AiMarkerSize)
            Spacer(Modifier.width(AiMarkerGap))
            EText(title, Modifier.weight(1f), style = AiCardTitleStyle, color = c.ai, maxLines = 1)
            if (onClose != null) CloseAction(onClose)
        }
        when (state) {
            is AiCardState.Entry -> EntryBody(state.label, c.ai)
            AiCardState.Loading -> EText(LOADING_DOTS, style = AiCardBodyStyle, color = c.ai)
            is AiCardState.Result -> ResultBody(state, onAction, onFeedback, footnote)
            is AiCardState.Failed -> EText(state.message, style = AiCardBodyStyle, color = c.muted, maxLines = 3)
        }
    }
}

@Composable
private fun EntryBody(label: String, color: Color) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AiMarkerGap),
    ) {
        EText(label, Modifier.weight(1f), style = AiCardBodyStyle, color = color, maxLines = 2)
        EIcon(EIcons.ChevR, color, size = AiChevronSize)
    }
}

@Composable
private fun ResultBody(
    state: AiCardState.Result,
    onAction: (String) -> Unit,
    onFeedback: (Boolean) -> Unit,
    footnote: String?,
) {
    val c = LocalTokens.current.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ResultGap)) {
        EText(state.text, style = AiCardBodyStyle, color = c.ink2)
        if (!footnote.isNullOrBlank()) {
            EText(footnote, style = AiCardFeedbackStyle, color = c.muted)
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AiActionGap),
        ) {
            state.actions.forEach { (id, label) -> ActionLink(label, c.ai) { onAction(id) } }
            Spacer(Modifier.weight(1f))
            ActionLink(str("ds.ai.helpful"), c.muted, style = AiCardFeedbackStyle) { onFeedback(true) }
            ActionLink(str("ds.ai.not_helpful"), c.muted, style = AiCardFeedbackStyle) { onFeedback(false) }
        }
    }
}

/** 卡片里的文字按钮（结果下的动作 / 反馈）：ai 蓝紫色 12sp，按下有下沉反馈。 */
@Composable
private fun ActionLink(
    text: String,
    color: Color,
    style: TextStyle = AiCardBodyStyle,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    EText(
        text,
        modifier = Modifier
            .pressable(source)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        style = style,
        color = color,
        maxLines = 1,
    )
}

/** 右上角关闭（原型 .aic .k em 的次要位置）；图标 12dp、热区 20dp。 */
@Composable
private fun CloseAction(onClose: () -> Unit) {
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(AiCloseSize)
            .pressable(source)
            .clip(RoundedCornerShape(t.radii.xs))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(
            icon = EIcons.X,
            tint = t.colors.muted,
            size = AiCloseIconSize,
            contentDescription = str("ds.close"),
        )
    }
}
