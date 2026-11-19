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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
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
import com.echinese.core.model.Langs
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
import kotlin.test.assertTrue

/**
 * U-30 截图：path_banner_unit2 —— 向上滚到第 2 单元后，吸顶横幅显示第 2 单元。
 * 用测试内假 NodePlugin 渲染节点，不依赖 L-03。
 */
@OptIn(ExperimentalTestApi::class)
class PathBannerUnit2ShotTest {
    private fun unit(id: String, order: Int, unitNo: Int, title: String, hanzi: String) = Node(
        id = id,
        type = "group",
        order = order,
        title = LocalizedText.of(Langs.ID to title, Langs.EN to title, Langs.ZH to title),
        payload = buildJsonObject {
            put("unitNo", unitNo)
            put("section", 1)
            put("hanzi", hanzi)
        },
    )

    private fun lessonNode(id: String, parentId: String, order: Int, label: String) = Node(
        id = id,
        type = "lesson",
        parentId = parentId,
        order = order,
        title = LocalizedText.of(Langs.ID to label, Langs.EN to label, Langs.ZH to label),
    )

    private val tree = NodeTree(
        courseId = "hsk1",
        nodes = buildList {
            add(unit("u1", 1, 1, "你好", "你好"))
            listOf("词", "句", "菜", "听", "复", "测").forEachIndexed { index, label ->
                add(lessonNode("u1l$index", "u1", index, label))
            }
            add(unit("u2", 2, 2, "购物", "购物"))
            listOf("买", "卖", "钱", "贵", "便", "商").forEachIndexed { index, label ->
                add(lessonNode("u2l$index", "u2", index, label))
            }
        },
        states = buildMap {
            repeat(6) { index -> put("u1l$index", NodeState.Done(3)) }
            repeat(3) { index -> put("u2l$index", NodeState.Done(2)) }
            repeat(3) { index -> put("u2l${index + 3}", NodeState.Locked(LockReason.Prerequisite)) }
        },
    )

    private val course = Course(
        id = "hsk1",
        subjectId = "hsk",
        kind = "main",
        layout = "path",
        title = LocalizedText.of(Langs.ID to "HSK 1", Langs.EN to "HSK 1", Langs.ZH to "HSK 1"),
    )

    private object FakeNodePlugin : NodePlugin {
        override val type = "lesson"

        @Composable
        override fun PathNode(node: Node, state: NodeState, onClick: () -> Unit) {
            val t = LocalTokens.current
            val open = state is NodeState.Done || state is NodeState.InProgress || state == NodeState.Available
            Box(
                Modifier
                    .size(70.dp)
                    .clip(CircleShape)
                    .background(if (open) t.colors.brand else t.colors.lock)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                EText(
                    node.title[LocalStrings.current.lang].take(1),
                    style = TextStyles.HanziS,
                    color = if (open) t.colors.onBrand else t.colors.lockInk,
                )
            }
        }

        override fun open(courseId: String, node: Node, state: NodeState): Route? = null
    }

    @Test
    fun pathBannerUnit2() {
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ZH, listOf(PathStrings))) {
                        PathLayout.Layout(course, tree, Registry(listOf(FakeNodePlugin))) {}
                    }
                }
            }
            waitForIdle()
            assertTrue(onAllNodesWithText("你好").fetchSemanticsNodes().isNotEmpty())
            // 直接滚到列表底部：路径有 2 个单元，底部一定属于第 2 单元。
            onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { scroll ->
                scroll(0f, PHONE_HEIGHT_PX * 4f)
            }
            waitForIdle()
            assertTrue(onAllNodesWithText("购物").fetchSemanticsNodes().isNotEmpty())
            onRoot().captureRoboImage("build/outputs/roborazzi/path_banner_unit2.png")
        }
    }
}
