package com.echinese.shell.scan

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.MockEntitlementRepository
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeScanner
import com.echinese.shell.SHOT_WAIT_TIMEOUT_MILLIS
import com.echinese.shell.links.LinkRouter
import com.echinese.shell.links.builtInLinkHandlers
import com.echinese.shell.nav.NavState
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/** 扫码页截图：正常取景框状态与无效码状态。 */
@OptIn(ExperimentalTestApi::class)
class ScanShotTest {
    @Test
    fun scan() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val entry = scanEntry()
        val nav = NavState()
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(ScanStrings)), motion = MotionLevel.Off) {
                    entry.Content(Route.ScanRoute, nav)
                }
            }
        }
        waitForIdle()
        onRoot().captureRoboImage("build/outputs/roborazzi/scan.png")
    }

    @Test
    fun scanInvalid() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        val entry = scanEntry()
        val nav = NavState()
        setContent {
            PhoneFrame {
                ETheme(strings = Strings("id", listOf(ScanStrings)), motion = MotionLevel.Off) {
                    entry.Content(Route.ScanRoute, nav)
                }
            }
        }
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput("TIDAK-ADA")
        onAllNodesWithText("GABUNG")[0].performClick()
        waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) {
            onAllNodesWithText("Kode tidak valid.").fetchSemanticsNodes().isNotEmpty()
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/scan_invalid.png")
    }

    /** 测试专用：不返回扫码结果（模拟用户取消），进入页面后停在手动输入状态。 */
    private fun scanEntry(): ScanEntry = ScanEntry(
        entitlements = MockEntitlementRepository(),
        scanner = FakeScanner(result = null),
        links = LinkRouter(builtInLinkHandlers()),
    )
}
