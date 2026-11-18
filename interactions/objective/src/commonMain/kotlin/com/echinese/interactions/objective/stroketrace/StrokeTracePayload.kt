package com.echinese.interactions.objective.stroketrace

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.algo.StrokeMatch

/**
 * 一笔的标准数据：name 是内容（横 / 撇 / 捺），path 是可选的 SVG 路径，
 * median 是按书写方向排列的中线点列（0–100 坐标），判分和兜底渲染都用它。
 */
data class TraceStroke(
    val name: String,
    val path: String?,
    val median: List<StrokeMatch.Point>,
)

/**
 * 描红 payload。char / pinyin / meaning 是学习内容，来自题目数据；
 * showTemplate 决定初始是否显示灰色模板（隐藏即默写）。
 */
data class StrokeTracePayload(
    val char: String,
    val pinyin: String?,
    val meaning: LocalizedText?,
    val showTemplate: Boolean,
    val strokes: List<TraceStroke>,
)

/** 用户描的一笔，points 是采样到的轨迹（0–100 坐标）。 */
data class StrokeTraceTrack(val points: List<StrokeMatch.Point>)

/**
 * 描红作答：按书写顺序记录每一笔，编码为 {"strokes":[{"points":[[x,y], ...]}, ...]}，
 * 与 engine:scoring 的 stroke 规则同构。
 */
data class StrokeTraceResponse(val strokes: List<StrokeTraceTrack>)
