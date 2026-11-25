package com.echinese.core.data.mock

import com.echinese.core.model.EJson
import com.echinese.core.model.exam.Paper
import com.echinese.core.platform.api.Clock

/*
 * 协议示例（core:model 的 commonTest/resources）里的 v1 试卷。
 *
 * 只给测试用：v0.6 之后正式代码只走内容模型 → 播放协议（PaperAssembler），不再读这份示例；
 * W-06 会改 generateMockJson 只编 core/data/mock，届时它随示例 JSON 一起退出正式代码。
 */

/** 示例模考卷（id = pp-hsk4-m1）；传别的 id 时原样改 id（与旧 Mock 行为一致）。 */
fun samplePaper(paperId: String = SAMPLE_PAPER_ID): Paper {
    val paper = EJson.decodeFromString(Paper.serializer(), MockJson["exam/paper_hsk4_mock1.json"])
    return if (paper.id == paperId) paper else paper.copy(id = paperId)
}

const val SAMPLE_PAPER_ID: String = "pp-hsk4-m1"

/**
 * 兼容壳（W-08）：`engine:exam` 的 commonTest 夹具 `ExamFixtures.examplePaper()` 仍调用
 * `mockRepositories(...).papers.paper(...)`，而 engine 不在本卡允许修改的路径内。
 * 正式代码不再使用；W-06 把该夹具改到 [samplePaper] 后删除本函数与 [SampleContent]。
 */
@Suppress("UNUSED_PARAMETER")
fun mockRepositories(clock: Clock): SampleContent = SampleContent

/** 旧容器的取卷外观，只为 engine:exam 夹具保留。 */
object SampleContent {
    val papers: SamplePapers = SamplePapers
}

object SamplePapers {
    suspend fun paper(paperId: String): Paper = samplePaper(paperId)
}
