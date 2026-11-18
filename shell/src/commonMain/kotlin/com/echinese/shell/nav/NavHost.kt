package com.echinese.shell.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.slot.LocalBackInterceptors
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.TabEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.core.model.route.Route

/**
 * 导航宿主：按 [NavState] 的当前快照渲染一个 Tab 根页或栈顶二级页。
 *
 * - 栈顶 Route 用 [ScreenEntry.route] 的类型匹配；没有注册的页面显示「暂不支持」占位页，而不是崩溃。
 * - 栈为空时渲染当前 Tab 的 [TabEntry.Root]；当前 Tab 没有注册时同样走占位页。
 * - [ScreenEntry.fullScreen] 为 true 的页面盖住底部 Tab 栏；未知 Route 按全屏页处理。
 *
 * [session] 只用于 [TabEntry.visible] 的过滤（例如班级 Tab 只对机构学员显示）；
 * 不传时按游客/未登录处理，所有默认实现的 Tab 都会显示。
 */
@Composable
fun NavHost(
    tabs: List<TabEntry>,
    screens: List<ScreenEntry>,
    state: NavState,
    session: Session? = null,
) {
    val snapshot by state.state.collectAsState()
    val currentTab = tabs.firstOrNull { it.type == snapshot.currentTab }
    val stack = snapshot.stack
    fun entryOf(route: Route) = screens.firstOrNull { it.route.isInstance(route) }
    // 面板（sheet）页盖在下面那一页上：下面那一页照常渲染，面板画在最上层
    val top = stack.lastOrNull()
    val topEntry = top?.let(::entryOf)
    val sheet = if (top != null && topEntry?.sheet == true) top to topEntry else null
    val page = if (sheet != null) stack.dropLast(1).lastOrNull() else top
    val pageEntry = page?.let(::entryOf)
    val t = LocalTokens.current

    CompositionLocalProvider(LocalBackInterceptors provides state) {
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    page != null && pageEntry != null -> pageEntry.Content(page, state)
                    page != null -> UnsupportedScreen(onBack = state::back)
                    currentTab != null -> currentTab.Root(state)
                    else -> UnsupportedScreen(onBack = null)
                }
            }
            if (page == null || pageEntry?.fullScreen == false) {
                TabBar(
                    tabs = tabs,
                    currentTab = snapshot.currentTab,
                    onSelect = state::switchTab,
                    session = session,
                )
            }
        }
        sheet?.let { (route, entry) -> entry.Content(route, state) }
    }
    }
}

/** 未注册 Route / Tab 的兜底页。文案来自 [NavStrings]。 */
@Composable
private fun UnsupportedScreen(onBack: (() -> Unit)?) {
    val t = LocalTokens.current
    Box(
        Modifier.fillMaxSize().background(t.colors.bg).padding(t.spacing.page),
        contentAlignment = Alignment.Center,
    ) {
        ECard(
            modifier = Modifier.fillMaxWidth(),
            raised = true,
            padding = PaddingValues(t.spacing.xxl),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                EText(
                    text = str("nav.unsupported.title"),
                    style = TextStyles.H1,
                    color = t.colors.ink,
                )
                EText(
                    text = str("nav.unsupported.body"),
                    style = TextStyles.Body.copy(textAlign = TextAlign.Center),
                    color = t.colors.muted,
                )
                // iOS 没有系统返回键，占位页必须自带出口
                if (onBack != null) GhostButton(str("nav.back"), onClick = onBack)
            }
        }
    }
}
