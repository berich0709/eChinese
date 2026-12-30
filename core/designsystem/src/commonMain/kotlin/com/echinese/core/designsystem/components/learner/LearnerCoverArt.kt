package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import com.echinese.core.designsystem.slot.LocalRemoteImage

/**
 * Figma C 端三套高温度水彩封面插画资源：
 * - [MarketWarm]：生活与职场烟火街市（早市/咖啡馆/通勤）
 * - [ExamStudio]：安静备考书桌（灯下真题卷与耳机）
 * - [CourtyardStudy]：书院庭院课本（竹影窗台与讲义）
 */
enum class LearnerCoverArt(val resourcePath: String) {
    MarketWarm("illustrations/cover-market-warm.jpg"),
    ExamStudio("illustrations/cover-exam-studio.jpg"),
    CourtyardStudy("illustrations/cover-courtyard-study.jpg"),
}

internal expect fun loadLearnerCoverBitmap(art: LearnerCoverArt): ImageBitmap?

fun coverArtForCourse(courseId: String, level: Int = 1, track: String = ""): LearnerCoverArt {
    val normTrack = track.lowercase()
    val normId = courseId.lowercase()
    return when {
        "exam" in normTrack || "hsk4" in normId || "hsk5" in normId || level >= 4 -> LearnerCoverArt.ExamStudio
        "work" in normTrack || "daily" in normTrack || "speak" in normId || level <= 2 -> LearnerCoverArt.MarketWarm
        else -> LearnerCoverArt.CourtyardStudy
    }
}

fun coverArtForQuickPractice(speaking: Boolean): LearnerCoverArt =
    if (speaking) LearnerCoverArt.MarketWarm else LearnerCoverArt.CourtyardStudy

@Composable
fun LearnerCoverBox(
    art: LearnerCoverArt,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val remote = LocalRemoteImage.current
    val cleanUrl = coverUrl?.trim()?.takeIf { it.isNotEmpty() }
    if (remote != null && cleanUrl != null) {
        remote.Image(
            url = cleanUrl,
            contentDescription = contentDescription,
            modifier = modifier,
            fallback = {
                LearnerCoverArtwork(
                    art = art,
                    modifier = Modifier.fillMaxSize(),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                )
            },
        )
    } else {
        LearnerCoverArtwork(
            art = art,
            modifier = modifier,
            contentDescription = contentDescription,
            contentScale = contentScale,
        )
    }
}

@Composable
fun LearnerCoverArtwork(
    art: LearnerCoverArt,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bitmap = remember(art) { loadLearnerCoverBitmap(art) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
    } else {
        FallbackWatercolorArtwork(art = art, modifier = modifier)
    }
}

@Composable
private fun FallbackWatercolorArtwork(art: LearnerCoverArt, modifier: Modifier = Modifier) {
    val (top, bottom, sun, hill) = when (art) {
        LearnerCoverArt.MarketWarm -> listOf(
            Color(0xFFFDE6D2),
            Color(0xFFF6B98E),
            Color(0xFFFF8F52),
            Color(0xFFC9643B),
        )
        LearnerCoverArt.ExamStudio -> listOf(
            Color(0xFFDCE7F5),
            Color(0xFF9EB7D6),
            Color(0xFFF2C46D),
            Color(0xFF2D4B73),
        )
        LearnerCoverArt.CourtyardStudy -> listOf(
            Color(0xFFE1EFE8),
            Color(0xFFA9CBBF),
            Color(0xFFEBBF75),
            Color(0xFF356859),
        )
    }
    Box(
        modifier = modifier.background(Brush.verticalGradient(listOf(top, bottom))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas
            drawCircle(
                color = sun.copy(alpha = 0.72f),
                radius = minOf(w, h) * 0.22f,
                center = Offset(w * 0.76f, h * 0.32f),
            )
            val hillPath = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.68f)
                quadraticTo(w * 0.34f, h * 0.46f, w * 0.66f, h * 0.66f)
                quadraticTo(w * 0.85f, h * 0.78f, w, h * 0.56f)
                lineTo(w, h)
                close()
            }
            drawPath(hillPath, hill.copy(alpha = 0.55f))
        }
    }
}
