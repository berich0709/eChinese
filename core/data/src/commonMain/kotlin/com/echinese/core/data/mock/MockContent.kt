package com.echinese.core.data.mock

import com.echinese.core.data.api.CourseRepository
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.api.PaperRepository
import com.echinese.core.model.EJson
import com.echinese.core.model.content.Course
import com.echinese.core.model.content.DictEntry
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.content.NodeState
import com.echinese.core.model.content.NodeTree
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer

/*
 * Mock 内容仓库：数据来自协议示例（core:model 的 commonTest/resources）和 core/data/mock，
 * 结构与真实接口完全一致。真实后端接入后只替换实现，界面不改。
 */

/** 演示内容的整包版本（tools/mock/gen_demo.py 按内容算出，内容一改就变）。 */
fun demoContentVersion(): Int = EJson.decodeFromString(NodeTree.serializer(), MockJson["demo/tree.json"]).version

/**
 * [demo] = true：真机演示内容（core/data/mock/demo，由 tools/mock/gen_demo.py 生成：HSK 1 两个单元、每课不同题型）；
 * false：单测用的协议示例（core/model 测试资源）。
 */
class MockCourseRepository(private val demo: Boolean = false) : CourseRepository {
    private val courses = EJson.decodeFromString(ListSerializer(Course.serializer()), MockJson[if (demo) "demo/courses.json" else "course/courses.json"])
    private val tree = MutableStateFlow(EJson.decodeFromString(NodeTree.serializer(), MockJson[if (demo) "demo/tree.json" else "course/tree.json"]))
    private val fullLesson = EJson.decodeFromString(Lesson.serializer(), MockJson["course/lesson.json"])
    private val demoLessons: Map<String, Lesson> =
        if (!demo) emptyMap()
        else EJson.decodeFromString(ListSerializer(Lesson.serializer()), MockJson["demo/lessons.json"]).associateBy { it.id }

    override fun courses(subjectId: String): Flow<List<Course>> = MutableStateFlow(courses.filter { it.subjectId == subjectId })

    override fun tree(courseId: String): Flow<NodeTree> = tree

    /** u3l3 是完整的 14 步课时（覆盖 12 类题型）；其余课时取其中几步，方便演示。 */
    override suspend fun lesson(lessonId: String): Lesson =
        if (demo) demoLessons[lessonId] ?: demoLessons.values.first()
        else if (lessonId == "ls-u3l3") fullLesson
        else fullLesson.copy(id = lessonId, steps = fullLesson.steps.take(4))

    private val initialStates = tree.value.states

    /** 清空进度：回到内容下发时的初始状态。 */
    fun resetProgress() {
        tree.value = tree.value.copy(states = initialStates)
    }

    /** 从 [nodeId] 开始：同一课程里排在它之前的学习节点（非单元）标为完成，它本身可学，之后的锁定。 */
    fun startFrom(nodeId: String) {
        val t = tree.value
        val ordered = t.children(null).flatMap { unit -> t.children(unit.id) }
        val at = ordered.indexOfFirst { it.id == nodeId }.takeIf { it >= 0 } ?: return
        val states = ordered.mapIndexed { i, n ->
            n.id to when {
                i < at -> NodeState.Done(3)
                i == at -> NodeState.Available
                else -> NodeState.Locked(com.echinese.core.model.content.LockReason.Prerequisite)
            }
        }.toMap()
        tree.value = t.copy(states = t.states + states)
    }

    /** 乐观进度：本地先把节点标为完成并解锁提示里的下一节（Mock 里也当作服务端结果）。星级只升不降，已开放的节点不回退。 */
    override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) {
        val t = tree.value
        val before = (t.states[nodeId] as? NodeState.Done)?.stars ?: 0
        val next = t.nodes.firstOrNull { it.id == nodeId }?.unlockHints.orEmpty().filter { t.states[it] is NodeState.Locked || it !in t.states }
        tree.value = t.copy(states = t.states + (nodeId to NodeState.Done(maxOf(before, stars))) + next.associateWith { NodeState.Available })
    }
}

