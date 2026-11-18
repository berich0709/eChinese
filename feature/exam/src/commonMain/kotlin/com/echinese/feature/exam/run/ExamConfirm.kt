package com.echinese.feature.exam.run

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.echinese.core.designsystem.components.overlay.ConfirmSheet
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 返回 / 交卷 / 交本部分的确认面板（designsystem 的 ConfirmSheet）。
 * 文案和未答数来自 [ConfirmSpec]；主按钮对应「留在这页」，危险按钮对应退出或交卷。
 * 考试板块要求深蓝主按钮，这里只在面板局部把品牌色换成考试色，不改 designsystem。
 */
@Composable
internal fun ExamConfirmSheet(
    spec: ConfirmSpec,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val examTokens = remember(t) {
        t.copy(colors = t.colors.copy(brand = t.colors.exam, brandDark = t.colors.exam2))
    }
    CompositionLocalProvider(LocalTokens provides examTokens) {
        ConfirmSheet(
            title = s[spec.titleKey],
            message = s.format(spec.messageKey, spec.unanswered),
            primaryText = s[spec.primaryKey],
            onPrimary = onDismiss,
            onDismiss = onDismiss,
            dangerText = s[spec.dangerKey],
            onDanger = onConfirm,
        )
    }
}
