package com.echinese.feature.profile.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.DemoDataTools
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.SectionTitle
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.CancellationException

/** 演示专区的两个操作：载入 3 周记录 / 清空记录。 */
internal enum class DemoAction { Load, Clear }

/** 演示专区只在演示包提供 [DemoDataTools] 时出现；正式包为 null 时整块不渲染。 */
internal fun demoSectionVisible(demo: DemoDataTools?): Boolean = demo != null

/**
 * 执行一次演示数据操作：成功返回 true，异常返回 false。
 * 协程取消照常抛出，避免把「用户离开页面」当成失败并弹提示。
 */
internal suspend fun runDemoAction(block: suspend () -> Unit): Boolean = try {
    block()
    true
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    false
}

/**
 * 「我的」页底部的演示专区（只在演示包出现）：载入 3 周学习记录 / 清空记录体验新用户。
 *
 * 两行操作各有一个小按钮，下面一行说明「仅演示版：学习记录保存在本机」。
 * 操作由 [MeScreen] 发起；[busy] 非空时两个操作都不再响应点击，正在执行的一行显示加载文案。
 */
@Composable
internal fun DemoSection(
    demo: DemoDataTools?,
    busy: DemoAction?,
    onLoad: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!demoSectionVisible(demo)) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(modifier.fillMaxWidth()) {
        SectionTitle(s["profile.me.demo.title"])
        ECard(
            modifier = Modifier.fillMaxWidth(),
            radius = t.radii.xl,
            padding = PaddingValues(0.dp),
        ) {
            Column {
                DemoRow(
                    label = s["profile.me.demo.load"],
                    action = if (busy == DemoAction.Load) {
                        s["profile.me.demo.loading"]
                    } else {
                        s["profile.me.demo.load_action"]
                    },
                    primary = true,
                    enabled = busy == null,
                    onClick = onLoad,
                )
                Box(Modifier.fillMaxWidth().height(DividerHeight).background(t.colors.line))
                DemoRow(
                    label = s["profile.me.demo.clear"],
                    action = if (busy == DemoAction.Clear) {
                        s["profile.me.demo.clearing"]
                    } else {
                        s["profile.me.demo.clear_action"]
                    },
                    primary = false,
                    enabled = busy == null,
                    onClick = onClear,
                )
                EText(
                    text = s["profile.me.demo.note"],
                    modifier = Modifier.padding(horizontal = t.spacing.md, vertical = t.spacing.md),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
            }
        }
    }
}

/** 一行操作：左侧说明文字占满剩余宽度，右侧小按钮；[enabled] 为 false 时点击被忽略。 */
@Composable
private fun DemoRow(
    label: String,
    action: String,
    primary: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.md, vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EText(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
            color = t.colors.ink,
            maxLines = 2,
        )
        SmallButton(
            text = action,
            onClick = { if (enabled) onClick() },
            primary = primary,
        )
    }
}

private val DividerHeight = 1.dp
