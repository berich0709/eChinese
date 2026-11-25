package com.echinese.feature.learn.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.api.ConfigRepository
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.model.Langs
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.SupportContact
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.Links
import com.echinese.core.platform.api.NoopLinks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals

/** Y-05 渲染与反馈：support 为空整卡不出现；打开失败时把缺 App 的文案交给首页宿主。 */
@OptIn(ExperimentalTestApi::class)
class AskTeacherModuleUiTest {
    private object SilentNavigator : Navigator {
        override fun go(route: Route) = Unit
        override fun back() = Unit
        override fun switchTab(tab: String) = Unit
    }

    @Test
    fun support为空时整卡不出现() {
        val config = TestConfig(AppConfig(support = SupportContact()))
        val strings = strings()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize()) {
                            val module = remember { AskTeacherModule(config, NoopLinks) }
                            module.Content(JsonObject(emptyMap()), SilentNavigator)
                        }
                    }
                }
            }
            waitForIdle()
            assertEquals(0, onAllNodesWithText(strings["learn.ask.title"]).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun 配置两个渠道时显示两个按钮() {
        val config = TestConfig(
            AppConfig(support = SupportContact(whatsapp = "+62812", line = "@echinese")),
        )
        val strings = strings()
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        Box(Modifier.fillMaxSize()) {
                            val module = remember { AskTeacherModule(config, NoopLinks) }
                            module.Content(JsonObject(emptyMap()), SilentNavigator)
                        }
                    }
                }
            }
            waitForIdle()
            assertEquals(1, onAllNodesWithText(strings["learn.ask.title"]).fetchSemanticsNodes().size)
            assertEquals(1, onAllNodesWithText(strings["learn.ask.whatsapp"]).fetchSemanticsNodes().size)
            assertEquals(1, onAllNodesWithText(strings["learn.ask.line"]).fetchSemanticsNodes().size)
        }
    }

    @Test
    fun 打开失败时提示缺少WhatsApp() {
        val config = TestConfig(AppConfig(support = SupportContact(whatsapp = "+62812")))
        val strings = strings()
        var message: String? = null
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(strings = strings) {
                        CompositionLocalProvider(LocalHomeModuleFeedback provides { message = it }) {
                            Box(Modifier.fillMaxSize()) {
                                val module = remember { AskTeacherModule(config, FailingLinks) }
                                module.Content(JsonObject(emptyMap()), SilentNavigator)
                            }
                        }
                    }
                }
            }
            onNodeWithText(strings["learn.ask.whatsapp"]).performClick()
            waitForIdle()
            assertEquals(strings["learn.ask.missing.whatsapp"], message)
        }
    }

    private fun strings(): Strings = Strings(Langs.ID, listOf(AskTeacherStrings, DesignStrings))

    private class TestConfig(config: AppConfig) : ConfigRepository {
        override val config = MutableStateFlow(config)
    }
}


private object FailingLinks : Links {
    override fun open(url: String): Boolean = false
}
