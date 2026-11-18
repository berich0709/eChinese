package com.echinese.feature.learn

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.overlay.Toast
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.CourseLayout
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Registry
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.feature.learn.hud.LearnHud

/**
 * 学习 Tab 页面骨架：顶部 HUD + 课程布局（按 course.layout 找 [CourseLayout]）+ 底部首页模块（按 AppConfig 找 [HomeModule]）。
 * 各块由各自的任务实现，本文件只负责摆放和节点点击的分发，不画具体样式。
 */
@Composable
internal fun LearnScreen(
    state: LearnUiState,
    layouts: Registry<CourseLayout>,
    nodes: Registry<NodePlugin>,
    homeModules: Registry<HomeModule>,
    nav: Navigator,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    var toast by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            LearnHud(state.course, state.progress, onCourseClick = { nav.go(Route.CoursePickerRoute) })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val course = state.course
                val tree = state.tree
                val layout = course?.let { layouts[it.layout] }
                when {
                    course == null || tree == null -> Notice(strings["learn.empty"], visible = course == null && state.courses.isEmpty())
                    layout == null -> Notice(strings["learn.layout.unsupported"], visible = true)
                    else -> layout.Layout(course, tree, nodes) { node ->
                        when (val outcome = openNode(course.id, node, tree.stateOf(node.id), nodes)) {
                            is NodeOutcome.Go -> nav.go(outcome.route)
                            is NodeOutcome.Explain -> toast = strings[outcome.key]
                            NodeOutcome.Ignore -> Unit
                        }
                    }
                }
                HomeModules(state, homeModules, nav, Modifier.align(Alignment.BottomCenter))
            }
        }
        Toast(toast.orEmpty(), visible = toast != null, onDismiss = { toast = null })
    }
}

/** 底部首页模块：并排放（原型的今日任务 + 复习双卡）；配置里未注册的类型忽略。 */
@Composable
private fun HomeModules(state: LearnUiState, registry: Registry<HomeModule>, nav: Navigator, modifier: Modifier) {
    val items = state.homeModules.mapNotNull { cfg -> registry[cfg.type]?.let { it to cfg } }
    if (items.isEmpty()) return
    val t = LocalTokens.current
    Row(modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.md), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
        items.forEach { (module, cfg) -> Box(Modifier.weight(1f)) { module.Content(cfg.config, nav) } }
    }
}

@Composable
private fun Notice(message: String, visible: Boolean) {
    if (!visible) return
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize().padding(t.spacing.page), contentAlignment = Alignment.Center) {
        EText(message, style = TextStyles.Body, color = t.colors.muted)
    }
}

/** 节点点击的结果：去某个页面 / 提示锁定原因 / 什么都不做。 */
internal sealed interface NodeOutcome {
    data class Go(val route: Route) : NodeOutcome
    data class Explain(val key: String) : NodeOutcome
    data object Ignore : NodeOutcome
}

/**
 * 节点点击分发：先问节点插件要路由；插件不给路由时按锁定原因处理——
 * 没有权益打开解锁面板，其余用 Toast 说明原因。未注册的节点类型不响应。
 */
internal fun openNode(courseId: String, node: Node, state: NodeState, nodes: Registry<NodePlugin>): NodeOutcome {
    val plugin = nodes[node.type] ?: return NodeOutcome.Ignore
    plugin.open(courseId, node, state)?.let { return NodeOutcome.Go(it) }
    val reason = (state as? NodeState.Locked)?.reason ?: return NodeOutcome.Ignore
    return when (reason) {
        is LockReason.NoEntitlement -> NodeOutcome.Go(Route.UnlockRoute(reason.offerIds))
        LockReason.Prerequisite -> NodeOutcome.Explain("learn.lock.prerequisite")
        is LockReason.NotYet -> NodeOutcome.Explain("learn.lock.not_yet")
        LockReason.Unknown -> NodeOutcome.Explain("learn.lock.unknown")
    }
}
