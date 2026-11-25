package com.echinese.core.data.study

import com.echinese.core.data.api.PaperRepository
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.model.exam.Paper
import com.echinese.core.model.exam.PaperSummary
import com.echinese.core.model.exam.PlacementOutcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/*
 * 旧容器兼容层（重构 W-05）：v1 PaperRepository 的外观，内容试卷的转换交给 [PaperAssembler]。
 *
 * 旧容器只留给 W-08 删除；新代码直接使用 ContentPlayRepository。找不到内容卷（v1 卷、404、离线且无缓存）
 * 时原样交给被包裹的 v1 仓库，v1 的列表、成绩回写、预估分、定级都不受影响。
 */
class V2PaperBridge(
    private val delegate: PaperRepository,
    v2: RepositoriesV2,
) : PaperRepository {

    private val assembler = PaperAssembler(v2.courses, v2.syllabus)

    /** 最近的取卷结果里哪些来自内容模型（考试页据此决定交卷后写 v2 成绩，不用再问一次内容仓库）。 */
    private val served = MutableStateFlow<Set<String>>(emptySet())

    /** [paperId] 最近一次取卷是否由内容模型转换而来（v1 卷、取卷失败都是 false）。 */
    fun isV2Paper(paperId: String): Boolean = paperId in served.value

    override fun papers(subjectId: String, level: String?): Flow<List<PaperSummary>> =
        delegate.papers(subjectId, level)

    override suspend fun paper(paperId: String): Paper {
        // 不是内容卷（v1 内容 / 网络失败 / 内容缺失）时整条链路退回 v1，行为与之前一致。
        val converted = tryOrNull { assembler.paper(paperId) } ?: return delegate.paper(paperId)
        served.update { it + paperId }
        return converted
    }

    override suspend fun recordResult(paperId: String, score: Int, passed: Boolean) =
        delegate.recordResult(paperId, score, passed)

    override fun predictedScore(level: String): Flow<Int?> = delegate.predictedScore(level)

    override suspend fun placementPaper(): Paper = delegate.placementPaper()

    override suspend fun placementOutcome(paperId: String, sectionScores: Map<String, Float>): PlacementOutcome =
        delegate.placementOutcome(paperId, sectionScores)
}
