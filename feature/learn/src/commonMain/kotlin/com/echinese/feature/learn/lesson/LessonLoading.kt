package com.echinese.feature.learn.lesson

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.delay

/**
 * 加载超过这个时间才显示骨架。更快的加载不显示占位：页面背景保持透明，上一屏透过导航过渡露出来，
 * 内容到了直接淡入，避免「先闪一屏占位再出内容」。数值来自任务书（< 150ms 不显示占位）。
 */
internal const val LESSON_SKELETON_DELAY_MS = 150L

/**
 * 加载 → 内容的过渡（docs/体感规范.md「加载 → 内容」）：
 * - [loaded] 在 [LESSON_SKELETON_DELAY_MS] 内变 true：不显示骨架，内容按 `overlay.contentFadeMillis` 淡入；
 * - 更慢：先显示 [skeleton]，内容到达后垫在骨架上方淡入，淡入结束后骨架自然被盖住、不再绘制；
 * - MotionLevel.Off：`contentFadeMillis` 为 0，直接到终态。
 */
@Composable
internal fun LessonLoadingReveal(
    loaded: Boolean,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val level = LocalMotion.current
    val fadeMillis = remember(level) { MotionSpec.of(level).overlay.contentFadeMillis }
    var showSkeleton by remember { mutableStateOf(false) }
    LaunchedEffect(loaded) {
        if (!loaded) {
            showSkeleton = false
            delay(LESSON_SKELETON_DELAY_MS)
            showSkeleton = true
        }
    }
    val animated by animateFloatAsState(
        targetValue = if (loaded) 1f else 0f,
        animationSpec = if (fadeMillis > 0) tween(fadeMillis, easing = LinearOutSlowInEasing) else snap(),
        label = "lesson.loading.content",
    )
    // Off 档位不经过动画状态，直接取终态。
    val progress = if (fadeMillis > 0) animated else if (loaded) 1f else 0f
    Box(Modifier.fillMaxSize()) {
        if (showSkeleton && (!loaded || progress < 1f)) skeleton()
        if (loaded) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress }) { content() }
        }
    }
}

/**
 * 课时加载骨架（与课时页同样的布局骨架）：顶部关闭占位 + 进度条、题型 / 题干占位、
 * 两张选项卡占位和底部按钮占位。全部是静态浅灰圆角块，不做 shimmer 动画。
 */
@Composable
internal fun LessonLoadingSkeleton(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Column(
        modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = t.spacing.sm,
                    end = t.spacing.lg,
                    top = t.spacing.xs,
                    bottom = t.spacing.sm,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBlock(Modifier.size(40.dp), radius = t.radii.sm)
            SkeletonBlock(
                Modifier.weight(1f).padding(horizontal = t.spacing.sm).height(14.dp),
                radius = t.radii.pill,
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = t.spacing.page),
            verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
        ) {
            SkeletonBlock(Modifier.width(84.dp).height(22.dp), radius = t.radii.sm)
            SkeletonBlock(Modifier.fillMaxWidth().height(26.dp))
            SkeletonBlock(Modifier.fillMaxWidth(0.72f).height(26.dp))
            Spacer(Modifier.height(t.spacing.xs))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
                SkeletonBlock(Modifier.weight(1f).height(88.dp), radius = t.radii.xl)
                SkeletonBlock(Modifier.weight(1f).height(88.dp), radius = t.radii.xl)
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = t.spacing.page,
                    end = t.spacing.page,
                    top = t.spacing.md,
                    bottom = t.spacing.xxl,
                ),
        ) {
            SkeletonBlock(
                Modifier.fillMaxWidth().height(t.buttonHeight + t.buttonDepth),
                radius = t.radii.lg,
            )
        }
    }
}