class MockPaperRepository(private val demo: Boolean = false) : PaperRepository {
    private val paper = EJson.decodeFromString(Paper.serializer(), MockJson["exam/paper_hsk4_mock1.json"])
    private val demoPapers: Map<String, Paper> =
        if (!demo) emptyMap()
        else EJson.decodeFromString(ListSerializer(Paper.serializer()), MockJson["demo/paper_full.json"]).associateBy { it.id }
    private val list: MutableStateFlow<List<PaperSummary>> =
        MutableStateFlow(EJson.decodeFromString(ListSerializer(PaperSummary.serializer()), MockJson[if (demo) "demo/papers.json" else "exam/papers.json"]))

    override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> =
        list.map { all -> all.filter { level == null || it.level == level } }

    override suspend fun paper(paperId: String): Paper =
        if (demo) demoPapers[paperId] ?: demoPapers.values.first().copy(id = paperId)
        else if (paperId == paper.id) paper else paper.copy(id = paperId)

    override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) {
        list.value = list.value.map { if (it.id == paperId) it.copy(lastScore = score, lastPassed = passed) else it }
    }

    /** Mock 定级卷：用示例卷改成定级用（不计时、自由翻页）。 */
    override suspend fun placementPaper(): Paper =
        demoPapers["pp-placement"] ?: paper.copy(id = "pp-placement", kind = "placement", timing = "untimed", navigation = "free", durationSec = null)

    /** Mock 定级：平均得分率越高建议等级越高；能力条按分部映射到词汇 / 听力 / 阅读。 */
    override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome {
        val avg = if (sectionScores.isEmpty()) 0f else sectionScores.values.average().toFloat()
        // 演示课程只有 HSK 1 两个单元：高得分从第 2 单元（u2l1）开始，否则从第一课（u1l1）开始。
        if (demo) {
            val advanced = avg >= DEMO_ADVANCED_RATE
            return PlacementOutcome(
                level = "HSK 1",
                courseId = "hsk1",
                unitNo = if (advanced) 2 else 1,
                startNodeId = if (advanced) "u2l1" else "u1l1",
                abilities = demoAbilities(sectionScores, avg),
            )
        }
        val level = when {
            avg >= 0.85f -> 4
            avg >= 0.7f -> 3
            avg >= 0.4f -> 2
            else -> 1
        }
        return PlacementOutcome(
            level = "HSK $level",
            courseId = "hsk$level",
            unitNo = if (level == 2) 3 else 1,
            startNodeId = if (level == 2) "u3l3" else null,
            abilities = demoAbilities(sectionScores, avg),
        )
    }

    /** 能力条：书写得分当作词汇，听力 / 阅读按分部；缺的用平均分补。 */
    private fun demoAbilities(sectionScores: Map<String, Float>, avg: Float): Map<String, Float> = mapOf(
        "vocab" to (sectionScores["writing"] ?: avg),
        "listening" to (sectionScores["listening"] ?: avg),
        "reading" to (sectionScores["reading"] ?: avg),
    )

    /** 预估分随试卷列表派生：成绩回写后自动更新（Mock 用最近一次成绩代替服务端模型）。 */
    override fun predictedScore(level: String): Flow<Int?> =
        list.map { all -> all.filter { it.level == level }.mapNotNull { it.lastScore }.lastOrNull() }
}

class MockDictionaryRepository : DictionaryRepository {
    private val entries = EJson.decodeFromString(ListSerializer(DictEntry.serializer()), MockJson["dict.json"]).associateBy { it.char }
    override suspend fun lookup(char: String): DictEntry? = entries[char]
}

/** 演示定级：平均得分率达到 0.8 从第 2 单元开始。 */
private const val DEMO_ADVANCED_RATE = 0.8f
