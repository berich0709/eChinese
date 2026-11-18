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
