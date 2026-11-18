package com.echinese.interactions.objective.charcompose

import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase

/**
 * 部首组字的纯逻辑（不依赖 Compose，单测直接覆盖）：
 * 填入第一个空槽、点槽位取出、把作答映射回槽位和候选区。
 *
 * 规则：
 * - 只接受 payload 里存在的部件 id，重复放入原样返回；
 * - 槽位按作答顺序填满，超过槽位数的作答被截断；
 * - 取出最后一个部件后返回 null，引擎据此禁用「检查」。
 */
internal object CharComposeLogic {
    fun place(
        current: CharComposeResponse?,
        payload: CharComposePayload,
        partId: String,
    ): CharComposeResponse? {
        if (payload.parts.none { it.id == partId }) return current
        val known = payload.parts.mapTo(mutableSetOf()) { it.id }
        val order = current?.order.orEmpty().filter { it in known }.distinct().take(payload.structure.slotCount)
        if (partId in order) return current
        if (order.size >= payload.structure.slotCount) return current
        return CharComposeResponse(order + partId)
    }

    fun remove(current: CharComposeResponse?, partId: String): CharComposeResponse? {
        val next = current?.order.orEmpty().filterNot { it == partId }
        return next.takeIf { it.isNotEmpty() }?.let(::CharComposeResponse)
    }

    /** 槽位列表，长度固定为结构槽位数；空槽是 null。 */
    fun slots(payload: CharComposePayload, current: CharComposeResponse?): List<ComposePart?> {
        val byId = payload.parts.associateBy { it.id }
        val picked = current?.order.orEmpty()
            .mapNotNull { byId[it] }
            .distinctBy { it.id }
            .take(payload.structure.slotCount)
        return List(payload.structure.slotCount) { picked.getOrNull(it) }
    }

    /** 槽位全部填满才产生完整作答；否则返回 null，引擎据此禁用「检查」。 */
    fun completeResponse(current: CharComposeResponse?, payload: CharComposePayload): CharComposeResponse? {
        val filled = slots(payload, current)
        if (filled.any { it == null }) return null
        return CharComposeResponse(filled.mapNotNull { it?.id })
    }

    /** 还留在候选区的部件（含干扰项）。 */
    fun available(payload: CharComposePayload, current: CharComposeResponse?): List<ComposePart> {
        val picked = current?.order.orEmpty().toSet()
        return payload.parts.filterNot { it.id in picked }
    }

    /** 检查通过后，字框用完整汉字替换部件；考试模式不逐题泄露对错。 */
    fun showsComposed(phase: StepPhase, result: ScoreResult?, mode: StepMode): Boolean {
        if (phase == StepPhase.Answering || mode == StepMode.Exam) return false
        return (result as? ScoreResult.Graded)?.correct == true
    }
}
