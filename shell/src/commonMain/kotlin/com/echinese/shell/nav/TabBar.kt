package com.echinese.shell.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session

/** 原型 .tabbar：总高 86dp（含 26dp 底部安全区留白），顶部 2dp 分隔线。 */
private val TabBarHeight = 86.dp
private val TabTopPadding = 8.dp
private val TabBottomSafeArea = 26.dp
private val TabIconPillWidth = 52.dp
private val TabIconPillHeight = 30.dp
private val TabDividerWidth = 2.dp

/**
 * 底部 Tab 栏（原型 .tabbar / .tab）。
 *
 * 只渲染 [TabEntry.visible] 为 true 的 Tab；顺序保持 [tabs] 里的注册顺序。
 * 文案用 [TabEntry.labelKey] 从 LocalStrings 取，图标由各板块的 [TabEntry.Icon] 绘制。
 * 再次点击当前 Tab 的行为由 [onSelect] 的接收方决定（[NavState.switchTab] 会回到根页）。
 */
@Composable
fun TabBar(
    tabs: List<TabEntry>,
    currentTab: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    session: Session? = null,
) {
    val t = LocalTokens.current
    val visibleTabs = tabs.filter { it.visible(session) }
    Row(
        modifier
            .fillMaxWidth()
            .height(TabBarHeight)
            .background(t.colors.card)
            .drawBehind {
                drawLine(
                    color = t.colors.line,
                    start = Offset.Zero,
                    end = Offset(size.width, 0f),
                    strokeWidth = TabDividerWidth.toPx(),
                )
            },
    ) {
        visibleTabs.forEach { tab ->
            TabItem(
                tab = tab,
                selected = tab.type == currentTab,
                onClick = { onSelect(tab.type) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TabItem(
    tab: TabEntry,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    Column(
        modifier
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(top = TabTopPadding, bottom = TabBottomSafeArea),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val pillShape = RoundedCornerShape(t.radii.lg)
        val pill = if (selected) {
            Modifier
                .size(TabIconPillWidth, TabIconPillHeight)
                .clip(pillShape)
                .background(t.colors.brandSoft)
        } else {
            Modifier.size(TabIconPillWidth, TabIconPillHeight)
        }
        Box(pill, contentAlignment = Alignment.Center) {
            tab.Icon(selected)
        }
        Spacer(Modifier.height(t.spacing.xs))
        EText(
            text = str(tab.labelKey),
            style = TextStyles.Micro,
            color = if (selected) t.colors.brandInk else t.colors.muted,
            maxLines = 1,
        )
    }
}
