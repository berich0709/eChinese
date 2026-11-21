package com.echinese.engine.lesson.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 「现在不方便听 / 说」的提示条：LessonSession 记下跳过的类别并自动跳过本课同类题，
 * 界面把「暂停 15 分钟、不扣分」一直显示到本课结束，让用户知道后面的同类题为什么被跳过。
 */

/** 跳过提示条文案键；两类都跳过时优先显示口语（通常是更晚发生的操作）。 */
internal fun skipPauseKey(skipped: Set<String>): String? = when {
    skipped.any { it == "speaking" || it == "speak" } -> "lesson.skip_pause.speaking"
    skipped.any { it == "listening" || it == "listen" } -> "lesson.skip_pause.listening"
    else -> null
}

@Composable
internal fun SkipPauseBanner(skipped: Set<String>, modifier: Modifier = Modifier) {
    val key = skipPauseKey(skipped) ?: return
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    EText(
        text = LocalStrings.current[key],
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm)
            .clip(shape)
            .background(t.colors.goldSoft, shape)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
        style = TextStyles.Small,
        color = t.colors.ink2,
    )
}
