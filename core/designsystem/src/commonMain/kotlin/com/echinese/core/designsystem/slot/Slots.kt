package com.echinese.core.designsystem.slot

import androidx.compose.runtime.Composable
import com.echinese.core.model.Keyed
import com.echinese.core.model.Registry
import com.echinese.core.model.account.Session
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.serialization.json.JsonObject
import kotlin.reflect.KClass

/*
 * 带界面的扩展点（slot）。放在 core:designsystem，是因为所有板块都能依赖它，
 * 又不会产生「板块依赖板块」（规则 R1）。新增 Tab、首页卡片、节点类型、课程展示方式都只新增实现。
 */

/** 底部 Tab。[type]：learn / practice / exam / class / me ……；顺序和是否出现来自 AppConfig。 */
interface TabEntry : Keyed {
    val labelKey: String
    @Composable fun Icon(selected: Boolean)
    /** 例如班级 Tab 只对机构学员显示。 */
    fun visible(session: Session?): Boolean = true
    @Composable fun Root(nav: Navigator)
}

/**
 * 二级页：一种 [Route] 对应一个页面（课时页、试卷页、下载管理……）。板块实现，在 shell 的 Plugins.kt 注册一行；
 * 导航宿主按 route 的类型查找，找不到时显示「暂不支持」页而不是崩溃。板块之间跳转只调 [Navigator.go]。
 */
interface ScreenEntry {
    val route: KClass<out Route>
    /** true：盖住底部 Tab 栏（课时、考试作答这类沉浸页）；false：Tab 栏保留。 */
    val fullScreen: Boolean get() = true
    /**
     * true：底部面板（课程切换、解锁面板）。宿主先照常渲染下面那一页，再把本页画在最上层；
     * Content 自己用 designsystem 的 BottomSheet 画面板，关闭时调 nav.back()。此时 [fullScreen] 不起作用。
     */
    val sheet: Boolean get() = false
    @Composable fun Content(route: Route, nav: Navigator)
}

/** 首页（学习页）上的模块，如底部的今日任务卡、复习卡、运营位。[type] 对应 AppConfig.homeModules。 */
interface HomeModule : Keyed {
    @Composable fun Content(config: JsonObject, nav: Navigator)
}

/** 课程节点。[type]：group / lesson / checkpoint / review / paper / milestone …… */
interface NodePlugin : Keyed {
    @Composable fun PathNode(node: Node, state: NodeState, onClick: () -> Unit)
    /** 点击后去哪；返回 null 由宿主提示原因（例如锁定）。 */
    fun open(courseId: String, node: Node, state: NodeState): Route?
}

/** 课程展示方式。[type]：path / list / grid / schedule …… */
interface CourseLayout : Keyed {
    @Composable fun Layout(course: Course, tree: NodeTree, nodes: Registry<NodePlugin>, onNode: (Node) -> Unit)
}
