package com.echinese.feature.learn.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.SkeletonBlock
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 单元要点页加载骨架（PF-1 ①）：单元头、关键句标题 / 卡片、生词语法卡。
 *
 * 顶栏已经能画，数据没回来时先画这一屏；全部用 designsystem 的 [SkeletonBlock]，
 * 静态不闪、颜色和圆角只从 [LocalTokens] 取。
 */
@Composable
internal fun UnitGuideLoadingSkeleton(modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        SkeletonBlock(Modifier.fillMaxWidth().height(112.dp), radius = t.radii.lg)
        SkeletonBlock(Modifier.width(110.dp).height(20.dp), radius = t.radii.sm)
        SkeletonBlock(Modifier.fillMaxWidth().height(96.dp), radius = t.radii.md)
        SkeletonBlock(Modifier.fillMaxWidth().height(104.dp), radius = t.radii.md)
        SkeletonBlock(Modifier.fillMaxWidth().height(168.dp), radius = t.radii.lg)
    }
}
