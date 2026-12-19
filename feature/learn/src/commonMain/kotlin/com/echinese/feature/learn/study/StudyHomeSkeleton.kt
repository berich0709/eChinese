package com.echinese.feature.learn.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 学习页加载骨架（PF-1 ①，XLG-CS-6 改版后）：顶部课程标题位 + 目的标签 + 课程横向路线 +
 * 单元横幅 + 课圆钮 + 当前课气泡。全部是 designsystem 的 [SkeletonBlock]（静态浅灰圆角，
 * 不做 shimmer / 持续动画），颜色和圆角只从 [LocalTokens] 取；数据没回来时先画这一屏，不再是白屏。
 */
@Composable
internal fun StudyHomeSkeleton(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SkeletonBlock(Modifier.width(170.dp).height(26.dp), radius = t.radii.sm)
            Spacer(Modifier.weight(1f))
            SkeletonBlock(Modifier.width(88.dp).height(26.dp), radius = t.radii.pill)
        }
        SkeletonBlock(Modifier.width(150.dp).height(24.dp), radius = t.radii.pill)
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            repeat(3) {
                SkeletonBlock(Modifier.width(64.dp).height(28.dp), radius = t.radii.pill)
            }
        }
        SkeletonBlock(Modifier.fillMaxWidth().height(64.dp), radius = t.radii.md)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            SkeletonBlock(Modifier.size(58.dp), radius = t.radii.pill)
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                SkeletonBlock(Modifier.width(90.dp).height(12.dp), radius = t.radii.xs)
                SkeletonBlock(Modifier.width(130.dp).height(12.dp), radius = t.radii.xs)
            }
        }
        SkeletonBlock(Modifier.fillMaxWidth().height(170.dp), radius = t.radii.lg)
    }
}
