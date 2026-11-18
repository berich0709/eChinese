package com.echinese.engine.scoring.api

import com.echinese.core.model.Keyed
import com.echinese.core.model.Registry
import com.echinese.core.model.content.ScoringSpec
import com.echinese.core.model.score.ScoreResult
import kotlinx.serialization.json.JsonObject

/**
 * 判分规则（声明式，纯逻辑，规则与服务端对齐，同一份规则两端都能执行）。
 * [type] 是开放集合：exact / set / order / per_blank / numeric / stroke / remote / teacher ……
 *
 * 作答结果的约定（由各插件的 encodeResponse 产出）：
 * - 单答案（单选、判断）：{"answer": <值>}
 * - 多选：{"answer": ["a","c"]}；配对：{"answer": [["l1","r3"], ...]}（不用 pairs 等别名）
 * - 填空、句库匹配：{"blanks": [...]}
 * - 组句、部首组字：{"order": [...]}
 * - 描红：{"strokes": [{"points": [[x,y], ...]}, ...]}
 * - 录音：{"audioRef": "...", "durationMs": 1234}
 *
 * 判分结果约定：Graded.detail 里放 "expected"（标准答案，与作答同构），插件据此在检查后标出正确项。
 */
interface ScoringRule : Keyed {
    fun score(spec: JsonObject, response: JsonObject): ScoreResult
}

/** 判分入口：按 [ScoringSpec.rule] 找规则；没有规则（展示类步骤）或规则未注册时返回 Ungraded。 */
class ScoringEngine(rules: List<ScoringRule>) {
    private val registry = Registry(rules)

    val supportedRules: Set<String> get() = registry.types

    fun score(spec: ScoringSpec?, response: JsonObject?): ScoreResult {
        if (spec == null || response == null) return ScoreResult.Ungraded
        val rule = registry[spec.rule] ?: return ScoreResult.Ungraded
        return runCatching { rule.score(spec.spec, response) }.getOrElse { ScoreResult.Ungraded }
    }
}
