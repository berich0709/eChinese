package com.echinese.shell

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import com.echinese.core.designsystem.i18n.Strings

/**
 * Web Learner 首页改版后的等待锚点：顶部首屏 Hero 主舞台加载完成后一定会出现「换课 →」（有课程）或「免登录体验」（空课程兜底）。
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.waitForStudyHome(strings: Strings) {
    val switchCourse = strings["learner.home.switch_course"]
    val guestDemo = strings["learner.home.guest_demo_badge"]
    waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) {
        onAllNodesWithText(switchCourse, substring = true).fetchSemanticsNodes().isNotEmpty() ||
            onAllNodesWithText(guestDemo, substring = true).fetchSemanticsNodes().isNotEmpty()
    }
}
