package com.echinese.feature.learn.home

import com.echinese.core.model.config.SupportContact

/**
 * 「问老师」深链的纯构造（IM 一期，需求池 18；不内置聊天，不引 SDK）。
 *
 * - WhatsApp：`https://wa.me/<去掉 + 和空格的数字>?text=<URL 编码的问候语>`；
 * - LINE：`https://line.me/R/ti/p/@<id>`。
 *
 * 问候语是普通文本，必须按 UTF-8 做百分号编码（空格是 %20，不是 +），
 * 否则中文、`…`、逗号会在部分系统浏览器里被截断。不依赖平台 URL 编码器，commonMain 可直接测。
 */
internal object AskTeacherLinks {
    const val WHATSAPP = "whatsapp"
    const val LINE = "line"

    /** 按配置顺序给出首页模块要显示的渠道；只有 WhatsApp / LINE 才算「问老师」入口。 */
    fun channels(support: SupportContact, greeting: String): List<AskChannel> = buildList {
        support.whatsapp?.takeIf { it.isNotBlank() }?.let { add(AskChannel(WHATSAPP, whatsAppUrl(it, greeting))) }
        support.line?.takeIf { it.isNotBlank() }?.let { add(AskChannel(LINE, lineUrl(it))) }
    }

    /** 号码清洗：去掉 `+`、空格、括号和横线，只留数字。 */
    fun phoneDigits(raw: String): String = raw.filter { it.isDigit() }

    /** LINE 官方账号 id：去掉首尾空白与可选的 `@`。 */
    fun lineId(raw: String): String = raw.trim().removePrefix("@").trim()

    fun whatsAppUrl(rawPhone: String, greeting: String): String =
        "https://wa.me/${phoneDigits(rawPhone)}?text=${percentEncode(greeting)}"

    fun lineUrl(rawId: String): String = "https://line.me/R/ti/p/@${lineId(rawId)}"

    /** RFC 3986 严格百分号编码：保留 unreserved 字符，其余按 UTF-8 字节编码成大写十六进制。 */
    fun percentEncode(value: String): String {
        val out = StringBuilder(value.length * 3)
        for (byte in value.encodeToByteArray()) {
            val code = byte.toInt() and 0xFF
            val char = code.toChar()
            if (char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' || char == '-' || char == '_' || char == '.' || char == '~') {
                out.append(char)
            } else {
                out.append('%')
                out.append(HEX[code shr 4])
                out.append(HEX[code and 0x0F])
            }
        }
        return out.toString()
    }

    private const val HEX = "0123456789ABCDEF"
}

/** 一个可点的联系渠道：类型（whatsapp / line）与已经构造好的深链。 */
internal data class AskChannel(val type: String, val url: String)
