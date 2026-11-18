package com.echinese.feature.learn.layout.path

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.slot.NodePlugin
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.Registry
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.route.Route
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test

/**
 * L-02 截图：path_unit3。使用测试内自建的假 NodePlugin（70dp 圆，按状态着色），不依赖 L-03。
 */
@OptIn(ExperimentalTestApi::class)
class PathLayoutShotTest {
    private fun unit(id: String, order: Int, unitNo: Int, section: Int = 1, hanzi: String? = null, title: LocalizedText) = Node(
        id = id,
        type = "group",
        order = order,
        title = title,
        payload = buildJsonObject {
            put("unitNo", unitNo)
            put("section", section)
            if (hanzi != null) put("hanzi", hanzi)
        },
    )

    private fun node(id: String, parentId: String, order: Int, label: String, type: String = "lesson") = Node(
        id = id,
        type = type,
        parentId = parentId,
        order = order,
        title = LocalizedText.of("id" to label, "en" to label, "zh" to label),
    )

    private val tree = NodeTree(
        courseId = "hsk2",
        nodes = listOf(
            unit("u3", 3, 3, hanzi = "在饭馆", title = LocalizedText.of("id" to "Di restoran", "en" to "At the restaurant", "zh" to "在饭馆")),
            node("u3l1", "u3", 0, "词"),
            node("u3l2", "u3", 1, "句"),
            node("u3l3", "u3", 2, "菜"),
            node("u3l4", "u3", 3, "听"),
            node("u3c1", "u3", 4, "宝", type = "milestone"),
            node("u3l5", "u3", 5, "复", type = "review"),
            node("u3t", "u3", 6, "测", type = "checkpoint"),
            unit("u4", 4, 4, section = 1, hanzi = "购物", title = LocalizedText.of("id" to "Belanja", "en" to "Shopping", "zh" to "购物")),
            node("u4l1", "u4", 0, "买"),
            node("future", "u4", 1, "未", type = "future_node_type"),
        ),
        states = mapOf(
            "u3l1" to NodeState.Done(3),
            "u3l2" to NodeState.Done(2),
            "u3l3" to NodeState.Available,
            "u3l4" to NodeState.Locked(LockReason.Prerequisite),
            "u3c1" to NodeState.Locked(LockReason.Prerequisite),
            "u3l5" to NodeState.Locked(LockReason.Prerequisite),
            "u3t" to NodeState.Locked(LockReason.NoEntitlement(listOf("of-hsk2"))),
            "u4l1" to NodeState.Locked(LockReason.NotYet(1_796_000_000_000)),
            "future" to NodeState.Unknown,
        ),
    )

    private val course = Course(
        id = "hsk2",
        subjectId = "hsk",
        kind = "main",
        layout = "path",
        title = LocalizedText.of("id" to "HSK 2", "en" to "HSK 2", "zh" to "HSK 2"),
    )

    private class FakeNodePlugin(override val type: String) : NodePlugin {
        @Composable
        override fun PathNode(node: Node, state: NodeState, onClick: () -> Unit) {
            val t = LocalTokens.current
            val background = when (state) {
                is NodeState.Done -> t.colors.brand
                NodeState.Available -> t.colors.brand
                is NodeState.InProgress -> t.colors.brand
                is NodeState.Locked -> t.colors.lock
                NodeState.Unknown -> t.colors.lock
            }
            val foreground = when (state) {
                is NodeState.Locked, NodeState.Unknown -> t.colors.lockInk
                else -> t.colors.onBrand
            }
            val label = node.title[LocalStrings.current.lang].take(1).ifBlank { "·" }
            Box(
                Modifier.size(70.dp).clip(CircleShape).background(background).clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                EText(label, style = TextStyles.HanziS, color = foreground, maxLines = 1)
            }
        }

        override fun open(courseId: String, node: Node, state: NodeState): Route? = null
    }

    @Test
    fun pathUnit3() {
        System.setProperty("skiko.data.path", "build/skiko")
        val plugins = listOf("lesson", "milestone", "review", "checkpoint").map(::FakeNodePlugin)
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings("id", listOf(PathStrings))) {
                        PathLayout.Layout(course, tree, Registry(plugins)) {}
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/path_unit3.png")
        }
    }
}
