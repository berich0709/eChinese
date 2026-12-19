package com.echinese.shell

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import com.echinese.core.designsystem.i18n.Strings

/**
 * XLG-CS-6 学习页改版后的等待锚点：顶部学习目的标签（「Tujuan belajar: …」/「学习目的：…」）。
 *
 * 改版前的「今天这一课」卡（learn.study.today.continue / learn.study.today.kicker）已不在学习页显示；
 * 整机流程测试改用这句一定会出现在新学习页顶部的文案，判断首页内容已经渲染。
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.waitForStudyHome(strings: Strings) {
    val purposeTitle = strings["learn.study.purpose.title"]
    waitUntil(timeoutMillis = SHOT_WAIT_TIMEOUT_MILLIS) {
        onAllNodesWithText(purposeTitle, substring = true).fetchSemanticsNodes().isNotEmpty()
    }
}
