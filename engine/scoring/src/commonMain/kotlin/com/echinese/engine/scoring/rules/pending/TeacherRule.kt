package com.echinese.engine.scoring.rules.pending

import com.echinese.core.model.score.Grader
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.scoring.api.ScoringRule
import kotlinx.serialization.json.JsonObject

/**
 * teacher：老师批改。
 *
 * 客户端只返回 [ScoreResult.Pending]（[Grader.Teacher]），成绩页显示「待老师评分」；
 * 老师批改完成后由数据层按工单号回填。工单号的生成规则与 [RemoteRule] 一致。
 *
 * 规则参数：`{"ticket": "..."}`（可选）。
 */
object TeacherRule : ScoringRule {
    override val type = "teacher"

    override fun score(spec: JsonObject, response: JsonObject): ScoreResult =
        ScoreResult.Pending(by = Grader.Teacher, ticket = pendingTicket("teacher", spec, response))
}
