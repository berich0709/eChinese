package com.echinese.engine.lesson.ui

import androidx.compose.foundation.layout.offset
import androidx.compose.ui.zIndex
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.ai.AiSlotSheetHost
import com.echinese.core.designsystem.components.ai.LocalAiSlotSheet
import com.echinese.core.designsystem.components.ai.rememberAiSlotSheetController
import com.echinese.core.designsystem.components.basic.KindBadge
import com.echinese.core.designsystem.components.button.ButtonTone
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionSpec
import com.echinese.core.designsystem.motion.StepSwapMotion
import com.echinese.core.designsystem.slot.InterceptBack
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.Step
import com.echinese.core.model.score.ScoreResult
import com.echinese.engine.lesson.LessonSession
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.orderSections
import com.echinese.engine.lesson.resultCue
import com.echinese.engine.lesson.ui.exit.ExitSheet
import com.echinese.engine.step.api.RenderStep
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StemColumn
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.fallback.FallbackPolicy
import com.echinese.engine.step.kit.LocalFeedbackCues
import com.echinese.engine.step.stem.LocalAutoplayAudio
import com.echinese.engine.step.stem.LocalAutoplayAudioSetting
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
 * 换题时按 [StepSwapMotion] 播放左滑 / 右滑过渡；进度条和连对标签的动效见 [LessonProgressBar] 与 [ComboLabel]。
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
    if (state.empty) {
        // P1-16：空步骤会话不渲染题目，显示「本课暂无可学内容」，返回交给宿主。
        LessonEmptyScreen(onBack = onClose)
        return
    }
    if (state.finished) {
        // P2：完成回调延后到组合生效之后（LaunchedEffect），不在组合期直接调用，
        // 避免导航 / 上报在组合过程中触发状态变更。
        LaunchedEffect(Unit) { onFinished(state) }
        return
    }
    val step = state.step ?: return
    // 判分反馈：每次进入「已检查」播放一次（答对 / 连对 / 答错，考试模式没有对错反馈）。
    val cues = LocalFeedbackCues.current
    LaunchedEffect(state.index, state.phase) {
        if (state.phase != StepPhase.Checked) return@LaunchedEffect
        val cue = resultCue(state.result, state.combo, session.mode, cues.soundOn, cues.hapticsOn)
        cues.play(cue?.sfx, cue?.haptic)
    }
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val tone = feedbackTone(state.result)
    val feedbackVisible = state.phase == StepPhase.Checked && state.answerable && tone != null
    val progressOffset = LocalLessonProgressOffset.current
    // 环节标签：只显示本课出现过的环节（会话的 sections，续播 / 重做时宿主传整课的）；
    // 今日计划、题组只给了当前环节时至少让它出现。v1 内容没有 section，整行不渲染。
    val sections = remember(session.sections, step.section) {
        orderSections(session.sections + listOfNotNull(step.section))
    }
    val chips = remember(sections, step.section) { sectionChips(sections, step.section) }
    val sectionLine = rememberSectionLine(
        session = session,
        sections = sections,
        current = step.section,
        index = state.index,
        phase = state.phase,
        // 续播和错题重做都不是从头按顺序进入环节，首帧不显示「环节 k / n」。
        resumed = state.progressBefore > 0 || state.retry || progressOffset > 0 || state.lessonId.endsWith(LessonRetrySuffix),
    )
    val level = LocalMotion.current
    val stepSwap = remember(level) { MotionSpec.of(level).stepSwap }
    // 点选即交：作答由空变成非空后自动判分，答题人不用再点「检查」。
    // 换题、改选项都会取消上一次等待；MotionLevel.Off 时不等待，直接判分。
    val playable = state.resolution as? Resolution.Playable
    val response = state.response
    val selectToSubmitMs = selectToSubmitDelayMs(playable?.plugin, session.mode, state.phase, level)
    LaunchedEffect(state.index, response, selectToSubmitMs) {
        val waitMs = selectToSubmitMs ?: return@LaunchedEffect
        if (response == null) return@LaunchedEffect
        if (waitMs > 0) delay(waitMs)
        session.check()
    }
    // 关闭按钮和系统返回都先弹退出确认；AI 插槽面板开着时，返回键先收起面板。
    var showExit by remember { mutableStateOf(false) }
    // 课文句子长按「解释这句」的底部面板：挂在页面根部，插件通过 CompositionLocal 打开。
    val aiSlotSheet = rememberAiSlotSheetController()
    InterceptBack { if (aiSlotSheet.request != null) aiSlotSheet.dismiss() else showExit = !showExit }
    // 点字查词：整页共用一个控制器，面板挂在根部（遮罩盖住整页）；换题时关闭
    val lookup = rememberLookupController()
    LaunchedEffect(state.index) { lookup.dismiss() }
    CompositionLocalProvider(
        LocalLookupController provides lookup,
        LocalAiSlotSheet provides aiSlotSheet,
        // P1-11 ②：只有真正的课时步骤才自动播放发音（完成时的静态快照不在这个作用域里）。
        LocalAutoplayAudio provides LocalAutoplayAudioSetting.current,
    ) {
    Box(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                state,
                progressOffset,
                comboOverlay = step.section == null,
                onClose = { showExit = true },
            )
            if (step.section != null) {
                LessonSectionStrip(chips)
                // 连对标签在环节标签行下面单独占一行（原型同款），不压住环节标签。
                Box(
                    Modifier.fillMaxWidth().height(ComboSlotHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    ComboLabel(state.combo)
                }
            }
            SectionStartLine(sectionLine, Modifier.padding(bottom = t.spacing.sm))
            // 题组共享材料固定在题目区上方：同组切题只换下方题目区，共享区按 group.id 保留同一个组合
            //（其中的音频、拼音开关状态不丢、不重播）；离开题组后换掉 / 收起。展开时最多占这块区域
            // 高度的 45%，内容超出就在共享区内滚动，下方的题目区始终可作答。
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val sharedMaxHeight = maxHeight * SharedMaxHeightFraction
                Column(Modifier.fillMaxSize()) {
                    step.group?.let { group ->
                        key(group.id) {
                            GroupSharedMaterial(
                                group = group,
                                catalog = catalog,
                                host = host,
                                modifier = Modifier.padding(
                                    start = t.spacing.page,
                                    end = t.spacing.page,
                                    bottom = t.spacing.md,
                                ),
                                maxExpandedHeight = sharedMaxHeight,
                            )
                        }
                    }
                    // 换题：旧题左滑淡出、新题右侧滑入。contentKey 用步骤序号：同一题的作答 / 判分 / 反馈
                    // 变化只重组当前内容，不播放换题过渡；换题时新旧两题各自保留自己的滚动位置和插件状态。
                    AnimatedContent(
                        targetState = state,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        transitionSpec = { stepSwapTransform(stepSwap) },
                        contentKey = { it.index },
                        label = "lesson.step",
                    ) { target ->
                        // 过渡期间旧题还在屏幕上：它不再是当前步骤，跳过按钮保持显示但不再响应点击。
                        StepBody(target, catalog, host, session, active = target.index == state.index)
                    }
                }
            }
            SkipPauseBanner(state.skippedCategories)
            BottomBar(state, session)
        }
        LessonFeedbackOverlay(
            state = state,
            visible = feedbackVisible,
            host = host,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = FeedbackBottomInset),
        )
        LookupPanelHost(lookup, host)
        AiSlotSheetHost(aiSlotSheet)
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

