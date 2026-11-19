package com.echinese.feature.learn.lesson

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.LockReason
import com.echinese.core.model.content.Node
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NextLessonTest {
    private fun unit(id: String, order: Int) = Node(
        id = id,
        type = "group",
        order = order,
        title = LocalizedText.of("id" to id),
    )

    private fun lessonNode(id: String, parentId: String, order: Int, lessonId: String? = "ls-$id") = Node(
        id = id,
        type = "lesson",
        parentId = parentId,
        order = order,
        title = LocalizedText.of("id" to id),
        payload = buildJsonObject { if (lessonId != null) put("lessonId", lessonId) },
    )

    private fun otherNode(id: String, parentId: String, order: Int, type: String) = Node(
        id = id,
        type = type,
        parentId = parentId,
        order = order,
        title = LocalizedText.of("id" to id),
    )

    @Test
    fun 同单元取单元内的下一课() {
        val tree = NodeTree(
            courseId = "hsk1",
            nodes = listOf(
                unit("u1", 1),
                lessonNode("u1l1", "u1", 0),
                lessonNode("u1l2", "u1", 1),
            ),
            states = mapOf(
                "u1l1" to NodeState.Done(3),
                "u1l2" to NodeState.Available,
            ),
        )

        assertEquals(NextLesson("u1l2", "ls-u1l2"), nextLessonAfter(tree, "u1l1"))
    }

    @Test
    fun 当前单元学完时跨到下一单元() {
        val tree = NodeTree(
            courseId = "hsk1",
            nodes = listOf(
                unit("u1", 1),
                lessonNode("u1l1", "u1", 0),
                unit("u2", 2),
                lessonNode("u2l1", "u2", 0),
            ),
            states = mapOf(
                "u1l1" to NodeState.Done(3),
                "u2l1" to NodeState.Available,
            ),
        )

        assertEquals(NextLesson("u2l1", "ls-u2l1"), nextLessonAfter(tree, "u1l1"))
    }

    @Test
    fun 单元内按order找节点而不是数组顺序() {
        val tree = NodeTree(
            courseId = "hsk1",
            nodes = listOf(
                unit("u1", 1),
                lessonNode("late", "u1", 5),
                lessonNode("first", "u1", 0),
                lessonNode("second", "u1", 1),
            ),
            states = mapOf("second" to NodeState.Available),
        )

        assertEquals(NextLesson("second", "ls-second"), nextLessonAfter(tree, "first"))
        assertNull(nextLessonAfter(tree, "second"))
    }

    @Test
    fun 课程学完时没有下一课() {
        val tree = NodeTree(
            courseId = "hsk1",
            nodes = listOf(unit("u1", 1), lessonNode("u1l1", "u1", 0), lessonNode("u1l2", "u1", 1)),
            states = mapOf(
                "u1l1" to NodeState.Done(3),
                "u1l2" to NodeState.Locked(LockReason.Prerequisite),
            ),
        )

        assertNull(nextLessonAfter(tree, "u1l1"))
    }

    @Test
    fun 下一个是测验里程碑或试卷时不显示下一课() {
        for (type in listOf("checkpoint", "milestone", "paper")) {
            val tree = NodeTree(
                courseId = "hsk1",
                nodes = listOf(
                    unit("u1", 1),
                    lessonNode("u1l1", "u1", 0),
                    otherNode("u1next", "u1", 1, type),
                ),
                states = mapOf(
                    "u1l1" to NodeState.Done(3),
                    "u1next" to NodeState.Available,
                ),
            )
            assertNull(nextLessonAfter(tree, "u1l1"))
        }
    }

    @Test
    fun 下一个是复习课时时仍可进入它的课时() {
        val tree = NodeTree(
            courseId = "hsk1",
            nodes = listOf(
                unit("u1", 1),
                lessonNode("u1l1", "u1", 0),
                otherNode("u1r", "u1", 1, "review").copy(payload = buildJsonObject { put("lessonId", "ls-review") }),
            ),
            states = mapOf(
                "u1l1" to NodeState.Done(3),
                "u1r" to NodeState.Available,
            ),
        )

        assertEquals(NextLesson("u1r", "ls-review"), nextLessonAfter(tree, "u1l1"))
    }

    @Test
    fun 找不到当前节点或下一课缺lessonId时没有下一课() {
        val tree = NodeTree(
            courseId = "hsk1",
            nodes = listOf(
                unit("u1", 1),
                lessonNode("u1l1", "u1", 0),
                lessonNode("u1l2", "u1", 1, lessonId = null),
            ),
            states = mapOf(
                "u1l1" to NodeState.Done(3),
                "u1l2" to NodeState.Available,
            ),
        )

        assertNull(nextLessonAfter(tree, "missing"))
        assertNull(nextLessonAfter(tree, "u1l1"))
    }

    @Test
    fun 进行中不算可用() {
        val tree = NodeTree(
            courseId = "hsk1",
            nodes = listOf(unit("u1", 1), lessonNode("u1l1", "u1", 0), lessonNode("u1l2", "u1", 1)),
            states = mapOf(
                "u1l1" to NodeState.Done(3),
                "u1l2" to NodeState.InProgress(0.4f),
            ),
        )

        assertNull(nextLessonAfter(tree, "u1l1"))
    }
}
