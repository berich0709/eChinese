package com.echinese.feature.learn.lesson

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import com.echinese.core.designsystem.components.basic.KindBadge
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.ButtonTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.score.ScoreResult
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.api.Recording
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.GroupSharedMaterial
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.RenderStep
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StemColumn
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.fallback.FallbackPolicy
import com.echinese.engine.step.fallback.FallbackStepCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * 课时完成的最后一帧：走完最后一步后、完成页就绪前，继续显示最后一题（而不是整屏背景色）。
 *
 * 这是 [com.echinese.engine.lesson.LessonScreen] 的静态复刻：同样的顶栏 / 题型 + 题干 + 插件 / 底部按钮，
 * 数据取自已检查的 [LessonState]（[state.result] 是判分结果，插件会显示对错）。期间不响应点击
 * （盖一层吞掉指针事件的透明层），避免在等完成页数据时重复作答或误触退出。
 *
 * 只使用 engine 的公开能力（[StemColumn] / [RenderStep] / [StepHost]），不复制插件本身。
 */
@Composable
internal fun LessonSnapshot(
    state: LessonState,
    catalog: StepCatalog,
    settings: UserSettings,
    audio: AudioPlayer?,
) {
    if (state.empty) return
    val t = LocalTokens.current
    val s = LocalStrings.current
    val motion = LocalMotion.current
    val effectiveExplain = settings.effectiveExplainLang
    val host = remember(state, catalog, effectiveExplain, settings.pinyinDisplay, motion, audio) {
        SnapshotStepHost(
            explainLang = effectiveExplain,
            motion = motion,
            audio = audio ?: SilentAudio,
            pinyinDisplay = settings.pinyinDisplay,
            catalog = catalog,
        )
    }
    val progress = snapshotProgress(state.index, state.total, state.phase != StepPhase.Answering, state.progressBefore)
    Box(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(Modifier.fillMaxSize()) {
            SnapshotTopBar(progress = progress, closeLabel = s["lesson.close"])
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page),
                verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
            ) {
                // 题组小题：共享材料显示在题目上方（静态快照只显示最后一题，不会重复）。
                state.step?.group?.let { group ->
                    GroupSharedMaterial(group = group, catalog = catalog, host = host)
                }
                SnapshotStepHeader(state)
                when (val resolution = state.resolution) {
                    is Resolution.Playable -> {
                        StemColumn(resolution.step.stem, catalog, host)
                        RenderStep(resolution, state.response, state.phase, state.result, host)
                    }
                    is Resolution.Unsupported -> FallbackStepCard(
                        outcome = FallbackPolicy.forResolution(resolution, StepMode.Learn),
                        onSkip = {},
                    )
                    null -> Unit
                }
                Spacer(Modifier.height(t.spacing.xxl))
            }
            SnapshotBottomBar(state)
        }
        // 完成写入期间不接受任何点击：这是上一帧的静态快照，不是可作答的页面。
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    }
                },
        )
    }
}

/**
 * 快照的进度：与课时进度条同一口径。分母 = [progressBefore] + 本节会话的步骤数：
 * 续播的 [progressBefore] 是断点前的步数，错题重做是首轮整课的步数（进度条总数 + N，B-3），
 * 冻结帧不会跳回按重做步数单独算的进度。
 */
internal fun snapshotProgress(index: Int, total: Int, checked: Boolean, progressBefore: Int): Float {
    val all = total + progressBefore
    if (all <= 0) return 1f
    val done = progressBefore + index + if (checked) 1 else 0
    return (done.toFloat() / all).coerceIn(0f, 1f)
}

@Composable
private fun SnapshotTopBar(progress: Float, closeLabel: String) {
    val t = LocalTokens.current
    Box(
        Modifier.fillMaxWidth().padding(
            start = t.spacing.sm,
            end = t.spacing.lg,
            top = t.spacing.xs,
            bottom = t.spacing.sm,
        ),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(EIcons.X, closeLabel, onClick = {})
            LinearBar(progress, Modifier.weight(1f).padding(horizontal = t.spacing.sm))
        }
    }
}

@Composable
private fun SnapshotStepHeader(state: LessonState) {
    val step = state.step ?: return
    val kind = step.kind
    if (kind != null) KindBadge(LocalStrings.current["lesson.kind.$kind"], icon = kindIcon(kind))
    val instruction = step.instruction
    if (instruction != null) EText(instruction[LocalStrings.current.lang], style = TextStyles.Question)
}

@Composable
private fun SnapshotBottomBar(state: LessonState) {
    val s = LocalStrings.current
    val t = LocalTokens.current
    val tone = when ((state.result as? ScoreResult.Graded)?.correct) {
        true -> ButtonTone.Ok
        false -> ButtonTone.Bad
        null -> ButtonTone.Brand
    }
    Box(
        Modifier.fillMaxWidth().padding(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.md,
            bottom = t.spacing.xxl,
        ),
    ) {
        PrimaryButton(s[if (tone == ButtonTone.Bad) "ds.got_it" else "ds.continue"], onClick = {}, tone = tone)
    }
}

/** 题型图标：与 engine 的课时页保持一致，避免快照切到完成页时图标闪变。 */
private fun kindIcon(kind: String): ImageVector? = when (kind) {
    "listening" -> EIcons.Headph
    "speaking" -> EIcons.Mic
    "reading", "sentence", "explain" -> EIcons.Book
    "writing", "fill", "order", "compose" -> EIcons.Pen
    "word" -> EIcons.Cards
    "tone" -> EIcons.Tone
    "image", "match", "parts" -> EIcons.Grid
    else -> null
}

/**
 * 快照用的宿主：只负责把题干 / 插件画出来。作答回调是空实现（页面盖了指针拦截层），
 * 录音能力给一个静默实现，避免快照期间触碰麦克风。
 */
private class SnapshotStepHost(
    override val explainLang: LangCode,
    override val motion: MotionLevel,
    override val audio: AudioPlayer,
    override val pinyinDisplay: String,
    private val catalog: StepCatalog,
) : StepHost {
    override val mode: StepMode = StepMode.Learn
    override val recorder: Recorder = SilentRecorder

    override fun onResponse(response: Any?) = Unit

    override fun requestSubmit() = Unit

    override fun optionRenderer(type: String): OptionRenderer? = catalog.options[type]
}

private object SilentAudio : AudioPlayer {
    override val state: StateFlow<AudioState> = MutableStateFlow(AudioState.Idle)

    override fun play(ref: MediaRef, speed: Float) = Unit

    override fun pause() = Unit

    override fun stop() = Unit
}

private object SilentRecorder : Recorder {
    override val level: Flow<Float> = emptyFlow()

    override suspend fun hasPermission(): Boolean = false

    override suspend fun requestPermission(): Boolean = false

    override suspend fun start(): Boolean = false

    override suspend fun stop(): Recording? = null
}
