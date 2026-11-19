package com.echinese.engine.lesson.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.KindBadge
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.ButtonTone
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.slideUpIn
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.exit.ExitSheet
import com.echinese.engine.step.api.RenderStep
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StemColumn
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.fallback.FallbackPolicy
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.lookup.LookupPanelHost
import com.echinese.engine.step.stem.lookup.rememberLookupController
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import com.echinese.engine.step.fallback.FallbackStepCard
import kotlinx.coroutines.delay

/**
 * 课时页（原型 #s-l-*）：顶部进度、中间题干 + 插件、底部检查/继续与反馈浮层。
 * 引擎只认识「步骤」，不认识任何具体题型；题型徽标来自 Step.kind。
 */
@Composable
fun LessonScreen(
    session: LessonSession,
    catalog: StepCatalog,
    host: StepHost,
    onClose: () -> Unit,
    onFinished: (LessonState) -> Unit,
) {
    val state by session.state.collectAsState()
    if (state.finished) {
        onFinished(state)
        return
    }
    val t = LocalTokens.current
    val s = LocalStrings.current
    val tone = feedbackTone(state.result)
    val feedbackVisible = state.phase == StepPhase.Checked && state.answerable && tone != null
    val progressOffset = LocalLessonProgressOffset.current
    // 点选即交：作答由空变成非空后自动判分，答题人不用再点「检查」。
    // 换题、改选项都会取消上一次等待；MotionLevel.Off 时不等待，直接判分。
    val playable = state.resolution as? Resolution.Playable
    val response = state.response
    val selectToSubmitMs = selectToSubmitDelayMs(playable?.plugin, session.mode, state.phase, LocalMotion.current)
    LaunchedEffect(state.index, response, selectToSubmitMs) {
        val waitMs = selectToSubmitMs ?: return@LaunchedEffect
        if (response == null) return@LaunchedEffect
        if (waitMs > 0) delay(waitMs)
        session.check()
    }
    // 关闭按钮和系统返回都先弹退出确认；面板打开时返回键先收起面板。
    var showExit by remember { mutableStateOf(false) }
    InterceptBack { showExit = !showExit }
    // 点字查词：整页共用一个控制器，面板挂在根部（遮罩盖住整页）；换题时关闭
    val lookup = rememberLookupController()
    LaunchedEffect(state.index) { lookup.dismiss() }
    CompositionLocalProvider(LocalLookupController provides lookup) {
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(state, progressOffset, onClose = { showExit = true })
            // 每一步换一个 key：插件内部的 remember 状态不会带到下一题
            key(state.index) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StepHeader(state)
                    when (val r = state.resolution) {
                        is Resolution.Playable -> {
                            StemColumn(r.step.stem, catalog, host)
                            RenderStep(r, state.response, state.phase, state.result, host)
                        }
                        is Resolution.Unsupported -> FallbackStepCard(FallbackPolicy.forResolution(r, session.mode), onSkip = session::next)
                    }
                    val skip = state.step.skippable
                    if (skip != null && state.phase == StepPhase.Answering) {
                        GhostButton(s[skipLabelKey(skip)].uppercase(), onClick = { session.skipCategory(skip) },
                            modifier = Modifier.align(Alignment.CenterHorizontally), color = t.colors.muted)
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
            BottomBar(state, session)
        }
        if (feedbackVisible) {
            FeedbackPanel(
                state = state,
                host = host,
                xpGain = state.xpGain,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = FeedbackBottomInset)
                    .slideUpIn(visible = true),
            )
        }
        LookupPanelHost(lookup, host)
        if (showExit) {
            ExitSheet(
                onStay = { showExit = false },
                onSaveAndExit = {
                    showExit = false
                    onClose()
                },
            )
        }
    }
    }
}

@Composable
private fun TopBar(state: LessonState, progressOffset: Int, onClose: () -> Unit) {
    val t = LocalTokens.current
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(EIcons.X, LocalStrings.current["lesson.close"], onClick = onClose)
        LinearBar(lessonProgress(state, progressOffset), Modifier.weight(1f).padding(horizontal = 8.dp))
        if (state.combo >= 3) EText(LocalStrings.current.format("lesson.combo", state.combo), style = TextStyles.Micro, color = t.colors.flame)
    }
}

@Composable
private fun StepHeader(state: LessonState) {
    val kind = state.step.kind
    if (kind != null) KindBadge(LocalStrings.current["lesson.kind.$kind"], icon = kindIcon(kind))
    val instruction = state.step.instruction
    if (instruction != null) EText(instruction[LocalStrings.current.lang], style = TextStyles.Question)
}

/** 「现在不方便听 / 说」按钮的文案键；数据里用 listening / speaking，也兼容简写。 */
private fun skipLabelKey(category: String): String = when (category) {
    "listen", "listening" -> "lesson.skip_listening"
    "speak", "speaking" -> "lesson.skip_speaking"
    else -> "lesson.skip_$category"
}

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

/** 浮层底边留出底部按钮的高度（52dp 按钮 + 4dp 厚度 + 上下间距）。 */
private val FeedbackBottomInset = 92.dp

@Composable
private fun BottomBar(state: LessonState, session: LessonSession) {
    val s = LocalStrings.current
    val t = LocalTokens.current
    val checked = state.phase == StepPhase.Checked || !state.answerable
    val tone = when ((state.result as? ScoreResult.Graded)?.correct) {
        true -> ButtonTone.Ok
        false -> ButtonTone.Bad
        null -> ButtonTone.Brand
    }
    // 点选即交的题：选完由引擎自动判分，等待期间不显示「检查」按钮；还没有作答时保留禁用的按钮（原型同款）。
    val autoSubmitting = state.response != null && selectToSubmitDelayMs(
        (state.resolution as? Resolution.Playable)?.plugin,
        session.mode,
        state.phase,
        LocalMotion.current,
    ) != null
    Box(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp)) {
        when {
            checked -> PrimaryButton(s[if (tone == ButtonTone.Bad) "ds.got_it" else "ds.continue"], onClick = session::next, tone = tone)
            autoSubmitting -> Spacer(Modifier.height(t.buttonHeight + t.buttonDepth))
            else -> PrimaryButton(s["ds.check"], onClick = session::check, enabled = state.canCheck)
        }
    }
}
