package com.echinese.core.designsystem.components.video

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.slot.VideoEngine
import com.echinese.core.designsystem.slot.VideoSession
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.slot.VideoState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 测试用假播放器内核：不建 ExoPlayer、不联网；状态由用例直接摆好，
 * 画面画一帧测试图（天空 + 山 + 汉字），用于截图里区分「有画面 / 只有封面」。
 * 只放在 jvmTest，不参与正式包。
 */
internal class FakeVideoSession(
    /** load() 之后进入的状态（截图用例直接构造播放中 / 加载中 / 失败）。 */
    var stateOnLoad: VideoState = VideoState(),
) : VideoSession {
    private val _state = MutableStateFlow(VideoState())
    override val state: StateFlow<VideoState> = _state.asStateFlow()

    var source: VideoSource? = null
    var loadCount = 0
        private set
    var lastStartMs = 0L
        private set
    var lastAutoPlay = false
        private set
    var playCount = 0
        private set
    var pauseCount = 0
        private set
    var releaseCount = 0
        private set
    var lastSeekMs: Long? = null
        private set
    var lastSpeed = 1f
        private set

    override fun load(source: VideoSource, startMs: Long, autoPlay: Boolean) {
        this.source = source
        loadCount++
        lastStartMs = startMs
        lastAutoPlay = autoPlay
        _state.value = stateOnLoad
    }

    override fun play() {
        playCount++
        _state.value = _state.value.copy(phase = VideoState.Phase.Playing)
    }

    override fun pause() {
        pauseCount++
        _state.value = _state.value.copy(phase = VideoState.Phase.Paused)
    }

    override fun seekTo(positionMs: Long) {
        lastSeekMs = positionMs
        _state.value = _state.value.copy(positionMs = positionMs)
    }

    override fun setSpeed(speed: Float) {
        lastSpeed = speed
        _state.value = _state.value.copy(speed = speed)
    }

    override fun release() {
        releaseCount++
    }

    fun emit(state: VideoState) {
        _state.value = state
    }
}

internal class FakeVideoEngine(
    private val surface: @Composable (Modifier) -> Unit = { VideoTestFrame(it) },
    private val factory: () -> FakeVideoSession = { FakeVideoSession() },
) : VideoEngine {
    val sessions = mutableListOf<FakeVideoSession>()
    val preloaded = mutableListOf<String>()

    override fun create(): VideoSession = factory().also { sessions += it }

    override fun preload(source: VideoSource) {
        preloaded += source.id
    }

    @Composable
    override fun Surface(session: VideoSession, modifier: Modifier) {
        surface(modifier)
    }
}

/**
 * 假画面：低多边形风景 + 「你好」，截图里一眼能看出首帧已经渲染。
 * [titleAtTop] 给内嵌控制条截图用：标题挪到左上角，避免白字压住画面正中的大播放按钮。
 */
@Composable
internal fun VideoTestFrame(modifier: Modifier, titleAtTop: Boolean = false) {
    val measurer = rememberTextMeasurer()
    val titleStyle = TextStyle(color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.Bold)
    val pinyinStyle = TextStyle(color = Color.White.copy(alpha = 0.8f), fontSize = 18.sp, fontWeight = FontWeight.Medium)
    Canvas(modifier) {
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF17324A), Color(0xFF5F93AE), Color(0xFFCFE3E8))),
        )
        drawCircle(Color(0xFFFFE3A3), radius = size.minDimension * 0.1f, center = Offset(size.width * 0.8f, size.height * 0.26f))
        val back = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, size.height * 0.68f)
            quadraticBezierTo(size.width * 0.28f, size.height * 0.42f, size.width * 0.55f, size.height * 0.66f)
            quadraticBezierTo(size.width * 0.75f, size.height * 0.82f, size.width, size.height * 0.6f)
            lineTo(size.width, size.height)
            close()
        }
        drawPath(back, Color(0xFF2C5B55))
        val front = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, size.height * 0.84f)
            quadraticBezierTo(size.width * 0.35f, size.height * 0.7f, size.width * 0.68f, size.height * 0.86f)
            quadraticBezierTo(size.width * 0.86f, size.height * 0.94f, size.width, size.height * 0.82f)
            lineTo(size.width, size.height)
            close()
        }
        drawPath(front, Color(0xFF1E3E3B))
        val titleLeft = if (titleAtTop) size.width * 0.06f else size.width * 0.5f - 46.dp.toPx()
        val titleTop = if (titleAtTop) size.height * 0.1f else size.height * 0.3f
        drawText(
            textMeasurer = measurer,
            text = "你好",
            topLeft = Offset(titleLeft, titleTop),
            style = titleStyle,
        )
        drawText(
            textMeasurer = measurer,
            text = "nǐ hǎo",
            topLeft = Offset(
                if (titleAtTop) titleLeft + 8.dp.toPx() else size.width * 0.5f - 24.dp.toPx(),
                titleTop + 58.dp.toPx(),
            ),
            style = pinyinStyle,
        )
    }
}