/** 连对标签浮在进度条下方的位置：不占布局高度（没有连对时页面顶部不留空白）。 */
private val ComboLabelOffset = 30.dp

/** 有环节标签行时，连对标签单独占的一行高度（原型顶部的 24px 空行）。 */
private val ComboSlotHeight = 24.dp

/** 题组共享材料展开时最多占题目区的比例（剩下的一段留给小题作答）。 */
private const val SharedMaxHeightFraction = 0.45f

@Composable
private fun TopBar(state: LessonState, progressOffset: Int, comboOverlay: Boolean, onClose: () -> Unit) {
    // zIndex：标签浮出顶栏，要画在题目区之上（只有没有环节标签行的 v1 内容才浮在这里）
    Box(Modifier.fillMaxWidth().zIndex(1f).padding(start = 8.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(EIcons.X, LocalStrings.current["lesson.close"], onClick = onClose)
            LessonProgressBar(lessonProgress(state, progressOffset), Modifier.weight(1f).padding(horizontal = 8.dp))
        }
        if (comboOverlay) {
            ComboLabel(state.combo, Modifier.align(Alignment.Center).offset(y = ComboLabelOffset))
        }
    }
}

/** 一道题的内容区：题型徽标、题干、作答插件、「现在不方便听/说」。换题时整块参与过渡。 */
@Composable
private fun StepBody(
    state: LessonState,
    catalog: StepCatalog,
    host: StepHost,
    session: LessonSession,
    active: Boolean,
) {
    val s = LocalStrings.current
    val t = LocalTokens.current
    val step = state.step ?: return
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        StepHeader(state, step)
        when (val r = state.resolution) {
            is Resolution.Playable -> {
                StemColumn(r.step.stem, catalog, host)
                RenderStep(r, state.response, state.phase, state.result, host)
            }
            is Resolution.Unsupported -> FallbackStepCard(FallbackPolicy.forResolution(r, session.mode), onSkip = session::next)
            null -> Unit
        }
        // 题目提示（CC-6）：学习 / 复习模式按需展开下一条；考试模式不显示。
        LessonHints(
            hints = step.hints,
            explainLang = host.explainLang,
            mode = session.mode,
            onHintUsed = session::hintUsed,
        )
        val skip = step.skippable
        if (skip != null && state.phase == StepPhase.Answering) {
            GhostButton(s[skipLabelKey(skip)].uppercase(), onClick = { if (active) session.skipCategory(skip) },
                modifier = Modifier.align(Alignment.CenterHorizontally), color = t.colors.muted)
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * 换题过渡（[StepSwapMotion]）：旧题向左滑出并淡出，新题从右侧滑入并淡入。
 * Reduced 档位 offsetFraction 为 0，只淡入淡出；Off 档位时长 0，直接到终态。
 */
private fun AnimatedContentTransitionScope<LessonState>.stepSwapTransform(motion: StepSwapMotion): ContentTransform {
    if (motion.durationMillis <= 0) return EnterTransition.None togetherWith ExitTransition.None
    val fade = tween<Float>(motion.durationMillis, easing = LinearOutSlowInEasing)
    if (motion.offsetFraction <= 0f) return fadeIn(fade) togetherWith fadeOut(fade)
    val offset = tween<IntOffset>(motion.durationMillis, easing = LinearOutSlowInEasing)
    return (slideInHorizontally(offset) { (it * motion.offsetFraction).toInt() } + fadeIn(fade)) togetherWith
        (slideOutHorizontally(offset) { -(it * motion.offsetFraction).toInt() } + fadeOut(fade))
}

@Composable
private fun StepHeader(state: LessonState, step: Step) {
    val t = LocalTokens.current
    val kind = step.kind
    val tag = stepSourceTag(step.tag, state.lessonId)
    // 题型徽标与来源标签同一行：复习（品牌浅色）/ 之前的错题（金色）。
    if (kind != null || tag != null) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (kind != null) KindBadge(LocalStrings.current["lesson.kind.$kind"], icon = kindIcon(kind))
            if (tag != null) SourceTag(tag)
        }
    }
    val instruction = step.instruction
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
            else -> PrimaryButton(
                checkButtonLabel(s, state.pendingCheckCount),
                onClick = session::check,
                enabled = state.canCheck,
            )
        }
    }
}
