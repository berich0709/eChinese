package com.echinese.feature.profile.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.ConsentRecord
import com.echinese.core.data.api.ConsentStatus
import com.echinese.core.data.api.DeviceSession
import com.echinese.core.data.api.LegalDocument
import com.echinese.core.data.api.LoginEvent
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.formatClock
import com.echinese.core.designsystem.i18n.formatDate
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 账号安全中心（REQ-003 / 004）的四张卡片：
 * 1. 修改密码；2. 登录设备列表（标记当前设备 + 下线）；3. 最近登录记录；4. 条款与隐私同意版本。
 * 拆分出 AccountSecurityScreen.kt，确保单文件 ≤ 400 行。
 */

@Composable
internal fun ChangePasswordCard(
    state: AccountSecurityUiState,
    onCurrentChange: (String) -> Unit,
    onNewChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(s["profile.security.password.title"], style = TextStyles.Title, color = t.colors.ink)
            EText(s["profile.security.password.hint"], style = TextStyles.Small, color = t.colors.muted)
            Spacer(Modifier.height(t.spacing.xs))
            ETextField(
                value = state.currentPassword,
                onValueChange = onCurrentChange,
                placeholder = s["profile.security.password.current"],
                enabled = !state.passwordBusy,
                isError = state.passwordErrorKey != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                password = true,
            )
            ETextField(
                value = state.newPassword,
                onValueChange = onNewChange,
                placeholder = s["profile.security.password.new"],
                enabled = !state.passwordBusy,
                isError = state.passwordErrorKey != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                password = true,
            )
            ETextField(
                value = state.confirmPassword,
                onValueChange = onConfirmChange,
                placeholder = s["profile.security.password.confirm"],
                enabled = !state.passwordBusy,
                isError = state.passwordErrorKey != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                password = true,
            )
            state.passwordErrorKey?.let { key ->
                EText(s[key], style = TextStyles.Small, color = t.colors.bad)
            }
            Spacer(Modifier.height(t.spacing.xs))
            PrimaryButton(
                text = if (state.passwordBusy) {
                    s["profile.security.password.saving"]
                } else {
                    s["profile.security.password.submit"]
                },
                onClick = onSubmit,
                enabled = !state.passwordBusy,
            )
        }
    }
}

