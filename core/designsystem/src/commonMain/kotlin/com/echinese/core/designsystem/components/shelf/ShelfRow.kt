package com.echinese.core.designsystem.components.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/** 一层书架最多一行三本（原型 .shelf 的 repeat(3,1fr)）；更多的书由调用方放进「全部」。 */
internal const val BOOKS_PER_ROW = 3

private val RowGap = 12.dp
private val ShelfInset = 6.dp
private val BookBottomGap = 7.dp
private val PlankHeight = 7.dp
private val HeaderGap = 10.dp
private val MoreChevronSize = 12.dp

/**
 * 一层书架（原型 .shelf-h + .shelf）：标题行（可选「全部 ›」）+ 最多一行三本书 + 底部 7dp 书架横板。
 * [books] 是书的槽位，一般是 [BookCover]；每本书按等宽的三列排布，超过三本自动换到下一行
 * （原型里一层最多 3–4 本，更多的进「全部」）。横板颜色取 colors.shelf。
 *
 * [moreLabel] 只传文字（「全部」），右侧箭头由组件画；[onMore] 为 null 时显示为不可点的说明文字。
 */
@Composable
fun ShelfRow(
    title: String,
    moreLabel: String? = null,
    onMore: (() -> Unit)? = null,
    books: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val c = t.colors
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            EText(title, Modifier.weight(1f), style = TextStyles.SerifSmall, color = c.ink, maxLines = 1)
            if (moreLabel != null) MoreAction(moreLabel, onMore)
        }
        Spacer(Modifier.height(HeaderGap))
        Column(Modifier.fillMaxWidth().padding(horizontal = ShelfInset)) {
            books.chunked(BOOKS_PER_ROW).forEachIndexed { index, row ->
                if (index > 0) Spacer(Modifier.height(RowGap))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RowGap)) {
                    row.forEach { book -> Box(Modifier.weight(1f)) { book() } }
                    // 少于一行的书也保持三列宽度（原型 grid-template-columns: repeat(3,1fr)）。
                    repeat(BOOKS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(BookBottomGap))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(PlankHeight)
                .clip(RoundedCornerShape(bottomStart = t.radii.xs, bottomEnd = t.radii.xs))
                .background(c.shelf),
        )
    }
}

/** 「全部 ›」：12sp 说明文字 + 12dp 箭头；只有传了 [onMore] 时才可点。 */
@Composable
private fun MoreAction(label: String, onMore: (() -> Unit)?) {
    val c = LocalTokens.current.colors
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .pressable(source, enabled = onMore != null)
            .then(
                if (onMore != null) {
                    Modifier.clickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Button,
                        onClick = onMore,
                    )
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        EText(label, style = TextStyles.Small, color = c.muted, maxLines = 1)
        EIcon(EIcons.ChevR, c.muted, size = MoreChevronSize)
    }
}
