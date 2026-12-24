package com.echinese.shell.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.AvatarImage
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.icons.LearnerIcons
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.account.Session

/**
 * 插件自声明驱动壳层形态解析：直接读取 [ScreenEntry.shellMode]、[ScreenEntry.ownerTab] 与 [ScreenEntry.skinTier]，
 * 不在 shell 层用 `when (route)` 硬编码任何业务路由。
 */
fun resolveShellMode(isTabRoot: Boolean, entry: ScreenEntry?): ScreenShellMode = when {
    isTabRoot -> ScreenShellMode.Browse
    entry == null -> ScreenShellMode.Immersive
    else -> entry.shellMode
}

fun resolveActiveTab(currentTab: String, isTabRoot: Boolean, entry: ScreenEntry?): String =
    if (isTabRoot) currentTab else (entry?.ownerTab ?: currentTab)

fun resolveSkinTier(isTabRoot: Boolean, entry: ScreenEntry?): Int =
    if (isTabRoot) 1 else (entry?.skinTier ?: 2)

data class LearnerChromeState(
    val online: Boolean,
    val uiLang: LangCode,
    val reviewDueCount: Int = 0,
    val unreadNotifications: Int = 0,
    val onSelectLocale: (LangCode) -> Unit,
    val onSearch: () -> Unit,
    val onNotifications: () -> Unit = {},
    val onOpenAuth: () -> Unit,
    val onOpenMe: () -> Unit,
    val onBrandHome: () -> Unit,
    val onReadingBack: () -> Unit,
)

/**
 * Web Learner `.learner-topbar`（100% 还原 AppShell.tsx 顶栏）。
 */
@Composable
fun LearnerTopBar(
    mode: ScreenShellMode,
    session: Session?,
    chrome: LearnerChromeState,
    modifier: Modifier = Modifier,
) {
    if (mode == ScreenShellMode.Immersive) return
    val c = LocalTokens.current.colors
    val surfaceMode = mode == ScreenShellMode.Reading || mode == ScreenShellMode.Onboarding
    val topBg = if (surfaceMode) c.card else c.bg
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(topBg)
            .then(
                if (surfaceMode) {
                    Modifier.drawBehind {
                        drawLine(
                            color = c.line,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                } else {
                    Modifier
                },
            )
            .statusBarsPadding()
            .defaultMinSize(minHeight = 54.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        if (mode == ScreenShellMode.Reading) {
            ReadingBackButton(onClick = chrome.onReadingBack)
        } else {
            BrandButton(
                clickable = mode == ScreenShellMode.Browse,
                onClick = chrome.onBrandHome,
                modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (mode == ScreenShellMode.Browse) {
                SearchCircleButton(onClick = chrome.onSearch)
                BellCircleButton(
                    unreadCount = chrome.unreadNotifications,
                    onClick = chrome.onNotifications,
                )
            }
            LearnerLocaleMenuPill(
                currentLang = chrome.uiLang,
                onSelect = chrome.onSelectLocale,
            )
            if (mode == ScreenShellMode.Browse) {
                val signedIn = session != null && !session.guest
                if (signedIn) {
                    AvatarCircleButton(
                        avatarUrl = session?.avatarUrl,
                        initial = avatarInitialOf(session),
                        onClick = chrome.onOpenMe,
                    )
                } else {
                    SignInPillButton(onClick = chrome.onOpenAuth)
                }
            }
        }
    }
}

/**
 * Web Learner `.learner-offline-strip`：断网时的琥珀柔和横条。
 */
@Composable
fun LearnerOfflineStrip(modifier: Modifier = Modifier) {
    val c = LocalTokens.current.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(c.goldSoft)
            .drawBehind {
                drawLine(
                    color = c.warningBorder,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = str("nav.offline_banner"),
            style = TextStyles.Small,
            color = c.goldDark,
            align = TextAlign.Center,
        )
    }
}

@Composable
private fun BrandButton(clickable: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalTokens.current.colors
    val sealShape = RoundedCornerShape(LearnerRadiusMd)
    val source = remember { MutableInteractionSource() }
    val rowMod = if (clickable) {
        modifier
            .pressable(source)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp)
    } else {
        modifier.padding(vertical = 4.dp)
    }
    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(sealShape)
                .background(c.brand, sealShape),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = str("nav.seal_char"),
                style = TextStyles.SerifSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                color = c.onBrand,
            )
        }
        EText(
            text = str("nav.brand"),
            style = TextStyles.H2.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            color = c.ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun ReadingBackButton(onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusMd)
    val source = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .pressable(source)
            .clip(shape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EIcon(LearnerIcons.ArrowLeft, c.ink2, size = 18.dp)
        EText(
            text = str("nav.back"),
            style = TextStyles.Body.copy(fontWeight = FontWeight.Medium),
            color = c.ink2,
        )
    }
}

@Composable
private fun SearchCircleButton(onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(34.dp)
            .pressable(source)
            .clip(CircleShape)
            .background(c.card, CircleShape)
            .border(1.dp, c.line, CircleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(
            icon = EIcons.Search,
            tint = c.ink,
            size = 17.dp,
            contentDescription = str("nav.search_aria"),
        )
    }
}

@Composable
private fun BellCircleButton(unreadCount: Int, onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(34.dp)
            .pressable(source)
            .clip(CircleShape)
            .background(c.card, CircleShape)
            .border(1.dp, c.line, CircleShape)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        EIcon(
            icon = EIcons.Bell,
            tint = c.ink,
            size = 17.dp,
            contentDescription = str("nav.notifications_aria"),
        )
        if (unreadCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(c.flame, CircleShape),
            )
        }
    }
}

@Composable
private fun AvatarCircleButton(avatarUrl: String?, initial: String, onClick: () -> Unit) {
    val c = LocalTokens.current.colors
    val source = remember { MutableInteractionSource() }
    if (!avatarUrl.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressable(source)
                .clip(CircleShape)
                .border(1.dp, c.infoBorder, CircleShape)
                .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            AvatarImage(url = avatarUrl, initial = initial, size = 36.dp)
        }
    } else {
        Box(
            modifier = Modifier
                .size(36.dp)
                .pressable(source)
                .clip(CircleShape)
                .background(c.brandSoft, CircleShape)
                .border(1.dp, c.infoBorder, CircleShape)
                .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = initial,
                style = TextStyles.Small.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = c.brand,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SignInPillButton(onClick: () -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    val shape = RoundedCornerShape(t.radii.pill)
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressable(source)
            .clip(shape)
            .background(c.brandSoft, shape)
            .border(1.dp, c.infoBorder, shape)
            .defaultMinSize(minHeight = 34.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = str("nav.sign_in"),
            style = TextStyles.Small.copy(fontWeight = FontWeight.SemiBold),
            color = c.brand,
            maxLines = 1,
        )
    }
}

internal fun avatarInitialOf(session: Session?): String {
    val raw = session?.displayName?.trim().takeUnless { it.isNullOrEmpty() }
        ?: session?.email?.trim().takeUnless { it.isNullOrEmpty() }
        ?: "U"
    return raw.take(1).uppercase()
}
