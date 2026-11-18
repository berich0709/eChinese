package com.echinese.feature.exam.result

import com.echinese.core.data.api.PaperRepository
import com.echinese.engine.exam.api.ExamResult
import kotlinx.coroutines.CancellationException

/**
 * 成绩回写：同一张试卷只调用一次 [PaperRepository.recordResult]。
 * 交卷结果可能因为重组被重复收集，这里用和试卷 id 绑定的标记兜底；
 * 回写失败不阻塞成绩报告（报告本身已经有本次结果）。
 */
internal class ResultRecorder(private val papers: PaperRepository) {
    private var recordedPaperId: String? = null

    suspend fun record(result: ExamResult) {
        if (recordedPaperId == result.paperId) return
        recordedPaperId = result.paperId
        try {
            papers.recordResult(result.paperId, result.total, result.passed ?: false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 成绩回写是尽力而为：失败时保留本次报告，下次交卷 / 进入页面再回写。
        }
    }
}
