package com.echinese.feature.learn.layout.path

import com.echinese.core.designsystem.i18n.StringTable

/** 路径布局文案（前缀 learn.path.）。{0}/{1} 为单元序号，单元标题来自课程树内容。 */
object PathStrings : StringTable {
    override val prefix = "learn.path."
    override val id = mapOf(
        "learn.path.unit.banner" to "BAGIAN {0} · UNIT {1}",
        "learn.path.unit.separator" to "UNIT {0} · {1}",
    )
    override val en = mapOf(
        "learn.path.unit.banner" to "SECTION {0} · UNIT {1}",
        "learn.path.unit.separator" to "UNIT {0} · {1}",
    )
    override val zh = mapOf(
        "learn.path.unit.banner" to "第 {0} 部分 · 第 {1} 单元",
        "learn.path.unit.separator" to "第 {0} 单元 · {1}",
    )
}
