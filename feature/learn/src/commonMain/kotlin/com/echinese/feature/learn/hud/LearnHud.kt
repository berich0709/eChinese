package com.echinese.feature.learn.hud

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.Course
import com.echinese.core.model.learning.ProgressSnapshot

/**
 * 学习 Tab 顶部 HUD（原型 s-learn 顶部：课程胶囊、连续天数、XP、今日目标环）。
 * 骨架占位：只显示课程名；L-01 按原型实现，签名保持不变。
 */
@Composable
fun LearnHud(course: Course?, progress: ProgressSnapshot?, onCourseClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(course?.level ?: "", Modifier.clickable(onClick = onCourseClick), style = TextStyles.Title)
    }
}
