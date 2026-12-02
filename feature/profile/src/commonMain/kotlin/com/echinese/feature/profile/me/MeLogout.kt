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

/*
 * 设置页「账号与安全」里的退出登录面板。
 * 演示账号的保存 / 清空分支已删除（2026-12-02 产品负责人）：所有账号退出统一走 AuthApi.signOut + 本地登出，
 * 学习记录清空仍由「我的」页的演示数据工具负责，二者不混在一起。
 */

/** 有会话（包括游客）才显示退出入口。 */
internal fun canSignOut(session: Session?): Boolean = session != null

/**
 * 退出登录的二次确认面板（designsystem [BottomSheet]）：标题、说明、「退出登录」+「取消」。
 * 点按钮先关闭面板再回调 [onSignOut]；真正的远端 / 本地登出由调用方在协程里执行，面板不直接调用仓库。
 */
@Composable
internal fun MeLogoutSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit,
) {
    if (!visible) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    BottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            EText(
                text = s["profile.logout"],
                style = TextStyles.H2,
                color = t.colors.ink,
                maxLines = 1,
            )
            Spacer(Modifier.height(t.spacing.sm))
            EText(
                text = s["profile.logout.message"],
                style = TextStyles.Body,
                color = t.colors.muted,
            )
            Spacer(Modifier.height(t.spacing.xl))
            PrimaryButton(
                text = s["profile.logout.confirm"],
                onClick = { onDismiss(); onSignOut() },
                modifier = Modifier.fillMaxWidth(),
            )
            GhostButton(
                text = s["profile.logout.cancel"],
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                color = t.colors.muted,
            )
        }
    }
}
