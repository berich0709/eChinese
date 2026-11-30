package com.echinese.core.designsystem.components.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.ai.AiCard
import com.echinese.core.designsystem.components.ai.AiCardState
import com.echinese.core.designsystem.components.basic.NextCard
import com.echinese.core.designsystem.components.basic.OfflineBanner
import com.echinese.core.designsystem.components.seal.Seal
import com.echinese.core.designsystem.components.settings.SettingsGroup
import com.echinese.core.designsystem.components.settings.SettingsRow
import com.echinese.core.designsystem.components.settings.SettingsToggle
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.DesignStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.preview.PHONE_HEIGHT_PX
import com.echinese.core.designsystem.preview.PHONE_WIDTH_PX
import com.echinese.core.designsystem.preview.PhoneFrame
import com.echinese.core.designsystem.theme.ETheme
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.test.Test

/**
 * A-1 组件画廊截图（纸墨皮肤）：
 * - paper_kit_shelf：书桌 + 三层书架，内容照 sop/19 第 05 节书房首页；
 * - paper_kit_misc：AI 卡片四种状态、印章、下一步卡、设置组（含开关）、离线横幅。
 *
 * 这里的书名、课名、AI 文案都是截图用的内容数据，不是界面文案；界面文案走 DesignStrings。
 */
@OptIn(ExperimentalTestApi::class)
class ShelfKitShotTest {
    private fun shot(name: String, content: @Composable () -> Unit) =
        runDesktopComposeUiTest(PHONE_WIDTH_PX, PHONE_HEIGHT_PX) {
            setContent {
                PhoneFrame {
                    ETheme(
                        tokens = Skins.byId("paper"),
                        strings = Strings("zh", listOf(DesignStrings)),
                        motion = MotionLevel.Off,
                    ) {
                        content()
                    }
                }
            }
            onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        }

    @Test
    fun paperKitShelf() = shot("paper_kit_shelf") { ShelfKitPreview() }

    @Test
    fun paperKitMisc() = shot("paper_kit_misc") { MiscKitPreview() }
}

/** 书房首页的结构（sop/19 第 05 节）：书桌 → 积累 → 资料 → 训练。 */
@Composable
private fun ShelfKitPreview() {
    val t = LocalTokens.current
    val c = t.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        EText("书房", style = TextStyles.SerifDisplay, color = c.ink)
        DeskCard(
            kicker = "书桌 · 为你推荐",
            title = "听力 · 听对话选答案",
            reason = "这类题你最近错得最多 · 12 题 · 约 6 分钟",
            aiHint = "为什么推荐这个",
            actionLabel = "开始",
            onAction = {},
            onAiHint = {},
        )
        ShelfRow(
            title = "积累",
            moreLabel = "全部",
            onMore = {},
            books = listOf(
                { BookCover("错题本", "18 道待重做", CoverTone.Red, bookmark = true, onClick = {}) },
                { BookCover("生词本", "214 词\n12 个到期", CoverTone.Green, bookmark = true, onClick = {}) },
                { BookCover("收藏", "6 条", CoverTone.Ink, onClick = {}) },
            ),
        )
        ShelfRow(
            title = "资料",
            moreLabel = "全部",
            onMore = {},
            books = listOf(
                {
                    BookCover(
                        "HSK 3\n考纲",
                        "已掌握 36%",
                        CoverTone.Green,
                        progress = 0.36f,
                        onClick = {},
                    )
                },
                { BookCover("词典", "考纲 11000 词", CoverTone.Ochre, onClick = {}) },
                { BookCover("拼音表", "声母 · 韵母 · 声调", CoverTone.Ink, onClick = {}) },
            ),
        )
        ShelfRow(
            title = "训练",
            moreLabel = "全部 4",
            onMore = {},
            books = listOf(
                { BookCover("题型专项", "听 · 读 · 写", CoverTone.Ink, onClick = {}) },
                { BookCover("HSK 3\n模考", "3 套 · 最高 186", CoverTone.Red, onClick = {}) },
                { BookCover("定级测试", "8 分钟", CoverTone.Ochre, onClick = {}) },
            ),
        )
    }
}

/** A-1 其它组件：离线横幅、AI 卡片四态、印章、下一步卡、设置组。 */
@Composable
private fun MiscKitPreview() {
    val t = LocalTokens.current
    val c = t.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.lg, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OfflineBanner("离线中 · 已下载的内容可以照常学，联网后自动同步")
        GalleryLabel("AI 卡片 · 四种状态")
        AiCard(
            title = "AI 小结",
            state = AiCardState.Entry("生成本课小结"),
            onEntry = {},
            onAction = {},
            onFeedback = {},
        )
        AiCard(
            title = "AI 小结",
            state = AiCardState.Loading,
            onEntry = {},
            onAction = {},
            onFeedback = {},
        )
        AiCard(
            title = "AI 小结",
            state = AiCardState.Result(
                text = "你已经能独立点菜了。「辣」的声调错了 2 次，已经放进生词本。",
                actions = listOf("notebook" to "查看生词本", "example" to "再来一句"),
            ),
            onEntry = {},
            onAction = {},
            onFeedback = {},
            onClose = {},
        )
        AiCard(
            title = "AI 小结",
            state = AiCardState.Failed("AI 暂时不可用，联网后会自动重试。"),
            onEntry = {},
            onAction = {},
            onFeedback = {},
        )
        GalleryLabel("印章 · 下一步卡")
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Seal("完")
            Seal("优", size = 44.dp)
        }
        NextCard(
            kicker = "下一课 · 12 分钟",
            title = "第 6 课　付钱",
            subtitle = "学会问「多少钱」、结账，听懂找零",
        )
        GalleryLabel("设置分组")
        SettingsGroup(title = "学习") {
            SettingsRow("讲解语言", "印尼语", onClick = {})
            SettingsRow("拼音显示", "只在生词上", onClick = {})
            SettingsToggle("自动播放发音", checked = true, onChange = {})
            SettingsToggle("AI 卡片默认展开", checked = false, onChange = {})
        }
    }
}

/** 画廊里的小标题：只用于截图，说明下面这一组是什么组件。 */
@Composable
private fun GalleryLabel(text: String) {
    EText(text, style = TextStyles.Micro, color = LocalTokens.current.colors.muted)
}
