package com.echinese.feature.learn.home

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 学习首页「问老师」模块的文案（前缀 learn.ask.）。
 *
 * 模块在自己的子包里带一张文案表（AGENTS §3.4），由 shell 的 Plugins.strings 注册；
 * 问候语也在这里：它是深链里的一段固定句式，三种语言各一份，昵称与级别由界面填。
 */
object AskTeacherStrings : StringTable {
    override val prefix = "learn.ask."
    override val id = mapOf(
        "learn.ask.title" to "Ada pertanyaan? Tanya guru",
        "learn.ask.whatsapp" to "WhatsApp",
        "learn.ask.line" to "LINE",
        "learn.ask.guest" to "Teman",
        "learn.ask.greeting" to "Halo, saya {0} (HSK {1}) dari eChinese, mau tanya…",
        "learn.ask.missing.whatsapp" to "WhatsApp belum terpasang",
        "learn.ask.missing.line" to "LINE belum terpasang",
    )
    override val en = mapOf(
        "learn.ask.title" to "Questions? Ask a teacher",
        "learn.ask.whatsapp" to "WhatsApp",
        "learn.ask.line" to "LINE",
        "learn.ask.guest" to "Friend",
        "learn.ask.greeting" to "Hi, I'm {0} (HSK {1}) from eChinese, I'd like to ask…",
        "learn.ask.missing.whatsapp" to "WhatsApp isn't installed",
        "learn.ask.missing.line" to "LINE isn't installed",
    )
    override val zh = mapOf(
        "learn.ask.title" to "有问题？问老师",
        "learn.ask.whatsapp" to "WhatsApp",
        "learn.ask.line" to "LINE",
        "learn.ask.guest" to "同学",
        "learn.ask.greeting" to "你好，我是 {0}（HSK {1}），来自 eChinese，想请教…",
        "learn.ask.missing.whatsapp" to "没有安装 WhatsApp",
        "learn.ask.missing.line" to "没有安装 LINE",
    )
}
