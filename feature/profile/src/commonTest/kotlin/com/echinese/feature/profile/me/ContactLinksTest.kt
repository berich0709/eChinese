package com.echinese.feature.profile.me

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.config.SupportContact
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Y-05「我的」页联系老师：深链构造与空配置。 */
class ContactLinksTest {
    private val greeting = "Halo, saya Rina (HSK 3) dari eChinese, mau tanya…"

    @Test
    fun whatsapp号码只保留数字() {
        assertEquals("6281234567890", ContactLinks.phoneDigits("+62 812-3456-7890"))
    }

    @Test
    fun whatsapp链接对问候语做URL编码() {
        assertEquals(
            "https://wa.me/6281234567890?text=" +
                "Halo%2C%20saya%20Rina%20%28HSK%203%29%20dari%20eChinese%2C%20mau%20tanya%E2%80%A6",
            ContactLinks.whatsAppUrl("+62 812-3456-7890", greeting),
        )
    }

    @Test
    fun line链接去掉at前缀() {
        assertEquals("https://line.me/R/ti/p/@echinese", ContactLinks.lineUrl(" @echinese "))
    }

    @Test
    fun 邮箱走mailto() {
        assertEquals("mailto:guru@echinese.app", ContactLinks.mailUrl(" guru@echinese.app "))
    }

    @Test
    fun 渠道按WhatsAppLINE和邮箱顺序生成() {
        val channels = ContactLinks.channels(
            SupportContact(whatsapp = "+62 812-3456-7890", line = "@echinese", email = "guru@echinese.app"),
            greeting,
        )
        assertEquals(
            listOf(ContactLinks.WHATSAPP, ContactLinks.LINE, ContactLinks.EMAIL),
            channels.map { it.type },
        )
        assertEquals("https://wa.me/6281234567890?text=${ContactLinks.percentEncode(greeting)}", channels[0].url)
        assertEquals("https://line.me/R/ti/p/@echinese", channels[1].url)
        assertEquals("mailto:guru@echinese.app", channels[2].url)
    }

    @Test
    fun support为空时没有任何渠道() {
        assertTrue(ContactLinks.channels(SupportContact(), greeting).isEmpty())
    }

    @Test
    fun 只配邮箱也显示一个渠道() {
        val channels = ContactLinks.channels(SupportContact(email = "guru@echinese.app"), greeting)
        assertEquals(listOf(ContactLinks.EMAIL), channels.map { it.type })
    }

    @Test
    fun 中文问候语按UTF8编码() {
        val text = Strings(Langs.ZH, listOf(MeStrings)).format("profile.me.contact.greeting", "同学", 5)
        val encoded = ContactLinks.percentEncode(text)
        assertTrue(encoded.contains("%E4%BD%A0%E5%A5%BD"), encoded)
        assertTrue(encoded.contains("%EF%BC%88HSK%205%EF%BC%89"), encoded)
        assertTrue(encoded.none { it in '一'..'鿿' }, encoded)
    }
}
