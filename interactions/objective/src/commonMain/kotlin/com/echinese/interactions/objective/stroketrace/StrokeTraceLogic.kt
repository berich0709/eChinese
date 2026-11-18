package com.echinese.interactions.objective.stroketrace

import com.echinese.core.model.algo.StrokeMatch
import com.echinese.core.model.algo.StrokeMatch.Verdict

/**
 * 描红的纯逻辑（不依赖 Compose，单测直接覆盖）。
 *
 * 几何判定全部委托给 core:model 的 [StrokeMatch.judge]，这里只负责「按笔顺取下一笔」
 * 和「合格才追加」。乱序、方向反、偏离太远等都由 [StrokeMatch] 给出结论。
 */
internal object StrokeTraceLogic {
    /** 判定 [track] 是否满足第 [completed] 笔（0 起）。没有下一笔时按 TooShort 处理。 */
    fun judge(payload: StrokeTracePayload, completed: Int, track: List<StrokeMatch.Point>): Verdict {
        val expected = payload.strokes.getOrNull(completed) ?: return Verdict.TooShort
        return StrokeMatch.judge(track, expected.median)
    }

    /**
     * 抬笔时的即时判定：只有合格才追加到已完成的笔画里，否则返回 null（保持原进度）。
     * 必须严格按 payload 的笔画顺序，乱序的一笔会被 [Verdict.WrongStart] 拒绝。
     */
    fun accept(
        completed: List<StrokeTraceTrack>,
        payload: StrokeTracePayload,
        track: List<StrokeMatch.Point>,
    ): List<StrokeTraceTrack>? {
        if (payload.strokes.getOrNull(completed.size) == null) return null
        if (judge(payload, completed.size, track) != Verdict.Ok) return null
        return completed + StrokeTraceTrack(track)
    }

    /** 全部笔画都描完才产生可提交的作答；少一笔返回 null，引擎据此禁用「检查」。 */
    fun complete(payload: StrokeTracePayload, tracks: List<StrokeTraceTrack>): StrokeTraceResponse? =
        if (payload.strokes.isNotEmpty() && tracks.size == payload.strokes.size) {
            StrokeTraceResponse(tracks)
        } else {
            null
        }
}
