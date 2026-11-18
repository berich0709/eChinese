package com.echinese.feature.learn.nodes

import com.echinese.core.designsystem.i18n.StringTable

/** 节点文案（前缀 learn.node.）。节点标题属于内容数据，不在这里。 */
object NodeStrings : StringTable {
    /** 当前节点 MULAI 气泡的键。 */
    const val START = "learn.node.start"

    override val prefix = "learn.node."
    override val id = mapOf(
        "learn.node.start" to "MULAI",
    )
    override val en = mapOf(
        "learn.node.start" to "START",
    )
    override val zh = mapOf(
        "learn.node.start" to "开始",
    )
}
