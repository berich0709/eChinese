package com.echinese.feature.learn.study

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 学习页加载骨架（PF-1 ①）：顶部课程标题位 +「今天这一课」卡 + 课程表 3 行。
 *
 * 全部是 designsystem 的 [SkeletonBlock]（静态浅灰圆角，不做 shimmer / 持续动画），颜色和圆角只从
 * [LocalTokens] 取；数据没回来时先画这一屏，页面框架立刻有画面，不再是白屏。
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
        TodayCardSkeleton()
        SkeletonBlock(Modifier.width(120.dp).height(18.dp), radius = t.radii.xs)
        repeat(3) { ScheduleRowSkeleton() }
    }
}

/** 「今天这一课」卡骨架：小标题、课名、场景说明、进度条和按钮位。 */
@Composable
private fun TodayCardSkeleton() {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.card))
            .background(t.colors.card)
            .padding(t.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        SkeletonBlock(Modifier.width(100.dp).height(12.dp), radius = t.radii.xs)
        SkeletonBlock(Modifier.fillMaxWidth(0.72f).height(24.dp), radius = t.radii.sm)
        SkeletonBlock(Modifier.fillMaxWidth(0.9f).height(12.dp), radius = t.radii.xs)
        SkeletonBlock(Modifier.fillMaxWidth().height(8.dp), radius = t.radii.pill)
        SkeletonBlock(Modifier.width(120.dp).height(36.dp), radius = t.radii.md)
    }
}

/** 课程表的一行骨架：课序号方块 + 课名 / 副行 + 右侧状态。 */
@Composable
private fun ScheduleRowSkeleton() {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.card)
            .padding(t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        SkeletonBlock(Modifier.size(36.dp), radius = t.radii.sm)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            SkeletonBlock(Modifier.fillMaxWidth(0.55f).height(14.dp), radius = t.radii.xs)
            SkeletonBlock(Modifier.fillMaxWidth(0.35f).height(10.dp), radius = t.radii.xs)
        }
        SkeletonBlock(Modifier.size(18.dp), radius = t.radii.pill)
    }
}
