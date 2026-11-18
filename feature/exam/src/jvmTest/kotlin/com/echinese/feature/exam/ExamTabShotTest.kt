package com.echinese.feature.exam

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.data.mock.MockAccountRepository
import com.echinese.core.data.mock.mockRepositories
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.account.LearningGoal
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.fake.FakeClock
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test

/**
 * K-03 截图：
 * - exam_tab：有备考目标（Mock 的 HSK 4 / 2027-03-12），预估分 214 / 300；
 * - exam_tab_no_goal：没有目标时头部显示设定目标入口。
 */
@OptIn(ExperimentalTestApi::class)
class ExamTabShotTest {
    private val clock = FakeClock(NOW_MS)

    private fun state(goal: LearningGoal?): ExamUiState = runBlocking {
        val repos = mockRepositories(clock)
        (repos.account as MockAccountRepository).goal.value = goal
        ExamModel(repos, clock).state.first()
    }

    private fun shot(name: String, state: ExamUiState) = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(
                    tokens = Skins.byId("jade"),
                    strings = Strings(Langs.ID, listOf(ExamStrings, DesignStrings)),
                ) {
                    ExamScreen(state, NoopNavigator)
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
    }

    @Test
    fun examTab() = shot("exam_tab", state(GOAL))

    @Test
    fun examTabNoGoal() = shot("exam_tab_no_goal", state(null))

    private companion object {
        const val NOW_MS = 1_795_600_000_000L
        const val EXAM_AT_MS = 1_804_809_600_000L
        val GOAL = LearningGoal(purpose = "exam", targetLevel = "HSK 4", examDateMs = EXAM_AT_MS)
    }
}

private object NoopNavigator : Navigator {
    override fun go(route: Route) = Unit
    override fun back() = Unit
    override fun switchTab(tab: String) = Unit
}
