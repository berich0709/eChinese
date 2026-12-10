package com.echinese.feature.learn.lessonpage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
 * 课页加载骨架（PF-1 ①）：头图、环节标题、本课学什么卡、环节列表。
 *
 * 顶栏（返回 + 标题）已经能画，数据没回来时先画这一屏；全部用 designsystem 的 [SkeletonBlock]，
 * 静态不闪、不在组合里做动画。
 */
@Composable
internal fun CourseLessonLoadingSkeleton(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        SkeletonBlock(Modifier.fillMaxWidth().height(154.dp), radius = t.radii.lg)
        SkeletonBlock(Modifier.width(90.dp).height(22.dp), radius = t.radii.sm)
        LearnCardSkeleton()
        SectionsCardSkeleton()
    }
}

/** 「本课学什么」卡：两行标签占位。 */
@Composable
private fun LearnCardSkeleton() {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.card)
            .padding(t.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            SkeletonBlock(Modifier.width(76.dp).height(28.dp), radius = t.radii.pill)
            SkeletonBlock(Modifier.width(64.dp).height(28.dp), radius = t.radii.pill)
            SkeletonBlock(Modifier.width(88.dp).height(28.dp), radius = t.radii.pill)
        }
        SkeletonBlock(Modifier.fillMaxWidth(0.62f).height(28.dp), radius = t.radii.pill)
    }
}

/** 环节卡：三行环节占位。 */
@Composable
private fun SectionsCardSkeleton() {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.card)
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        repeat(3) { index ->
            if (index > 0) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                SkeletonBlock(Modifier.size(40.dp), radius = t.radii.md)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    SkeletonBlock(Modifier.fillMaxWidth(0.48f).height(16.dp), radius = t.radii.xs)
                    SkeletonBlock(Modifier.fillMaxWidth(0.32f).height(10.dp), radius = t.radii.xs)
                }
            }
        }
    }
}
