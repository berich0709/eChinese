package com.echinese.feature.profile.me

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.AccountRepository
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.feature.profile.isDemoAccount

/*
 * 「我的」页的退出登录入口与面板。
 * 旧设置页 ProfileScreen 删除后入口丢失（W-01 回归）：这里恢复入口，面板和按钮都放在本文件，
 * MeScreen 只负责挂一行入口并把页面状态传进来。
 */

/** 退出登录的两种面板：演示账号询问是否保存本机进度，其他账号只需二次确认。 */
internal enum class LogoutSheet { Demo, Confirm }

/**
 * 会话决定退出入口与面板类型：没有会话时不显示入口（返回 null）；
 * 演示账号先问保存 / 清空，其他账号（手机号、邮箱、机构）直接确认退出。
 */
internal fun logoutSheet(session: Session?): LogoutSheet? = when {
    session == null -> null
    isDemoAccount(session) -> LogoutSheet.Demo
    else -> LogoutSheet.Confirm
}

/**
 * 「我的」页底部的一行「退出登录」（原型 .mrow.red）：红字 + 退出图标，点开后由 [MeLogoutSheet] 承接。
 * 只发事件（[onOpen]），不抓取任何仓库；没有会话时整行不渲染。
 */
@Composable
internal fun MeLogoutRow(account: AccountRepository, onOpen: (LogoutSheet) -> Unit) {
    val session by account.session.collectAsState()
    val kind = logoutSheet(session) ?: return
    MenuGroup {
        MenuRow(
            icon = EIcons.Logout,
            label = LocalStrings.current["profile.logout"],
            onClick = { onOpen(kind) },
            danger = true,
            showChevron = false,
            first = true,
        )
    }
}

/**
 * 退出登录的底部面板（designsystem [BottomSheet]）：演示账号保存进度 / 不保存清空 + 取消，
 * 其他账号只有「退出登录」+ 取消。文案全部来自 [LocalStrings]（profile.logout*）。
 *
 * 点按钮先关闭面板再回调 [onSignOut]（saveProgress = false 表示清空本机进度）；
 * 真正的 signOut 与清空由 MeTab 在协程里执行，面板不直接调用仓库。
 */
@Composable
internal fun MeLogoutSheet(
    kind: LogoutSheet?,
    onDismiss: () -> Unit,
    onSignOut: (saveProgress: Boolean) -> Unit,
) {
    if (kind == null) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            EText(
                text = if (kind == LogoutSheet.Demo) s["profile.logout.demo.title"] else s["profile.logout"],
                style = TextStyles.H2,
                color = t.colors.ink,
                maxLines = 1,
            )
            if (kind == LogoutSheet.Demo) {
                Spacer(Modifier.height(t.spacing.sm))
                EText(
                    text = s["profile.logout.demo.message"],
                    style = TextStyles.Body,
                    color = t.colors.muted,
                )
                Spacer(Modifier.height(t.spacing.xl))
                PrimaryButton(
                    text = s["profile.logout.demo.save"],
                    onClick = { onDismiss(); onSignOut(true) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(t.spacing.xs))
                GhostButton(
                    text = s["profile.logout.demo.discard"],
                    onClick = { onDismiss(); onSignOut(false) },
                    modifier = Modifier.fillMaxWidth(),
                    color = t.colors.badDark,
                )
            } else {
                Spacer(Modifier.height(t.spacing.xl))
                PrimaryButton(
                    text = s["profile.logout"],
                    onClick = { onDismiss(); onSignOut(true) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            GhostButton(
                text = s["profile.logout.demo.cancel"],
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                color = t.colors.muted,
            )
        }
    }
}
