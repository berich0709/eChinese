package com.echinese.feature.learn.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.Langs
import com.echinese.core.model.learning.ProgressSnapshot
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * L-04 截图：learn_cards。
 * 按 LearnScreen 的底部摆放方式（页面左右留白、双卡等宽并排）渲染真实卡片组件。
 */
@OptIn(ExperimentalTestApi::class)
class HomeCardsShotTest {
    private val progress = ProgressSnapshot(
        courseId = "hsk2",
        xpTotal = 1280,
        xpToday = 340,
        streakDays = 12,
        dailyGoalMinutes = 10,
        minutesToday = 6,
        reviewDue = 14,
    )

    @Test
    fun learnCards() = runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
        setContent {
            PhoneFrame {
                ETheme(tokens = Skins.byId("jade"), strings = Strings(Langs.ID, listOf(HomeStrings))) {
                    val t = LocalTokens.current
                    Column(Modifier.fillMaxSize().background(t.colors.bg)) {
                        Spacer(Modifier.weight(1f))
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
                        ) {
                            Box(Modifier.weight(1f)) { DailyQuestCard(progress, Modifier.fillMaxWidth()) }
                            Box(Modifier.weight(1f)) { ReviewDueCard(dueCount = 14, onClick = {}, Modifier.fillMaxWidth()) }
                        }
                    }
                }
            }
        }
        onRoot().captureRoboImage("build/outputs/roborazzi/learn_cards.png")
    }
}
