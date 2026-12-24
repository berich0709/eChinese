package com.echinese.feature.profile

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import com.echinese.core.data.api.BackendHealthStatus
import com.echinese.core.data.api.RealtimeConnectionState
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.platform.api.DeviceTier
import com.echinese.core.platform.api.ShareService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「我的」页调试面板的数据（P-12）。壳（androidApp）通过 [LocalProfileDebugInfo] 注入；
 * 桌面预览、截图测试没有平台实现时为 null，页面不显示调试入口。
 *
 * [recentCrashes] 在面板打开时调用（不在组合函数里读文件），返回最近崩溃文件名列表。
 */
class ProfileDebugInfo(
    val ramMb: Int,
    val tier: DeviceTier,
    val online: Boolean,
    val metered: Boolean,
    val appVersionCode: Int,
    val recentCrashes: () -> List<String>,
    /** 每日提醒的调试入口（P-11）：2 分钟后发一条测试通知；桌面 / 截图测试为 null。 */
    val testReminder: (() -> Unit)? = null,
    /** 后端健康探针（REQ-020：GET /health + GET /v1/delivery/ping）；离线 / 未配后端时为 null。 */
    val checkBackendHealth: (suspend () -> BackendHealthStatus)? = null,
    /** 实时 SSE 连接状态（REQ-026）；未接入时为 null。 */
    val realtimeState: StateFlow<RealtimeConnectionState>? = null,
    /** 系统分享服务（REQ-026：复制/分享最近 50 条网络诊断摘要）。 */
    val share: ShareService? = null,
)

val LocalProfileDebugInfo = staticCompositionLocalOf<ProfileDebugInfo?> { null }

/** 连续长按版本号 5 次打开调试面板。 */
internal const val DEBUG_LONG_PRESS_COUNT = 5

/** 「我的」页底部的版本号；长按由页面计数，满 5 次打开 [ProfileDebugSheet]。 */
@Composable
internal fun ProfileVersionFooter(versionCode: Int, onLongPress: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    Box(
        Modifier
            .fillMaxWidth()
            .padding(top = t.spacing.lg, bottom = t.spacing.xs)
            .pointerInput(Unit) {
                detectTapGestures(onLongPress = { currentOnLongPress() })
            },
        contentAlignment = Alignment.Center,
    ) {
        EText(
            text = strings.format("profile.version", versionCode),
            style = TextStyles.Micro,
            color = t.colors.muted,
            maxLines = 1,
        )
    }
}

/**
 * 调试面板（只读）：设备档位、内存、网络（在线 / 计费）、当前动效档位、最近崩溃文件。
 * 全部数值来自平台注入的 [ProfileDebugInfo] 和 [LocalMotion]，不在这里读 Android API。
 */
@Composable
internal fun ProfileDebugSheet(info: ProfileDebugInfo, onDismiss: () -> Unit) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val motion = LocalMotion.current
    var crashes by remember(info) { mutableStateOf<List<String>>(emptyList()) }
    var healthStatus by remember(info) { mutableStateOf<BackendHealthStatus?>(null) }
    var checkingHealth by remember(info) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(info) {
        crashes = withContext(Dispatchers.Default) { info.recentCrashes() }
    }

    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = strings["profile.debug.title"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.lg))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            DebugRow(strings["profile.debug.tier"], tierName(info.tier, strings))
            DebugRow(strings["profile.debug.memory"], strings.format("profile.debug.memory_mb", info.ramMb))
            DebugRow(
                label = strings["profile.debug.network"],
                value = if (info.online) strings["profile.debug.online"] else strings["profile.debug.offline"],
            )
            DebugRow(
                label = strings["profile.debug.billing"],
                value = if (info.metered) strings["profile.debug.metered"] else strings["profile.debug.unmetered"],
            )
            DebugRow(strings["profile.debug.motion"], motionName(motion, strings))
        }
        Spacer(Modifier.height(t.spacing.xl))
        EText(
            text = strings["profile.debug.crashes"],
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.sm))
        if (crashes.isEmpty()) {
            EText(
                text = strings["profile.debug.no_crashes"],
                style = TextStyles.Small,
                color = t.colors.muted,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                crashes.forEach { name ->
                    EText(
                        text = name,
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
        info.checkBackendHealth?.let { probe ->
            Spacer(Modifier.height(t.spacing.xl))
            EText(
                text = strings["profile.debug.backend"],
                style = TextStyles.Title,
                color = t.colors.ink,
                maxLines = 1,
            )
            Spacer(Modifier.height(t.spacing.sm))
            healthStatus?.let { status ->
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    DebugRow(
                        label = strings["profile.debug.backend_api"],
                        value = if (status.apiOk) strings["profile.debug.backend_ok"] else strings["profile.debug.backend_fail"],
                    )
                    DebugRow(
                        label = strings["profile.debug.backend_delivery"],
                        value = if (status.deliveryOk) strings["profile.debug.backend_ok"] else strings["profile.debug.backend_fail"],
                    )
                    DebugRow(
                        label = strings["profile.debug.backend_latency"],
                        value = strings.format("profile.debug.backend_latency_ms", status.latencyMs),
                    )
                }
                Spacer(Modifier.height(t.spacing.sm))
            }
            GhostButton(
                text = if (checkingHealth) strings["profile.debug.backend_checking"] else strings["profile.debug.backend_check"],
                onClick = {
                    if (checkingHealth) return@GhostButton
                    scope.launch {
                        checkingHealth = true
                        try {
                            healthStatus = probe()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            healthStatus = BackendHealthStatus(apiOk = false, deliveryOk = false, latencyMs = 0L, checkedAtMs = 0L)
                        } finally {
                            checkingHealth = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        ProfileNetDiagnosticsSection(
            realtimeState = info.realtimeState,
            share = info.share,
            appVersionCode = info.appVersionCode,
        )
        info.testReminder?.let { test ->
            Spacer(Modifier.height(t.spacing.xl))
            GhostButton(
                text = strings["profile.debug.reminder_test"],
                onClick = test,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DebugRow(label: String, value: String) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        EText(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyles.Body,
            color = t.colors.muted,
            maxLines = 1,
        )
        EText(
            text = value,
            style = TextStyles.Body.copy(fontWeight = FontWeight.ExtraBold),
            color = t.colors.ink,
            maxLines = 1,
        )
    }
}

private fun tierName(tier: DeviceTier, strings: Strings): String = when (tier) {
    DeviceTier.Low -> strings["profile.debug.tier.low"]
    DeviceTier.Mid -> strings["profile.debug.tier.mid"]
    DeviceTier.High -> strings["profile.debug.tier.high"]
}

private fun motionName(level: MotionLevel, strings: Strings): String = when (level) {
    MotionLevel.Full -> strings["profile.debug.motion.full"]
    MotionLevel.Reduced -> strings["profile.debug.motion.reduced"]
    MotionLevel.Off -> strings["profile.debug.motion.off"]
}
