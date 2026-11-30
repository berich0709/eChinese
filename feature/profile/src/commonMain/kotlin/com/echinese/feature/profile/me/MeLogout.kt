package com.echinese.feature.profile.me

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.account.Session
import com.echinese.feature.profile.isDemoAccount

/*
 * 设置页「账号与安全」里的退出登录面板。
 * 旧「我的」页底部的红色退出行已删除（产品设计 v1 把退出放进设置页），入口由 SettingsScreen 提供。
 */

/** 退出登录的两种面板：演示账号询问是否保存本机进度，其他账号只需二次确认。 */
internal enum class LogoutSheet { Demo, Confirm }

/**
 * 会话决定退出面板类型：没有会话时返回 null（设置页不显示退出入口）；
 * 演示账号先问保存 / 清空，其他账号（手机号、邮箱、机构）直接确认退出。
 */
internal fun logoutSheet(session: Session?): LogoutSheet? = when {
    session == null -> null
    isDemoAccount(session) -> LogoutSheet.Demo
    else -> LogoutSheet.Confirm
}

/**
 * 退出登录的底部面板（designsystem [BottomSheet]）：演示账号保存进度 / 不保存清空 + 取消，
 * 其他账号只有「退出登录」+ 取消。文案全部来自 [LocalStrings]（profile.logout*）。
 *
 * 点按钮先关闭面板再回调 [onSignOut]（saveProgress = false 表示清空本机进度）；
 * 真正的 signOut 与清空由调用方在协程里执行，面板不直接调用仓库。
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
