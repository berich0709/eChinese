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

class MockCourseRepository : CourseRepository {
    private val courses = EJson.decodeFromString(ListSerializer(Course.serializer()), MockJson["course/courses.json"])
    private val tree = MutableStateFlow(EJson.decodeFromString(NodeTree.serializer(), MockJson["course/tree.json"]))
    private val fullLesson = EJson.decodeFromString(Lesson.serializer(), MockJson["course/lesson.json"])

    override fun courses(subjectId: String): Flow<List<Course>> = MutableStateFlow(courses.filter { it.subjectId == subjectId })

    override fun tree(courseId: String): Flow<NodeTree> = tree

    /** u3l3 是完整的 14 步课时（覆盖 12 类题型）；其余课时取其中几步，方便演示。 */
    override suspend fun lesson(lessonId: String): Lesson =
        if (lessonId == "ls-u3l3") fullLesson
        else fullLesson.copy(id = lessonId, steps = fullLesson.steps.take(4))

    /** 乐观进度：本地先把节点标为完成并解锁提示里的下一节（Mock 里也当作服务端结果）。星级只升不降，已开放的节点不回退。 */
    override suspend fun completeNode(courseId: String, nodeId: String, stars: Int) {
        val t = tree.value
        val before = (t.states[nodeId] as? NodeState.Done)?.stars ?: 0
        val next = t.nodes.firstOrNull { it.id == nodeId }?.unlockHints.orEmpty().filter { t.states[it] is NodeState.Locked || it !in t.states }
        tree.value = t.copy(states = t.states + (nodeId to NodeState.Done(maxOf(before, stars))) + next.associateWith { NodeState.Available })
    }
}

class MockPaperRepository : PaperRepository {
    private val paper = EJson.decodeFromString(Paper.serializer(), MockJson["exam/paper_hsk4_mock1.json"])
    private val list: MutableStateFlow<List<PaperSummary>> =
        MutableStateFlow(EJson.decodeFromString(ListSerializer(PaperSummary.serializer()), MockJson["exam/papers.json"]))

    override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> =
        list.map { all -> all.filter { level == null || it.level == level } }

    override suspend fun paper(paperId: String): Paper = if (paperId == paper.id) paper else paper.copy(id = paperId)

    override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) {
        list.value = list.value.map { if (it.id == paperId) it.copy(lastScore = score, lastPassed = passed) else it }
    }

    /** Mock 定级卷：用示例卷改成定级用（不计时、自由翻页）。 */
    override suspend fun placementPaper(): Paper =
        paper.copy(id = "pp-placement", kind = "placement", timing = "untimed", navigation = "free", durationSec = null)

    /** Mock 定级：平均得分率越高建议等级越高；能力条按分部映射到词汇 / 听力 / 阅读。 */
    override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome {
        val avg = if (sectionScores.isEmpty()) 0f else sectionScores.values.average().toFloat()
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
            abilities = mapOf(
                "vocab" to (sectionScores["writing"] ?: avg),
                "listening" to (sectionScores["listening"] ?: avg),
                "reading" to (sectionScores["reading"] ?: avg),
            ),
        )
    }

    /** 预估分随试卷列表派生：成绩回写后自动更新（Mock 用最近一次成绩代替服务端模型）。 */
    override fun predictedScore(level: String): Flow<Int?> =
        list.map { all -> all.filter { it.level == level }.mapNotNull { it.lastScore }.lastOrNull() }
}

class MockDictionaryRepository : DictionaryRepository {
    private val entries = EJson.decodeFromString(ListSerializer(DictEntry.serializer()), MockJson["dict.json"]).associateBy { it.char }
    override suspend fun lookup(char: String): DictEntry? = entries[char]
}
