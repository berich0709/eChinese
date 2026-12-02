package com.echinese.feature.learn.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeAudioPlayer
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * V-11 截图：课程目录与单元指南。
 * - catalog：HSK 3 课程，2 个单元 / 6 课；前 3 课完成，第 4 课学到「生词」，总进度 3 / 6。
 * - unit_guide：第 2 单元「能在饭馆点菜」，3 个关键句（拼音 / 印尼语 / 发音）、9 个词 + 2 个语法点、
 *   两个考点已收藏（金星）、底部跳过测试入口。
 * 两页都直接渲染真实 ScreenEntry（含仓库订阅），再加一句等待文本确认数据已加载。
 */
@OptIn(ExperimentalTestApi::class)
class CatalogShotTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun catalog() {
        val repos = catalogRepositories()
        shot(name = "catalog", expected = "Selesai 3 / 6 pelajaran") {
            val entry = remember(repos) { CatalogEntry(repos) }
            entry.Content(Route.CourseRoute("hsk3"), SilentNavigator)
        }
    }

    @Test
    fun unitGuide() {
        // 两个考点已收藏：要点页的星标要点亮（收藏与书房「收藏」同一份数据）。
        val repos = catalogRepositories(favorites = setOf("W-菜单", "G-3-量词-01"))
        shot(name = "unit_guide", expected = "Kalimat kunci") {
            val entry = remember(repos) { UnitGuideEntry(repos, FakeAudioPlayer()) }
            entry.Content(Route.UnitRoute("hsk3", "U-3-2"), SilentNavigator)
        }
    }

    private fun shot(name: String, expected: String, content: @Composable () -> Unit) {
        System.setProperty("skiko.data.path", "build/skiko")
        val strings = Strings(Langs.ID, listOf(CatalogStrings, DesignStrings))
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg)) {
                            content()
                        }
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty()
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }
    }
}
