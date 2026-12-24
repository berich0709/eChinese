package com.echinese.feature.profile.security

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 账户身份上下文卡（REQ-018 `GET /v1/me/capabilities`）：
 * 展示当前账户拥有的上下文（如 `learner` / `staff`）及 root / 平台权限数。
 */
@Composable
internal fun AccountCapabilitiesCard(
    state: AccountSecurityExtendedUiState,
    onRetry: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(s["profile.sec.identity.title"], style = TextStyles.Title, color = t.colors.ink)
            when {
                state.capabilitiesLoading -> {
                    EText(s["profile.security.loading"], style = TextStyles.Small, color = t.colors.muted)
                }

                state.capabilitiesErrorKey != null -> {
                    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                        EText(s[state.capabilitiesErrorKey], style = TextStyles.Small, color = t.colors.bad)
                        SmallButton(text = s["profile.security.retry"], onClick = onRetry, primary = true)
                    }
                }

                else -> {
                    val caps = state.capabilities
                    val contexts = caps?.contexts.orEmpty().ifEmpty { listOf("learner") }
                    Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                        contexts.forEach { ctx ->
                            val (label, tone) = when (ctx) {
                                "staff" -> s["profile.sec.identity.staff"] to BadgeTone.Gold
                                "learner" -> s["profile.sec.identity.learner"] to BadgeTone.Brand
                                else -> ctx to BadgeTone.Neutral
                            }
                            StatusBadge(text = label, tone = tone)
                        }
                        if (caps?.isRoot == true) {
                            StatusBadge(text = s["profile.sec.identity.root"], tone = BadgeTone.Danger)
                        }
                    }
                    val permCount = caps?.platform?.size ?: 0
                    if (permCount > 0) {
                        EText(
                            text = s.format("profile.sec.identity.platform_count", permCount),
                            style = TextStyles.Micro,
                            color = t.colors.muted,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 个人数据自助导出卡（REQ-018 `GET /v1/me/export`）：
 * 点击导出拉取本人数据 JSON 并唤起系统分享；导出成功后展示模块数与字节摘要并可再次分享。
 */
@Composable
internal fun AccountDataExportCard(
    state: AccountSecurityExtendedUiState,
    onExport: () -> Unit,
    onShareAgain: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(s["profile.sec.export.title"], style = TextStyles.Title, color = t.colors.ink)
            EText(s["profile.sec.export.desc"], style = TextStyles.Small, color = t.colors.muted)
            if (state.exportedJson != null) {
                EText(
                    text = s.format("profile.sec.export.summary", state.exportedModuleCount, state.exportedBytes),
                    style = TextStyles.Micro,
                    color = t.colors.okDark,
                )
            }
            PrimaryButton(
                text = if (state.exporting) s["profile.sec.export.exporting"] else s["profile.sec.export.action"],
                onClick = onExport,
                enabled = !state.exporting,
            )
            if (state.exportedJson != null && !state.exporting) {
                LineButton(
                    text = s["profile.sec.export.share_again"],
                    onClick = onShareAgain,
                )
            }
        }
    }
}
