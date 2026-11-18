package com.echinese.engine.scoring.api

import com.echinese.core.model.score.ScoreResult
import com.echinese.core.model.score.ScoreUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.JsonObject

/**
 * 待出分服务：remote / teacher 规则返回 Pending 后，引擎把作答提交到这里，出分后从 [updates] 收到通知。
 * 真实实现由后端提供（上传录音 / 作文 → 轮询或推送）；Mock 实现见 rules/pending/MockPendingScoreService。
 *
 * 逐字标注契约（跟读等口语题，Graded.detail）：
 * {"percent": 86, "chars": [{"index":0,"char":"请","ok":true}, ...],
 *  "issues": [{"index":3,"char":"一","kind":"tone"}]}，kind ∈ tone / initial / final / fluency
 */
interface PendingScoreService {
    val updates: Flow<ScoreUpdate>
    fun submit(pending: ScoreResult.Pending, spec: JsonObject, response: JsonObject)
}
