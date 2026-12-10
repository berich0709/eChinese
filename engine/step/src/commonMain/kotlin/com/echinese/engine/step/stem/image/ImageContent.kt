package com.echinese.engine.step.stem.image

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.icons.Illustrations
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.StepHost
import coil3.compose.SubcomposeAsyncImage

/**
 * 图片内容。已知的离线插画（mock 数据里的 rice / tea / noodle / coffee）直接画内置 ImageVector；
 * 其它地址用 Coil 加载 host.resolve() 给出的地址：http(s) 网络图片由 Coil 网络模块直接下载并写进
 * 单例 ImageLoader 的磁盘缓存（预取与界面共用同一份），本地地址同样可以加载；
 * 加载中 / 失败显示占位插画，失败时上报一次 image_unavailable 事件。
 */
@Composable
internal fun ImageContent(
    spec: ImageSpec,
    host: StepHost,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val artwork = remember(spec.art, spec.ref.url) { ImageArtwork.resolve(spec) }
    if (artwork != null) {
        Image(
            painter = rememberVectorPainter(artwork),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
    } else {
        SubcomposeAsyncImage(
            model = host.resolve(spec.ref),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Fit,
            loading = { PlaceholderImage(contentDescription) },
            error = {
                LaunchedEffect(spec.ref.url) { host.event("image_unavailable", mapOf("url" to spec.ref.url)) }
                PlaceholderImage(contentDescription)
            },
        )
    }
}

/** 按显式 art 字段或 URL 文件名匹配内置插画；匹配不到返回 null（走占位插画）。 */
internal object ImageArtwork {
    fun resolve(spec: ImageSpec): ImageVector? {
        val raw = spec.art ?: spec.ref.url.substringAfterLast('/').substringBefore('?').substringBefore('.')
        val name = raw.lowercase()
        return when {
            "rice" in name -> Illustrations.Rice
            "noodle" in name -> Illustrations.Noodle
            "tea" in name -> Illustrations.Tea
            "coffee" in name -> Illustrations.Coffee
            else -> null
        }
    }
}

/**
 * 离线占位插画：山 + 太阳的简化图形，颜色全部来自 token。
 * 不用位图，低端机没有额外的解码和内存开销。
 */
@Composable
internal fun PlaceholderImage(contentDescription: String, modifier: Modifier = Modifier) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.lg)
    Box(
        modifier
            .clip(shape)
            .background(t.colors.bg, shape)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        val sun = t.colors.goldSoft
        val mountain = t.colors.line
        val ground = t.colors.muted
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            drawCircle(
                color = sun,
                radius = minOf(w, h) * 0.12f,
                center = Offset(w * 0.72f, h * 0.30f),
            )
            val path = Path().apply {
                moveTo(0f, h * 0.78f)
                lineTo(w * 0.30f, h * 0.42f)
                lineTo(w * 0.54f, h * 0.68f)
                lineTo(w * 0.70f, h * 0.52f)
                lineTo(w, h * 0.78f)
                close()
            }
            drawPath(path, mountain)
            drawLine(
                color = ground,
                start = Offset(0f, h * 0.80f),
                end = Offset(w, h * 0.80f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
