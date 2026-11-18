package com.echinese.interactions.objective.stroketrace

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 描红插件的界面文案。汉字、拼音、释义、笔画名都来自题目数据；
 * 这里只放工具按钮、提示、计数和无障碍说明。三种语言的键必须一致，单测用 problems() 校验。
 */
object StrokeTraceStrings : StringTable {
    override val prefix = "stroketrace."
    override val id = mapOf(
        "stroketrace.tool.order" to "Urutan",
        "stroketrace.tool.hint" to "Petunjuk",
        "stroketrace.tool.template" to "Template",
        "stroketrace.hint.start" to "Mulai dari titik merah",
        "stroketrace.count" to "{0} / {1}",
        "stroketrace.canvas" to "Area menulis",
    )
    override val en = mapOf(
        "stroketrace.tool.order" to "Stroke order",
        "stroketrace.tool.hint" to "Hint",
        "stroketrace.tool.template" to "Template",
        "stroketrace.hint.start" to "Start at the red dot",
        "stroketrace.count" to "{0} / {1}",
        "stroketrace.canvas" to "Writing area",
    )
    override val zh = mapOf(
        "stroketrace.tool.order" to "笔顺",
        "stroketrace.tool.hint" to "提示",
        "stroketrace.tool.template" to "模板",
        "stroketrace.hint.start" to "从红点起笔",
        "stroketrace.count" to "{0} / {1}",
        "stroketrace.canvas" to "书写区",
    )
}
