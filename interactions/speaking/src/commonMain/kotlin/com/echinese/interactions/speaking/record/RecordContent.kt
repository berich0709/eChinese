package com.echinese.interactions.speaking.record

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.PulseRing
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.api.StepUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 跟读界面：句子卡片（示范音频）→ 大圆形麦克风 / 音量波形 → 评分后环形分数 + 逐字标注。
 * 待出分时麦克风隐藏，由引擎在底部显示「已提交，稍后出分」；考试模式永远不展示分数。
 */
@Composable
internal fun RecordContent(payload: RecordPayload, state: StepUiState<RecordResponse>, host: StepHost) {
    val exam = host.mode == StepMode.Exam
    val graded = state.result as? ScoreResult.Graded
    val score = if (exam) null else graded?.let(RecordScore::from)
    val answering = state.phase == StepPhase.Answering
    val t = LocalTokens.current
    // 点开的问题字和已申诉的字：新的出分结果（score 变化）时自动清空。
    var selectedIndex by remember(score) { mutableStateOf<Int?>(null) }
    var appealed by remember(score) { mutableStateOf<Set<Int>>(emptySet()) }

    fun panelAt(index: Int): RecordCharPanel? {
        val gradedScore = score ?: return null
        val char = payload.sentence.getOrNull(index) ?: return null
        val issue = gradedScore.issueAt(index, char.text)
            ?: RecordIssue(index, char.text, RecordIssueKind.Unknown)
        return RecordCharPanel(
            index = index,
            char = char.text,
            pinyin = gradedScore.pinyinAt(index, char.text) ?: char.pinyin,
            issue = issue,
        )
    }

    val selected = selectedIndex?.let(::panelAt)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (score != null) {
            RecordScoreHeader(score)
            Spacer(Modifier.height(t.spacing.lg))
        }
        SentenceCard(payload, score, host, selectedIndex) { index ->
            selectedIndex = if (selectedIndex == index) null else index
        }
        if (selected != null) {
            val panel = selected
            Spacer(Modifier.height(t.spacing.md))
            RecordIssuePanel(
                panel = panel,
                host = host,
                appealed = panel.index in appealed,
                onAppeal = {
                    host.event("appeal", appealExtra(payload, panel))
                    appealed = appealed + panel.index
                },
                onDismiss = { selectedIndex = null },
            )
        }
        if (answering) {
            Spacer(Modifier.height(t.spacing.xl))
            RecordingPanel(state.response, host)
        } else if (!exam && state.result is ScoreResult.Pending) {
            Spacer(Modifier.height(t.spacing.xl))
            PendingNote()
        }
    }
}

/** 「我读对了」的学习事件参数：被申诉的字 + 题目 id（payload 没有 itemId 时省略）。 */
private fun appealExtra(payload: RecordPayload, panel: RecordCharPanel): Map<String, String> = buildMap {
    put("char", panel.char)
    put("index", panel.index.toString())
    payload.itemId?.let { put("itemId", it) }
}

@Composable
private fun SentenceCard(
    payload: RecordPayload,
    score: RecordScore?,
    host: StepHost,
    selectedIndex: Int?,
    onIssueTap: (Int) -> Unit,
) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        raised = true,
        radius = t.radii.card,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.xl),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            RecordSentence(payload, score, host, selectedIndex, onIssueTap)
            val audio = payload.audio
            if (audio != null) {
                Spacer(Modifier.height(t.spacing.md))
                DemoButtons(audio, host)
            }
        }
    }
}

@Composable
private fun DemoButtons(audio: MediaRef, host: StepHost) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(LocalTokens.current.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DemoButton(str("speaking.record.listen"), EIcons.Speaker) { host.audio.play(audio, 1f) }
        DemoButton(str("speaking.record.slow"), null) { host.audio.play(audio, 0.6f) }
    }
}

