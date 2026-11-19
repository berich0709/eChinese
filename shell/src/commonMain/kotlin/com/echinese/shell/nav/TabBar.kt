package com.echinese.shell.nav

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Tokens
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
 * 选中指示的底色胶囊是一层独立背景，切换 Tab 时用 [MotionSpec.page] 的 tabFadeMillis 平移过去；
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
    val level = LocalMotion.current
    val motion = remember(level) { MotionSpec.of(level).page }
    val visibleTabs = tabs.filter { it.visible(session) }
    val selectedIndex = visibleTabs.indexOfFirst { it.type == currentTab }
    BoxWithConstraints(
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
        if (selectedIndex >= 0 && visibleTabs.isNotEmpty()) {
            val tabWidth = maxWidth / visibleTabs.size.toFloat()
            val slide by animateFloatAsState(
                targetValue = selectedIndex.toFloat(),
                animationSpec = tween(motion.tabFadeMillis, easing = LinearOutSlowInEasing),
                label = "nav.tab.pill",
            )
            TabIconPill(t = t, tabWidth = tabWidth, index = slide)
        }
        Row(Modifier.fillMaxSize()) {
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
}

/** 选中胶囊：固定宽高，位移只走 graphicsLayer，不触发相邻 Tab 重新布局。 */
@Composable
private fun TabIconPill(t: Tokens, tabWidth: Dp, index: Float) {
    Box(
        Modifier
            .offset(x = (tabWidth - TabIconPillWidth) / 2, y = TabTopPadding)
            .graphicsLayer { translationX = tabWidth.toPx() * index }
            .size(TabIconPillWidth, TabIconPillHeight)
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.brandSoft),
    )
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
        Box(Modifier.size(TabIconPillWidth, TabIconPillHeight), contentAlignment = Alignment.Center) {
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
