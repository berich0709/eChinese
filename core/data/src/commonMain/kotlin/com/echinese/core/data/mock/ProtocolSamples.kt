package com.echinese.core.data.mock

import com.echinese.core.model.EJson
import com.echinese.core.model.exam.Paper

/*
 * 协议示例（core:model 的 commonTest/resources）里的旧试卷。
 *
 * 只给测试用：正式代码只走内容模型 → 播放协议（PaperAssembler），不再读这份示例。
 */

/** 示例模考卷（id = pp-hsk4-m1）；传别的 id 时原样改 id（与旧 Mock 行为一致）。 */
fun samplePaper(paperId: String = SAMPLE_PAPER_ID): Paper {
    val paper = EJson.decodeFromString(Paper.serializer(), MockJson["exam/paper_hsk4_mock1.json"])
    return if (paper.id == paperId) paper else paper.copy(id = paperId)
}

const val SAMPLE_PAPER_ID: String = "pp-hsk4-m1"
