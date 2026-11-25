package com.echinese.feature.learn.home

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.config.SupportContact
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Y-05 深链纯函数：号码清洗、LINE id、百分号编码、渠道顺序与「support 为空不显示」。 */
class AskTeacherLinksTest {
    private val greeting = "Halo, saya Rina (HSK 3) dari eChinese, mau tanya…"

    @Test
    fun 文案三语一致() {
        assertTrue(AskTeacherStrings.problems().isEmpty(), AskTeacherStrings.problems().toString())
    }

    @Test
    fun whatsapp号码只保留数字() {
        assertEquals("6281234567890", AskTeacherLinks.phoneDigits("+62 812-3456-7890"))
        assertEquals("62812", AskTeacherLinks.phoneDigits(" +62 (812) "))
    }

    @Test
    fun whatsapp链接对问候语做URL编码() {
        assertEquals(
            "https://wa.me/6281234567890?text=" +
                "Halo%2C%20saya%20Rina%20%28HSK%203%29%20dari%20eChinese%2C%20mau%20tanya%E2%80%A6",
            AskTeacherLinks.whatsAppUrl("+62 812-3456-7890", greeting),
        )
    }

    @Test
    fun line链接去掉at前缀() {
        assertEquals("https://line.me/R/ti/p/@echinese", AskTeacherLinks.lineUrl(" @echinese "))
        assertEquals("echinese", AskTeacherLinks.lineId(" @echinese "))
    }

    @Test
    fun 百分号编码按UTF8处理中文与保留字符() {
        assertEquals("%E4%BD%A0%E5%A5%BD", AskTeacherLinks.percentEncode("你好"))
        assertEquals("a%20b%26c%3Fd%3De", AskTeacherLinks.percentEncode("a b&c?d=e"))
        assertEquals("A-z_0.9~", AskTeacherLinks.percentEncode("A-z_0.9~"))
    }

    @Test
    fun 没有配置时不显示任何渠道() {
        assertTrue(AskTeacherLinks.channels(SupportContact(), greeting).isEmpty())
        // 首页模块只做 WhatsApp / LINE；只有邮箱不算「问老师」入口。
        assertTrue(AskTeacherLinks.channels(SupportContact(email = "guru@echinese.app"), greeting).isEmpty())
    }

    @Test
    fun 渠道按WhatsApp和LINE顺序生成() {
        val channels = AskTeacherLinks.channels(
            SupportContact(whatsapp = "+62 812-3456-7890", line = "@echinese"),
            greeting,
        )
        assertEquals(listOf(AskTeacherLinks.WHATSAPP, AskTeacherLinks.LINE), channels.map { it.type })
        assertEquals("https://wa.me/6281234567890?text=${AskTeacherLinks.percentEncode(greeting)}", channels[0].url)
        assertEquals("https://line.me/R/ti/p/@echinese", channels[1].url)
    }

    @Test
    fun 问候语含昵称与级别() {
        val strings = Strings(Langs.ID, listOf(AskTeacherStrings))
        assertEquals(
            "Halo, saya Rina (HSK 3) dari eChinese, mau tanya…",
            strings.format("learn.ask.greeting", "Rina", 3),
        )
        assertEquals(
            "你好，我是 同学（HSK 5），来自 eChinese，想请教…",
            Strings(Langs.ZH, listOf(AskTeacherStrings)).format("learn.ask.greeting", "同学", 5),
        )
    }

    @Test
    fun 打开失败提示按渠道区分() {
        assertEquals("learn.ask.missing.whatsapp", missingKey(AskTeacherLinks.WHATSAPP))
        assertEquals("learn.ask.missing.line", missingKey(AskTeacherLinks.LINE))
    }
}