@Composable
internal fun DeviceSessionsCard(
    state: AccountSecurityUiState,
    onRevoke: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                EText(s["profile.security.devices.title"], style = TextStyles.Title, color = t.colors.ink)
                EText(s["profile.security.devices.subtitle"], style = TextStyles.Small, color = t.colors.muted)
            }
            when {
                state.sessionsLoading -> {
                    EText(s["profile.security.loading"], style = TextStyles.Small, color = t.colors.muted)
                }

                state.sessionsErrorKey != null -> {
                    ErrorBlock(state.sessionsErrorKey, onRetry)
                }

                state.sessions.isEmpty() -> {
                    EText(s["profile.security.empty"], style = TextStyles.Small, color = t.colors.muted)
                }

                else -> {
                    state.sessions.forEachIndexed { index, device ->
                        if (index > 0) HairlineDivider()
                        DeviceRow(
                            device = device,
                            revoking = state.revokingSessionId == device.id,
                            anyRevoking = state.revokingSessionId != null,
                            onRevoke = { onRevoke(device.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: DeviceSession,
    revoking: Boolean,
    anyRevoking: Boolean,
    onRevoke: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val title = device.userAgent?.takeIf { it.isNotBlank() } ?: s["profile.security.devices.unknown"]
    val timeText = formatDateTime(device.createdAtMs, s)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                EText(title, style = TextStyles.Body, color = t.colors.ink, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                if (device.current) {
                    StatusBadge(text = s["profile.security.devices.current"], tone = BadgeTone.Brand)
                }
            }
            val metaParts = buildList {
                device.ipAddress?.takeIf { it.isNotBlank() }?.let { add(it) }
                add(s.format("profile.security.devices.meta", timeText))
            }
            EText(metaParts.joinToString(" · "), style = TextStyles.Micro, color = t.colors.muted, maxLines = 2)
        }
        if (!device.current) {
            SmallButton(
                text = if (revoking) s["profile.security.devices.revoking"] else s["profile.security.devices.revoke"],
                onClick = { if (!anyRevoking) onRevoke() },
            )
        }
    }
}

@Composable
internal fun LoginHistoryCard(
    state: AccountSecurityUiState,
    onRetry: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            EText(s["profile.security.history.title"], style = TextStyles.Title, color = t.colors.ink)
            when {
                state.historyLoading -> {
                    EText(s["profile.security.loading"], style = TextStyles.Small, color = t.colors.muted)
                }

                state.historyErrorKey != null -> {
                    ErrorBlock(state.historyErrorKey, onRetry)
                }

                state.history.isEmpty() -> {
                    EText(s["profile.security.empty"], style = TextStyles.Small, color = t.colors.muted)
                }

                else -> {
                    state.history.forEachIndexed { index, event ->
                        if (index > 0) HairlineDivider()
                        LoginEventRow(event)
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginEventRow(event: LoginEvent) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        EText(
            text = s[if (event.signedIn) "profile.security.history.signed_in" else "profile.security.history.signed_out"],
            style = TextStyles.Body,
            color = t.colors.ink,
        )
        EText(
            text = formatDateTime(event.occurredAtMs, s),
            style = TextStyles.Micro,
            color = t.colors.muted,
        )
    }
}

@Composable
internal fun ConsentsCard(
    state: AccountSecurityUiState,
    onAccept: () -> Unit,
    onRetry: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                EText(s["profile.security.consents.title"], style = TextStyles.Title, color = t.colors.ink)
                state.consents?.let { status ->
                    StatusBadge(
                        text = s[if (status.upToDate) "profile.security.consents.up_to_date" else "profile.security.consents.needs_update"],
                        tone = if (status.upToDate) BadgeTone.Ok else BadgeTone.Gold,
                    )
                }
            }
            when {
                state.consentsLoading -> {
                    EText(s["profile.security.loading"], style = TextStyles.Small, color = t.colors.muted)
                }

                state.consentsErrorKey != null -> {
                    ErrorBlock(state.consentsErrorKey, onRetry)
                }

                state.consents == null || state.consents.current.isEmpty() -> {
                    EText(s["profile.security.empty"], style = TextStyles.Small, color = t.colors.muted)
                }

                else -> {
                    ConsentDocumentList(state.consents)
                    if (!state.consents.upToDate) {
                        PrimaryButton(
                            text = if (state.acceptingConsents) {
                                s["profile.security.consents.agreeing"]
                            } else {
                                s["profile.security.consents.agree"]
                            },
                            onClick = onAccept,
                            enabled = !state.acceptingConsents,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsentDocumentList(status: ConsentStatus) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val acceptedMap: Map<String, ConsentRecord> = status.accepted.associateBy { it.type }
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        status.current.forEachIndexed { index, doc ->
            if (index > 0) HairlineDivider()
            ConsentDocRow(doc, acceptedMap[doc.type], s)
        }
    }
}

@Composable
private fun ConsentDocRow(doc: LegalDocument, accepted: ConsentRecord?, s: Strings) {
    val t = LocalTokens.current
    val matched = accepted != null && accepted.version == doc.version
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        EText(legalDocumentLabel(doc.type, s), style = TextStyles.Body, color = t.colors.ink)
        EText(
            text = s.format("profile.security.consents.version", doc.version, doc.effectiveAt.ifBlank { s["profile.security.dash"] }),
            style = TextStyles.Micro,
            color = t.colors.muted,
        )
        EText(
            text = if (matched) {
                s.format("profile.security.consents.accepted_at", formatDateTime(accepted.acceptedAtMs, s))
            } else {
                s["profile.security.consents.pending"]
            },
            style = TextStyles.Micro,
            color = if (matched) t.colors.okDark else t.colors.goldDark,
        )
    }
}

@Composable
private fun ErrorBlock(errorKey: String, onRetry: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        EText(s[errorKey], style = TextStyles.Small, color = t.colors.bad)
        SmallButton(text = s["profile.security.retry"], onClick = onRetry, primary = true)
    }
}

@Composable
private fun HairlineDivider() {
    val t = LocalTokens.current
    Box(Modifier.fillMaxWidth().padding(vertical = t.spacing.xs).height(1.dp).background(t.colors.line))
}

internal fun legalDocumentLabel(type: String, strings: Strings): String = when (type.trim().lowercase()) {
    "terms" -> strings["profile.security.consents.doc.terms"]
    "privacy" -> strings["profile.security.consents.doc.privacy"]
    "minor_consent", "pdp_minor" -> strings["profile.security.consents.doc.minor_consent"]
    else -> type
}

internal fun formatDateTime(epochMs: Long?, strings: Strings): String =
    if (epochMs == null) strings["profile.security.dash"]
    else "${strings.formatDate(epochMs)} ${formatClock(epochMs)}"
