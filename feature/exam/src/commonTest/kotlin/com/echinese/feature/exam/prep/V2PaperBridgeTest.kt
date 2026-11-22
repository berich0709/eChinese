package com.echinese.feature.exam.prep

import com.echinese.core.data.api.PaperRepository
import com.echinese.core.data.study.V2PaperBridge
import com.echinese.core.model.Langs
import com.echinese.core.model.content.MediaRef
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import com.echinese.core.model.v2.Material
import com.echinese.core.model.v2.MaterialLine
import com.echinese.core.model.v2.PaperV2
import com.echinese.core.model.v2.Sentence
import com.echinese.core.model.v2.SentenceChar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-16：v2 试卷 → v1 Paper 的转换（考试引擎只认 v1 结构）。
 *
 * 覆盖：分部 / 题组 / 题映射、考点与题版本、计时与翻页字段改名、满分与分部满分、
 * 分部标题用分部通用名称、题组材料转题干块，以及 v1 卷原样交给被包裹的仓库。
 */
class V2PaperBridgeTest {

    private val v1Paper: Paper = Paper(
        id = "pp-hsk4-m1",
        subjectId = "hsk",
        level = "HSK 4",
        kind = "mock",
        title = testTitle("模考 1", "Mock test 1", "Simulasi 1"),
    )

    private fun bridge(paper: PaperV2? = v16Paper, delegate: Paper? = v1Paper): V2PaperBridge =
        V2PaperBridge(FakePaperDelegate(delegate), v16ReportRepositories(paper = paper))

    @Test
    fun v2卷转换成v1试卷() = runTest {
        val paper = bridge().paper("mock-hsk3-1")

        assertEquals("mock-hsk3-1", paper.id)
        assertEquals("hsk", paper.subjectId)
        assertEquals("HSK 3", paper.level)
        assertEquals("mock", paper.kind)
        assertEquals(listOf("p-listening", "p-reading", "p-writing"), paper.sections.map { it.id })
        assertEquals(300, paper.scoring.totalMax)
        assertNull(paper.scoring.passLine)
        assertEquals(100, paper.scoring.sectionMax.getValue("p-listening"))
        // 分部标题按分部类型用通用名称（Q-06 ⑥，不再取第一个题型的名称）。
        assertEquals("听力", paper.sections[0].title[Langs.ZH])
        assertEquals("Membaca", paper.sections[1].title[Langs.ID])
        assertEquals("Writing", paper.sections[2].title[Langs.EN])
        assertEquals("书写", paper.sections[2].title[Langs.ZH])
    }

    @Test
    fun 题转换成步骤并带考点与题版本() = runTest {
        val step = bridge().paper("mock-hsk3-1").sections[0].groups[0].items[0]

        assertEquals("it-mock-01", step.id)
        assertEquals("it-mock-01", step.itemId)
        assertEquals(1, step.itemVersion)
        assertEquals(listOf("Q-3-listening"), step.knowledge)
        assertEquals("single_choice", step.type)
    }

    @Test
    fun 计时与翻页字段改名() = runTest {
        val timed = v16Paper.copy(
            timing = "per_part",
            navigation = "part_locked",
            parts = v16Paper.parts.mapIndexed { index, part -> part.copy(durationSec = 600 + index) },
        )

        val paper = bridge(paper = timed).paper(timed.id)

        assertEquals("per_section", paper.timing)
        assertEquals("section_locked", paper.navigation)
        assertNull(paper.durationSec)
        assertEquals(listOf(600, 601, 602), paper.sections.map { it.durationSec })
    }

    @Test
    fun 整卷计时用各分部时长之和() = runTest {
        val timed = v16Paper.copy(
            timing = "paper_total",
            parts = v16Paper.parts.map { it.copy(durationSec = 600) },
        )

        assertEquals(1800, bridge(paper = timed).paper(timed.id).durationSec)
    }

    @Test
    fun 缺少分部时长时降级为不限时() = runTest {
        val timed = v16Paper.copy(timing = "paper_total", parts = v16Paper.parts)

        val paper = bridge(paper = timed).paper(timed.id)

        assertEquals("untimed", paper.timing)
        assertNull(paper.durationSec)
    }

    @Test
    fun 题组材料转换成题干块() = runTest {
        val material = Material(
            kind = "dialogue",
            lines = listOf(
                MaterialLine(sentence = Sentence(text = "你好", chars = listOf(SentenceChar("你", "nǐ"), SentenceChar("好", "hǎo")))),
            ),
            image = MediaRef(url = "https://cdn.example/image.png"),
            audio = MediaRef(url = "https://cdn.example/audio.mp3"),
        )
        val paper = v16Paper.copy(
            parts = listOf(
                v16Paper.parts[0].copy(
                    groups = listOf(v16Paper.parts[0].groups[0].copy(material = material, audioPlays = 2)),
                ),
            ),
        )

        val group = bridge(paper = paper).paper(paper.id).sections[0].groups[0]

        assertEquals(listOf("audio", "image", "passage"), group.material.map { it.type })
        assertEquals(2, group.audioPlays)
        val sentences = group.material[2].data.getValue("sentences")
        assertTrue(sentences.toString().contains("nǐ"))
    }

    @Test
    fun 标记哪些卷来自v2() = runTest {
        val bridge = bridge()

        bridge.paper("mock-hsk3-1")
        assertTrue(bridge.isV2Paper("mock-hsk3-1"))

        bridge.paper("pp-hsk4-m1")
        assertFalse(bridge.isV2Paper("pp-hsk4-m1"))
    }

    @Test
    fun v1卷原样交给被包裹的仓库() = runTest {
        val paper = bridge().paper("pp-hsk4-m1")

        assertEquals("pp-hsk4-m1", paper.id)
        assertEquals("HSK 4", paper.level)
    }
}

/** 只用来验证「找不到 v2 卷时原样交给 v1」的仓库。 */
private class FakePaperDelegate(private val paper: Paper?) : PaperRepository {
    override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> = flowOf(emptyList())

    override suspend fun paper(paperId: String): Paper = paper ?: error("no v1 paper: $paperId")

    override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) = Unit

    override fun predictedScore(level: String): Flow<Int?> = flowOf(null)

    override suspend fun placementPaper(): Paper = error("not used")

    override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome =
        PlacementOutcome(level = "HSK 3", courseId = "hsk3")
}
