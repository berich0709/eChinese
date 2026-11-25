package com.echinese.core.data.study

import com.echinese.core.model.study.PaperResult

/*
 * V-16：试卷历史成绩（P23 模考报告）。
 *
 * 契约里试卷列表只带最近一次成绩（PaperSummary.lastResult）；报告页还要「和上次比」，
 * 所以本机交卷时保留上一条成绩，按卷 id 读最近两次。没有交过卷时返回空列表。
 */

/** 本机保存的试卷成绩历史（最新在前）。 */
interface PaperHistory {
    /** 该卷最近 [limit] 次成绩，最新的在前；没交过卷时为空列表。 */
    suspend fun results(paperId: String, limit: Int = DEFAULT_LIMIT): List<PaperResult>

    companion object {
        /** 报告只需要「这次」和「上次」两条。 */
        const val DEFAULT_LIMIT = 2
    }
}
