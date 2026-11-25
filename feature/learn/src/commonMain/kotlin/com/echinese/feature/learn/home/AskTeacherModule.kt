package com.echinese.feature.learn.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.data.api.StudyRepository
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.HomeModule
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.study.Goal
import com.echinese.core.platform.api.Links
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject

/**
 * 学习首页「问老师」模块（type = ask_teacher，IM 一期，需求池 18）。
 *
 * 服务端在 AppConfig.support 里给 WhatsApp / LINE 时显示一张小卡：老师头像占位 + 标题 +
 * 按配置出现的渠道按钮；点了直接打开深链，App 本身不内置聊天。support 为空时整张卡不渲染。
 *
 * 深链在 [AskTeacherLinks] 里构造。问候语需要学员昵称与当前级别，而 [HomeModule.Content] 只拿得到
 * 模块配置 JSON，所以昵称 / 级别从构造参数注入的账号与学习仓库取；没有注入时用游客称呼和 HSK 1
 * （单测 / 预览场景）。
 */
class AskTeacherModule(
    private val config: ConfigRepository,
    private val links: Links,
    private val account: AccountRepository? = null,
    private val study: StudyRepository? = null,
) : HomeModule {
    override val type: String = "ask_teacher"

    @Composable
    override fun Content(config: JsonObject, nav: Navigator) {
        val appConfig by this.config.config.collectAsState()
        val fallbackSession = remember { MutableStateFlow<Session?>(null) }
        val fallbackGoal = remember { MutableStateFlow<Goal?>(null) }
        val session by (account?.session ?: fallbackSession).collectAsState()
        val goal by (study?.goal() ?: fallbackGoal).collectAsState()
        val strings = LocalStrings.current
        val greeting = strings.format(
            "learn.ask.greeting",
            session?.displayName?.trim().orEmpty().ifBlank { strings["learn.ask.guest"] },
            goal?.level ?: FALLBACK_LEVEL,
        )
        val channels = AskTeacherLinks.channels(appConfig.support, greeting)
        if (channels.isEmpty()) return
        val feedback = LocalHomeModuleFeedback.current
        AskTeacherCard(
            channels = channels,
            onOpen = { channel ->
                if (!links.open(channel.url)) feedback?.invoke(strings[missingKey(channel.type)])
            },
        )
    }
}

/** 一张小卡：头像占位 + 「有问题？问老师」+ 按渠道数并排的按钮。 */
@Composable
private fun AskTeacherCard(channels: List<AskChannel>, onOpen: (AskChannel) -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                Box(
                    Modifier.size(AvatarSize).clip(CircleShape).background(t.colors.brandSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    EIcon(EIcons.Me, t.colors.brandInk, size = AvatarIconSize)
                }
                EText(
                    text = strings["learn.ask.title"],
                    modifier = Modifier.weight(1f),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 2,
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                channels.forEach { channel ->
                    val whatsapp = channel.type == AskTeacherLinks.WHATSAPP
                    LineButton(
                        text = strings[if (whatsapp) "learn.ask.whatsapp" else "learn.ask.line"],
                        onClick = { onOpen(channel) },
                        modifier = Modifier.weight(1f),
                        leadingIcon = if (whatsapp) EIcons.WhatsApp else EIcons.Line,
                    )
                }
            }
        }
    }
}

/** 打开失败时给宿主的提示键；目前只有 WhatsApp / LINE 两个渠道。 */
internal fun missingKey(type: String): String =
    if (type == AskTeacherLinks.WHATSAPP) "learn.ask.missing.whatsapp" else "learn.ask.missing.line"

private val AvatarSize = 40.dp
private val AvatarIconSize = 24.dp

/** 没有目标时（预览 / 单测）问候语里的级别兜底。 */
private const val FALLBACK_LEVEL = 1
