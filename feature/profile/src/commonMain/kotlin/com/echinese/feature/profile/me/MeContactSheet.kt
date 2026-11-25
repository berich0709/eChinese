package com.echinese.feature.profile.me

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.UriHandler
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.config.SupportContact
import com.echinese.core.platform.api.Links

/**
 * 「联系老师」渠道面板（IM 一期，需求池 18）：不内置聊天，只把用户带到 WhatsApp / LINE / 邮箱。
 *
 * 面板复用 designsystem 的 [BottomSheet] 与「我的」页的 MenuGroup / MenuRow；
 * 深链由 [ContactLinks] 构造，打开失败时把三语文案交给 MeScreen 的 Toast 显示。
 */
@Composable
internal fun ContactSheet(
    support: SupportContact,
    displayName: String,
    level: Int?,
    links: Links,
    onDismiss: () -> Unit,
    onMissing: (String) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val name = displayName.trim().ifBlank { strings["profile.me.guest"] }
    val greeting = strings.format("profile.me.contact.greeting", name, level ?: FALLBACK_LEVEL)
    val channels = ContactLinks.channels(support, greeting)
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = strings["profile.me.contact.title"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.sm))
        EText(
            text = strings["profile.me.contact.subtitle"],
            style = TextStyles.Small,
            color = t.colors.muted,
            maxLines = 2,
        )
        Spacer(Modifier.height(t.spacing.md))
        MenuGroup {
            channels.forEachIndexed { index, channel ->
                MenuRow(
                    icon = channelIcon(channel.type),
                    label = strings[channelLabelKey(channel.type)],
                    value = channelValue(support, channel.type),
                    first = index == 0,
                    onClick = {
                        onDismiss()
                        if (!links.open(channel.url)) onMissing(strings[missingKey(channel.type)])
                    },
                )
            }
        }
    }
}

/** 一个可打开的联系渠道：类型与已经构造好的深链。 */
internal data class ContactChannel(val type: String, val url: String)

/**
 * 深链构造（commonMain 纯函数，单测直接覆盖）：
 * - WhatsApp：`https://wa.me/<纯数字>?text=<百分号编码的问候语>`；
 * - LINE：`https://line.me/R/ti/p/@<id>`；
 * - 邮箱：`mailto:<email>`。
 */
internal object ContactLinks {
    const val WHATSAPP = "whatsapp"
    const val LINE = "line"
    const val EMAIL = "email"

    fun channels(support: SupportContact, greeting: String): List<ContactChannel> = buildList {
        support.whatsapp?.takeIf { it.isNotBlank() }?.let {
            add(ContactChannel(WHATSAPP, whatsAppUrl(it, greeting)))
        }
        support.line?.takeIf { it.isNotBlank() }?.let {
            add(ContactChannel(LINE, lineUrl(it)))
        }
        support.email?.takeIf { it.isNotBlank() }?.let {
            add(ContactChannel(EMAIL, mailUrl(it)))
        }
    }

    fun phoneDigits(raw: String): String = raw.filter { it.isDigit() }

    fun lineId(raw: String): String = raw.trim().removePrefix("@").trim()

    fun whatsAppUrl(rawPhone: String, greeting: String): String =
        "https://wa.me/${phoneDigits(rawPhone)}?text=${percentEncode(greeting)}"

    fun lineUrl(rawId: String): String = "https://line.me/R/ti/p/@${lineId(rawId)}"

    fun mailUrl(rawEmail: String): String = "mailto:${rawEmail.trim()}"

    /** RFC 3986 严格百分号编码：保留 unreserved 字符，其余按 UTF-8 字节编码。 */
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

/**
 * 把 Compose 的 [UriHandler] 适配成 [Links]，供「我的」页使用。
 *
 * 为什么不用 `g.platform.links`：`MeTab` 的注册行在 shell/Plugins.kt，本卡只允许追加注册行、
 * 不允许改已有行，所以拿不到 PlatformServices；UriHandler 在 Android 上同样是 ACTION_VIEW，
 * 行为一致。打开失败（没有对应 App）返回 false，由面板提示。
 */
internal class UriHandlerLinks(private val handler: UriHandler) : Links {
    override fun open(url: String): Boolean = try {
        handler.openUri(url)
        true
    } catch (e: Exception) {
        false
    }
}

private fun channelIcon(type: String) = when (type) {
    ContactLinks.WHATSAPP -> EIcons.WhatsApp
    ContactLinks.LINE -> EIcons.Wa
    else -> EIcons.Mail
}

private fun channelLabelKey(type: String): String = when (type) {
    ContactLinks.WHATSAPP -> "profile.me.contact.whatsapp"
    ContactLinks.LINE -> "profile.me.contact.line"
    else -> "profile.me.contact.email"
}

private fun channelValue(support: SupportContact, type: String): String? = when (type) {
    ContactLinks.WHATSAPP -> support.whatsapp
    ContactLinks.LINE -> support.line
    else -> support.email
}

private fun missingKey(type: String): String = when (type) {
    ContactLinks.WHATSAPP -> "profile.me.contact.missing.whatsapp"
    ContactLinks.LINE -> "profile.me.contact.missing.line"
    else -> "profile.me.contact.missing.email"
}

private const val FALLBACK_LEVEL = 1
