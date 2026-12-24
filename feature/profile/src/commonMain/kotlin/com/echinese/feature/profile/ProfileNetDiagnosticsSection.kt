package com.echinese.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.RealtimeConnectionState
import com.echinese.core.data.net.NetDiagnostics
import com.echinese.core.data.net.NetLogEntry
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.platform.api.ShareService
import kotlinx.coroutines.flow.StateFlow

/*
 * 调试面板的网络诊断环形日志与 SSE 连接状态分区（REQ-026）：
 * 订阅 [NetDiagnostics.entries]（最近 50 条脱敏记录），展示方法 + 路径 + 状态码 + 耗时 + reqId，
 * 提供「清空」与「复制/分享诊断摘要」按钮（走平台 ShareService），无电脑连线也能快速定位后端日志。
 */

@Composable
internal fun ProfileNetDiagnosticsSection(
    realtimeState: StateFlow<RealtimeConnectionState>?,
    share: ShareService?,
    appVersionCode: Int,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val entries by NetDiagnostics.entries.collectAsState()
    val sse = realtimeState?.collectAsState()?.value
    var shareFeedbackKey by remember { mutableStateOf<String?>(null) }

    Spacer(Modifier.height(t.spacing.xl))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(
            text = strings.format("profile.debug.net.title", entries.size, NetDiagnostics.MAX_ENTRIES),
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (sse != null) {
            EText(
                text = strings.format("profile.debug.sse.badge", sseStateName(sse, strings)),
                style = TextStyles.Micro,
                color = when (sse) {
                    RealtimeConnectionState.Connected -> t.colors.okDark
                    RealtimeConnectionState.Connecting -> t.colors.goldDark
                    RealtimeConnectionState.Disconnected -> t.colors.muted
                },
                maxLines = 1,
            )
        }
    }
    Spacer(Modifier.height(t.spacing.sm))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        GhostButton(
            text = strings["profile.debug.net.clear"],
            onClick = {
                NetDiagnostics.clear()
                shareFeedbackKey = null
            },
            color = t.colors.muted,
            modifier = Modifier.weight(1f),
        )
        GhostButton(
            text = strings["profile.debug.net.share"],
            onClick = {
                val header = buildDiagnosticsSummaryHeader(appVersionCode, sse)
                val summary = NetDiagnostics.formatSummary(entries, header = header)
                val ok = share?.shareText(summary) == true
                shareFeedbackKey = if (ok) {
                    "profile.debug.net.shared"
                } else {
                    "profile.debug.net.share_unavailable"
                }
            },
            modifier = Modifier.weight(1f),
        )
    }
    shareFeedbackKey?.let { key ->
        EText(
            text = strings[key],
            style = TextStyles.Micro,
            color = t.colors.muted,
            modifier = Modifier.padding(top = t.spacing.xs),
        )
    }
    Spacer(Modifier.height(t.spacing.sm))
    if (entries.isEmpty()) {
        EText(
            text = strings["profile.debug.net.empty"],
            style = TextStyles.Small,
            color = t.colors.muted,
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            entries.asReversed().forEach { entry ->
                NetLogRow(entry)
            }
        }
    }
}

@Composable
private fun NetLogRow(entry: NetLogEntry) {
    val t = LocalTokens.current
    val statusColor = when {
        entry.status in 200..299 -> t.colors.okDark
        entry.status in 300..399 -> t.colors.goldDark
        else -> t.colors.badDark
    }
    val statusLabel = if (entry.status > 0) entry.status.toString() else "ERR"
    val metaLine = buildString {
        append("${entry.durationMs}ms")
        entry.errorCode?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
        entry.requestId?.takeIf { it.isNotBlank() }?.let { append(" · req=$it") }
    }
    val shape = RoundedCornerShape(t.radii.sm)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.colors.bg, shape)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(
                text = "${entry.method} ${entry.path}",
                modifier = Modifier.weight(1f),
                style = TextStyles.Micro,
                color = t.colors.ink,
                maxLines = 1,
            )
            EText(
                text = statusLabel,
                style = TextStyles.Micro.copy(fontWeight = FontWeight.ExtraBold),
                color = statusColor,
                maxLines = 1,
            )
        }
        EText(
            text = metaLine,
            style = TextStyles.Micro,
            color = t.colors.muted,
            maxLines = 1,
        )
    }
}

internal fun sseStateName(state: RealtimeConnectionState, strings: Strings): String = when (state) {
    RealtimeConnectionState.Connected -> strings["profile.debug.sse.connected"]
    RealtimeConnectionState.Connecting -> strings["profile.debug.sse.connecting"]
    RealtimeConnectionState.Disconnected -> strings["profile.debug.sse.disconnected"]
}

internal fun buildDiagnosticsSummaryHeader(
    appVersionCode: Int,
    sse: RealtimeConnectionState?,
): String = buildString {
    append("eChinese NetDiagnostics v$appVersionCode")
    if (sse != null) {
        append(" | SSE=${sse.name}")
    }
}
