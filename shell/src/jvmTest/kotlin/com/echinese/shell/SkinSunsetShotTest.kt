package com.echinese.shell

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.MockConfigApi
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.platform.fake.fakePlatform
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Y-02 截图：MockConfigApi 下发了内置没有的「Sunset」皮肤，设置页的主题面板出现这一项；
 * 选中后整个 App（这里截「我的」设置页）立刻换成服务端皮肤的颜色，不需要发版。
 */
@OptIn(ExperimentalTestApi::class)
class SkinSunsetShotTest {

    @Test
    fun skinSunset() = withGraph(AppGraph(fakePlatform())) { graph ->
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            graph.nav.switchTab(TAB_ME)
            setContent { PhoneFrame { App(graph, motionOverride = MotionLevel.Off) } }
            waitForIdle()

            // 配置先缓存后远端：等 MockConfigApi 的 sunset 定义到达再用「我的」页外观主题卡。
            waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) {
                graph.repos.config.config.value.skins.contains(MockConfigApi.MOCK_SUNSET_SKIN_ID)
            }
            waitForText(APPEARANCE_TITLE)
            onNode(hasScrollAction()).performScrollToNode(hasText(MockConfigApi.MOCK_SUNSET_SKIN.name))

            // 服务端皮肤用 SkinSpec.name 显示，而不是内置的 learner.me.skin_<id> 文案键。
            waitForText(MockConfigApi.MOCK_SUNSET_SKIN.name)
            onAllNodesWithText(MockConfigApi.MOCK_SUNSET_SKIN.name)[0].performClick()
            waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) { graph.repos.settings.settings.value.skinId == MockConfigApi.MOCK_SUNSET_SKIN_ID }
            waitForIdle()

            // 桌面测试里指针停在选项上会留下 hover 底色，截图前先移开。
            onRoot().performMouseInput { moveTo(Offset(4f, 4f)) }
            waitForIdle()
            assertEquals(MockConfigApi.MOCK_SUNSET_SKIN_ID, graph.repos.settings.settings.value.skinId)
            onRoot().captureRoboImage("build/outputs/roborazzi/skin_sunset.png")
        }
    }

    private fun ComposeUiTest.waitForText(text: String) {
        waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private companion object {
        const val TAB_ME = "me"

        /** LearnerMeStrings（印尼语）里的偏好标题。 */
        const val APPEARANCE_TITLE = "Preferensi & bahasa"
    }
}
