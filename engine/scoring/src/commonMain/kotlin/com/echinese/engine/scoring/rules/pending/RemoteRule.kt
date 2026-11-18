package com.echinese.engine.scoring.rules.pending

import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonObject

/**
 * remote：服务端 / AI 判分。
 *
 * 客户端没有服务端结果，判分只返回 [ScoreResult.Pending]（[Grader.Remote]）；
 * 工单号优先取规则参数里的 `ticket`，否则按作答内容生成稳定工单号。
 * 后续由数据层提交作答、轮询或接收推送，再按工单号回填 [ScoreResult.Graded]。
 *
 * 规则参数：`{"ticket": "..."}`（可选）。
 * 作答结果：录音是 `{"audioRef": "...", "durationMs": 1234}`，其他题型按各自约定。
 */
object RemoteRule : ScoringRule {
    override val type = "remote"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult =
        ScoreResult.Pending(by = Grader.Remote, ticket = pendingTicket("remote", spec, response))
}
