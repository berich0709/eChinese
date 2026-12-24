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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Tokens
import com.echinese.core.model.account.Session

private val TabContentHeight = 60.dp
private val TabTopPadding = 8.dp
private val TabBottomSafeArea = 18.dp
private val TabIconPillWidth = 44.dp
private val TabIconPillHeight = 28.dp
private val TabDividerWidth = 1.dp

/**
 * 底部四栏主导航栏（`首页 / 课程 / 考试 / 我的`，支持插件自声明角标 [badges]）。
 */
@Composable
fun TabBar(
    tabs: List<TabEntry>,
    currentTab: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    session: Session? = null,
    badges: Map<String, Int> = emptyMap(),
) {
    val t = LocalTokens.current
    val level = LocalMotion.current
    val motion = remember(level) { MotionSpec.of(level).page }
    val visibleTabs = tabs.filter { it.visible(session) }
    val selectedIndex = visibleTabs.indexOfFirst { it.type == currentTab }
    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomSafe = maxOf(TabBottomSafeArea, navInset)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(TabContentHeight + bottomSafe)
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
                    badgeCount = badges[tab.type] ?: 0,
                    bottomSafe = bottomSafe,
                    onClick = { onSelect(tab.type) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TabIconPill(t: Tokens, tabWidth: Dp, index: Float) {
    Box(
        Modifier
            .offset(x = (tabWidth - TabIconPillWidth) / 2, y = TabTopPadding)
            .graphicsLayer { translationX = tabWidth.toPx() * index }
            .size(TabIconPillWidth, TabIconPillHeight)
            .clip(RoundedCornerShape(t.radii.pill))
            .background(t.colors.brandSoft),
    )
}

@Composable
private fun TabItem(
    tab: TabEntry,
    selected: Boolean,
    badgeCount: Int,
    bottomSafe: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    Column(
        modifier
            .fillMaxHeight()
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(top = TabTopPadding, bottom = bottomSafe),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(TabIconPillWidth, TabIconPillHeight), contentAlignment = Alignment.Center) {
            tab.Icon(selected)
            if (badgeCount > 0) {
                val badgeText = if (badgeCount > 99) str("nav.badge_plus") else badgeCount.toString()
                val badgeShape = RoundedCornerShape(t.radii.pill)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 4.dp, y = (-3).dp)
                        .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                        .clip(badgeShape)
                        .background(t.colors.brand, badgeShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EText(
                        text = badgeText,
                        style = TextStyles.Micro.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
                        color = t.colors.onBrand,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        EText(
            text = str(tab.labelKey),
            style = TextStyles.Small.copy(
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) t.colors.brand else t.colors.muted,
            maxLines = 1,
        )
    }
}
