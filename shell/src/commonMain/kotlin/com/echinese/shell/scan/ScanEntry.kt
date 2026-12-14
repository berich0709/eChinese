package com.echinese.shell.scan

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.echinese.core.data.api.EntitlementRepository
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Scanner
import com.echinese.shell.links.LinkRouter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 扫码页（[Route.ScanRoute]）：进入时调用系统扫码，也允许手动输入。
 *
 * 页面只负责界面状态和导航；字符串 → 动作的业务判断都在 [ScanFlow]。
 * 系统扫码由 [scanner] 提供，页面不自己开相机。
 */
class ScanEntry(
    private val entitlements: EntitlementRepository,
    private val scanner: Scanner,
    private val links: LinkRouter,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.ScanRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        if (route !is Route.ScanRoute) return
        val flow = remember(entitlements, links) { ScanFlow(entitlements, links) }
        var state by remember { mutableStateOf(ScanUiState()) }
        val scope = rememberCoroutineScope()

        suspend fun handle(raw: String) {
            state = state.copy(busy = true, error = false, messageKey = null)
            when (val action = flow.handle(raw)) {
                is ScanAction.Go -> {
                    state = state.copy(busy = false)
                    nav.back()
                    nav.go(action.route)
                }


                ScanAction.Redeemed -> {
                    state = state.copy(busy = false, messageKey = "scan.toast.redeemed")
                    delay(SUCCESS_TOAST_MILLIS)
                    nav.back()
                }

                ScanAction.Invalid -> state = state.copy(busy = false, error = true)
            }
        }

        suspend fun scanByCamera() {
            if (state.busy) return
            state = state.copy(busy = true, error = false, messageKey = null)
            when (val result = scanResultOf(scanner.scan())) {
                // 用户取消：留在本页等手动输入。
                ScanResult.Cancelled -> state = state.copy(busy = false)
                // 平台壳没有扫码能力：显示「暂不支持扫码」，不解析任何内容。
                ScanResult.Unsupported -> state = state.copy(busy = false, unsupported = true)
                is ScanResult.Code -> {
                    state = state.copy(unsupported = false)
                    handle(result.raw)
                }
            }
        }

        // 进入页面自动调一次系统扫码；取消（null）时留在本页等手动输入。
        LaunchedEffect(flow) { scanByCamera() }

        ScanScreen(
            state = state,
            onInput = { state = state.copy(input = it, error = false) },
            onSubmit = {
                val text = state.input.trim()
                if (text.isNotEmpty() && !state.busy) {
                    scope.launch { handle(text) }
                }
            },
            onScanFrame = {
                if (!state.busy) {
                    scope.launch { scanByCamera() }
                }
            },
            onBack = { nav.back() },
            onDismissToast = { state = state.copy(messageKey = null) },
        )
    }
}

/** 加入 / 兑换成功的 Toast 停留时间，随后自动返回。 */
internal const val SUCCESS_TOAST_MILLIS: Long = 700L
