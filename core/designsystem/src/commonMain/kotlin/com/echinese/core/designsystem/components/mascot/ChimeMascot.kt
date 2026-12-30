package com.echinese.core.designsystem.components.mascot

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import kotlinx.coroutines.launch

/** Chime 小绿芽情绪状态。 */
enum class ChimeMood {
    Idle,
    Happy,
    Celebrate,
    Thinking,
    Sad,
    Speaking,
}

/** Chime 小绿芽构图姿态：[Full] 全身带小绿衣红腰带；[Peek] 仅头部加前景双小爪。 */
enum class ChimePose {
    Full,
    Peek,
}

/**
 * Chime 小绿芽数字人组件（零外部重依赖，严格遵循 [LocalMotion] 动效分级）：
 * - [mouthOpen] 预留外部音频振幅驱动口型（0..1）；不传时在 [ChimeMood.Speaking] 自动执行有限次节奏开合，不跑无休止后台动画；
 * - [pulseKey] 变更时触发一次轻快点头/芽叶微摆，适合收发新消息或答对题目时联动。
 */
@Composable
fun ChimeMascot(
    mood: ChimeMood = ChimeMood.Idle,
    pose: ChimePose = ChimePose.Full,
    size: Dp = 96.dp,
    mouthOpen: Float? = null,
    coverEyes: Boolean = false,
    pulseKey: Int = 0,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotion.current
    val bob = remember { Animatable(0f) }
    val sprout = remember { Animatable(0f) }
    val speakingMouth = remember { Animatable(0.55f) }

    LaunchedEffect(mood, pulseKey, motion) {
        if (motion == MotionLevel.Off) {
            bob.snapTo(0f)
            sprout.snapTo(0f)
            speakingMouth.snapTo(if (mood == ChimeMood.Speaking) 0.72f else 0.5f)
            return@LaunchedEffect
        }
        val amp = if (motion == MotionLevel.Reduced) 0.5f else 1f
        when (mood) {
            ChimeMood.Celebrate -> {
                launch {
                    repeat(2) {
                        bob.animateTo(-7f * amp, tween(160, easing = FastOutSlowInEasing))
                        bob.animateTo(0f, tween(190, easing = FastOutSlowInEasing))
                    }
                }
                launch {
                    repeat(2) {
                        sprout.animateTo(9f * amp, tween(170))
                        sprout.animateTo(-6f * amp, tween(170))
                    }
                    sprout.animateTo(0f, tween(150))
                }
            }
            ChimeMood.Speaking -> {
                launch {
                    val frames = listOf(0.92f, 0.36f, 0.85f, 0.42f, 0.96f, 0.38f, 0.78f, 0.52f)
                    for (f in frames) {
                        speakingMouth.animateTo(f, tween(135, easing = FastOutSlowInEasing))
                    }
                }
                launch {
                    repeat(2) {
                        sprout.animateTo(5f * amp, tween(220))
                        sprout.animateTo(-4f * amp, tween(220))
                    }
                    sprout.animateTo(0f, tween(180))
                }
            }
            ChimeMood.Happy -> {
                bob.animateTo(-4f * amp, tween(180, easing = FastOutSlowInEasing))
                bob.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            }
            else -> {
                bob.animateTo(0f, tween(180))
                sprout.animateTo(0f, tween(180))
            }
        }
    }

    val aspect = if (pose == ChimePose.Full) CHIME_FULL_H / CHIME_VIEW_W else CHIME_PEEK_H / CHIME_VIEW_W
    val heightDp = size * aspect
    val semMod = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    Box(
        modifier = semMod.size(width = size, height = heightDp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawChimeMascot(
                mood = mood,
                pose = pose,
                bobOffset = bob.value,
                sproutAngle = sprout.value,
                mouthOpen = mouthOpen ?: speakingMouth.value,
                coverEyes = coverEyes,
            )
        }
        // 全身姿态且尺寸足够时叠加清晰矢量胸标字样 "chime"
        if (pose == ChimePose.Full && size >= 58.dp) {
            val scale = size.value / CHIME_VIEW_W
            BasicText(
                text = "chime",
                style = TextStyle(
                    color = Color.White,
                    fontSize = (18.5f * scale).coerceAtLeast(6f).sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.3f * scale).sp,
                ),
                modifier = Modifier.offset(x = (2.5f * scale).dp, y = (171f * scale).dp),
            )
        }
    }
}
