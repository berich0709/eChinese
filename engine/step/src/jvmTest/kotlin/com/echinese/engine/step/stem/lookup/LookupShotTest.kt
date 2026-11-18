package com.echinese.engine.step.stem.lookup

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test

/** T-02 截图：点「茶」打开底部查词面板。 */
@OptIn(ExperimentalTestApi::class)
class LookupShotTest {
    @Test
    fun lookup_open() {
        // 把 Skiko 的缓存放到模块 build/ 下，避免依赖用户目录（CI 沙箱可能不可写）。
        System.setProperty("skiko.data.path", "build/skiko")
        runDesktopComposeUiTest(width = PHONE_WIDTH_PX, height = PHONE_HEIGHT_PX) {
            val host = LookupTestHost()
            val controller = LookupController(CoroutineScope(Dispatchers.Unconfined))
            setContent {
                PhoneFrame {
                    ETheme(strings = Strings(Langs.ID, listOf(LookupStrings))) {
                        LookupTestPage(host = host, controller = controller)
                    }
                }
            }
            onNodeWithTag(LookupTags.char(10)).performClick()
            waitForIdle()
            onRoot().captureRoboImage("build/outputs/roborazzi/lookup_open.png")
        }
    }
}