/** 小号线框按钮（原型 .sp-listen button）：示范播放和 0.6× 慢速。 */
@Composable
private fun DemoButton(label: String, icon: ImageVector?, onClick: () -> Unit) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.md)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(t.colors.card, shape)
            .border(2.dp, t.colors.line, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) EIcon(icon, tint = t.colors.brandInk, size = 20.dp)
        EText(
            text = label,
            style = TextStyles.Small.copy(fontWeight = FontWeight.ExtraBold),
            color = t.colors.brandInk,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecordingPanel(response: RecordResponse?, host: StepHost) {
    val t = LocalTokens.current
    val scope = rememberCoroutineScope()
    var recording by remember { mutableStateOf(false) }
    var errorKey by remember { mutableStateOf<String?>(null) }
    var level by remember { mutableFloatStateOf(0f) }

    // P2：离开组合（换题 / 关闭课时 / 退出）时还在录音就停掉，释放麦克风。
    // stop 用不挂在组合作用域上的作用域执行：rememberCoroutineScope 会随组合一起取消，launch 就来不及跑。
    val recordingOnLeave by rememberUpdatedState(recording)
    val stopScope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Unconfined) }
    DisposableEffect(Unit) {
        onDispose {
            if (shouldStopRecordingOnDispose(recordingOnLeave)) {
                stopScope.launch {
                    try {
                        host.recorder.stop()
                    } finally {
                        stopScope.cancel()
                    }
                }
            } else {
                stopScope.cancel()
            }
        }
    }

    // 录音期间订阅音量流；停止后立刻归零，避免下一题残留。
    LaunchedEffect(recording) {
        if (!recording) {
            level = 0f
            return@LaunchedEffect
        }
        host.recorder.level.collect { level = it.coerceIn(0f, 1f) }
    }

    fun toggle() {
        if (recording) {
            scope.launch {
                val recordingResult = host.recorder.stop()
                recording = false
                if (recordingResult != null) {
                    host.onResponse(RecordResponse(recordingResult.localPath, recordingResult.durationMs))
                } else {
                    host.onResponse(null)
                }
            }
            return
        }
        scope.launch {
            errorKey = null
            val granted = host.recorder.hasPermission() || host.recorder.requestPermission()
            if (!granted) {
                errorKey = "speaking.record.permission"
                host.onResponse(null)
                return@launch
            }
            if (host.recorder.start()) {
                recording = true
            } else {
                errorKey = "speaking.record.start_failed"
                host.onResponse(null)
            }
        }
    }

    val labelKey = when {
        recording -> "speaking.record.recording"
        response != null -> "speaking.record.rerecord"
        else -> "speaking.record.tap"
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
            if (recording) {
                PulseRing(Modifier.size(140.dp), color = t.colors.bad, strokeWidth = 5.dp)
            }
            MicButton(recording = recording, onClick = ::toggle)
        }
        if (recording) {
            Spacer(Modifier.height(t.spacing.xs))
            Waveform(level)
        }
        Spacer(Modifier.height(t.spacing.sm))
        EText(
            text = str(labelKey),
            style = TextStyles.Body,
            color = t.colors.muted,
            align = TextAlign.Center,
            maxLines = 2,
        )
        errorKey?.let { key ->
            Spacer(Modifier.height(t.spacing.xs))
            EText(
                text = str(key),
                style = TextStyles.Small,
                color = t.colors.bad,
                align = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** 大圆形麦克风（原型 .mic）：108dp、6dp 厚度；录音时变红，可反复点按开始 / 停止。 */
@Composable
private fun MicButton(recording: Boolean, onClick: () -> Unit) {
    val t = LocalTokens.current
    val face = if (recording) t.colors.bad else t.colors.brand
    val edge = if (recording) t.colors.badDark else t.colors.brandDark
    val label = str(if (recording) "speaking.record.mic_stop" else "speaking.record.mic_start")
    Box(Modifier.size(114.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(108.dp)
                .offset(y = 6.dp)
                .background(edge, CircleShape),
        )
        Box(
            modifier = Modifier
                .size(108.dp)
                .clip(CircleShape)
                .background(face, CircleShape)
                .semantics { contentDescription = label }
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            EIcon(EIcons.Mic, tint = t.colors.onBrand, size = 46.dp)
        }
    }
}

private val WaveFull = listOf(0.35f, 0.6f, 0.9f, 0.55f, 1f, 0.7f, 0.95f, 0.55f, 0.35f)
private val WaveReduced = listOf(0.4f, 0.7f, 1f, 0.65f, 0.9f, 0.6f, 0.4f)
private val WaveOff = listOf(0.35f, 0.65f, 1f, 0.65f, 0.35f)

/**
 * 音量波形：Full 用完整音量、Reduced 量化成四档、Off 只画静态条（不订阅动画）。
 * 高度只随录音音量变化，不自己跑无限动画。
 */
@Composable
private fun Waveform(level: Float) {
    val t = LocalTokens.current
    val motion = LocalMotion.current
    val factors = when (motion) {
        MotionLevel.Full -> WaveFull
        MotionLevel.Reduced -> WaveReduced
        MotionLevel.Off -> WaveOff
    }
    val live = when (motion) {
        MotionLevel.Off -> 0f
        MotionLevel.Reduced -> (level * 4f).roundToInt() / 4f
        MotionLevel.Full -> level
    }
    Row(
        modifier = Modifier.height(36.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        factors.forEach { factor ->
            val amplitude = if (motion == MotionLevel.Off) factor else (0.25f + live * 0.75f) * factor
            Box(
                Modifier
                    .width(4.dp)
                    .height((6f + amplitude * 30f).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(t.colors.bad),
            )
        }
    }
}

@Composable
private fun PendingNote() {
    val t = LocalTokens.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(EIcons.Clock, tint = t.colors.muted, size = 20.dp)
        EText(str("speaking.record.pending"), style = TextStyles.Body, color = t.colors.muted, maxLines = 1)
    }
}

/** P2：离开组合时还在录音才需要主动 stop；没在录音就不必打扰录音器。 */
internal fun shouldStopRecordingOnDispose(recording: Boolean): Boolean = recording
