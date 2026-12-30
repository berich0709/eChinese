package com.echinese.feature.exam.run

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.ExamButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.play.Step
import com.echinese.core.model.play.Group
import com.echinese.core.model.play.Paper
import com.echinese.core.model.ext.Position
import com.echinese.core.model.ext.TimerState
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.Recorder
import com.echinese.engine.exam.api.ExamSession
import com.echinese.engine.exam.api.ExamState
import com.echinese.engine.exam.runtime.ExamHost
import com.echinese.engine.step.api.RenderStep
import com.echinese.engine.step.api.Resolution
import com.echinese.engine.step.api.StemColumn
import com.echinese.engine.step.api.StepCatalog
import com.echinese.engine.step.api.StepMode
import com.echinese.engine.step.api.StepPhase
import com.echinese.engine.step.fallback.FallbackPolicy
import com.echinese.engine.step.fallback.FallbackStepCard
import com.echinese.engine.step.kit.LocalOptionStyle
import com.echinese.engine.step.kit.OptionStyle

private const val DISABLED_BUTTON_ALPHA = 0.4f

/**
 * 考试作答页（原型 #s-exam-run）：浅色头部 + 计时 / 分部标签 + 题组材料 + 插件作答 + 底部翻页。
 * 页面只读 [ExamSession.state]，作答通过插件写入 [ExamSession]，翻页直接调用引擎方法；
 * 交本部分 / 交卷只向宿主发请求（由宿主弹确认），计时循环也由宿主（[PaperEntry]）驱动，本屏保持纯渲染。
 */
@Composable
internal fun ExamRunScreen(
    session: ExamSession,
    catalog: StepCatalog,
    audio: AudioPlayer,
    recorder: Recorder,
    onClose: () -> Unit,
    onOpenSheet: () -> Unit,
    onFinished: () -> Unit,
    onSubmitSection: () -> Unit = {},
    onSubmit: () -> Unit = {},
) {
    val state by session.state.collectAsState()
    val t = LocalTokens.current
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    val motion = LocalMotion.current
    val paper = session.paper
    LaunchedEffect(state.finished) { if (state.finished) onFinished() }

    CompositionLocalProvider(LocalOptionStyle provides OptionStyle.Exam) {
        Column(Modifier.fillMaxSize().background(t.colors.bg).imePadding()) {
            ExamRunHeader(
                paper = paper,
                state = state,
                lang = s.lang,
                onClose = onClose,
                onPause = { session.pause() },
                onResume = { session.resume() },
                onSection = { index ->
                    val target = firstPositionOfSection(paper, index)
                    if (target != null) session.go(target)
                },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val position = state.position
                val item = session.item(position)
                val group = session.group(position)
                val host = remember(session, item.id, catalog, explainLang, motion, audio, recorder) {
                    ExamHost(session, item.id, catalog, explainLang, motion, audio, recorder)
                }
                key(position) {
                    ExamRunBody(
                        paper = paper,
                        position = position,
                        item = item,
                        group = group,
                        response = state.responses[item.id],
                        resolution = session.resolve(position),
                        host = host,
                        catalog = catalog,
                        session = session,
                        practice = state.practice,
                        flagged = item.id in state.flagged,
                        onToggleFlag = { session.toggleFlag(item.id) },
                    )
                }
                if (state.timer.paused) ExamPausedOverlay(onResume = { session.resume() })
            }
            ExamRunFooter(
                paper = paper,
                state = state,
                sectionSubmit = session.sectionSubmit,
                onPrev = { session.prev() },
                onOpenSheet = onOpenSheet,
                onAction = {
                    when (footerAction(paper, state.position, session.sectionSubmit)) {
                        ExamFooterAction.Next -> session.next()
                        ExamFooterAction.SubmitSection -> onSubmitSection()
                        ExamFooterAction.Submit -> onSubmit()
                    }
                },
            )
        }
    }
}

@Composable
private fun ExamRunHeader(
    paper: Paper,
    state: ExamState,
    lang: LangCode,
    onClose: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSection: (Int) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val timer = state.timer
    Column(Modifier.fillMaxWidth().background(t.colors.card)) {
        ExamIdentityBar()
        Column(
            Modifier
                .statusBarsPadding()
                .padding(start = t.spacing.xs, end = t.spacing.page, bottom = t.spacing.md),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(EIcons.X, s["exam.run.close"], onClose, tint = t.colors.ink)
                EText(
                    text = paperHeading(paper, lang),
                    modifier = Modifier.weight(1f).padding(horizontal = t.spacing.sm),
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                // 练习模式可暂停；正式模式不显示暂停按钮（计时不停）。
                if (state.practice && hasCountdown(timer)) {
                    ExamPauseChip(
                        paused = timer.paused,
                        onPause = onPause,
                        onResume = onResume,
                    )
                }
                if (hasCountdown(timer)) ExamTimerPill(timer.remaining)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = t.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                paper.sections.forEachIndexed { index, section ->
                    val current = index == state.position.section
                    val submitted = index in state.submittedSections
                    val future = index > state.position.section
                    val enabled = !current && !submitted && !future
                    ExamSectionTab(
                        label = sectionTabLabel(section.title, lang),
                        current = current,
                        enabled = enabled,
                        onClick = { onSection(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
    }
}

@Composable
private fun ExamSectionTab(
    label: String,
    current: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.sm)
    val textColor = when {
        current -> t.colors.exam2
        enabled -> t.colors.ink2
        else -> t.colors.muted
    }
    Box(
        modifier
            .clip(shape)
            .then(if (current) Modifier.background(t.colors.examSoft, shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = t.spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        EText(label, style = TextStyles.Micro, color = textColor, align = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun ExamRunBody(
    paper: Paper,
    position: Position,
    item: Step,
    group: Group,
    response: Any?,
    resolution: Resolution,
    host: ExamHost,
    catalog: StepCatalog,
    session: ExamSession,
    practice: Boolean,
    flagged: Boolean,
    onToggleFlag: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val explainLang = LocalExplainLang.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.page, vertical = t.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EText(
                text = s.format("exam.run.part", partNumber(position)),
                modifier = Modifier.weight(1f),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
            EText(
                text = s.format(
                    "exam.run.question_no",
                    sectionQuestionNumber(paper, position),
                    sectionItemCount(paper, position.section),
                ),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
            Row(
                Modifier
                    .clip(RoundedCornerShape(t.radii.sm))
                    .background(if (flagged) t.colors.goldSoft else t.colors.card)
                    .border(1.dp, if (flagged) t.colors.gold else t.colors.line, RoundedCornerShape(t.radii.sm))
                    .clickable(onClick = onToggleFlag)
                    .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EIcon(
                    icon = EIcons.Flag,
                    tint = if (flagged) t.colors.goldDark else t.colors.muted,
                    size = 14.dp,
                )
                EText(
                    text = s["exam.sheet.flag"],
                    style = TextStyles.Micro,
                    color = if (flagged) t.colors.goldDark else t.colors.muted,
                    maxLines = 1,
                )
            }
        }
        ExamMaterial(group, catalog, host, session)
        EText(
            text = questionLabel(
                sectionQuestionNumber(paper, position),
                item.instruction?.get(s.lang),
            ),
            style = TextStyles.H2,
            color = t.colors.ink,
        )
        ItemStem(item, group, catalog, host, session)
        when (resolution) {
            is Resolution.Playable -> RenderStep(
                playable = resolution,
                response = response,
                phase = StepPhase.Answering,
                result = null,
                host = host,
            )

            is Resolution.Unsupported -> FallbackStepCard(
                outcome = FallbackPolicy.forResolution(resolution, StepMode.Exam),
                onSkip = {},
            )
        }
        // 练习模式：交卷前可以展开本题解析当提示；正式模式不渲染。
        if (practice) ExamHintToggle(item.explanation?.get(explainLang))
    }
}

@Composable
private fun ExamMaterial(
    group: Group,
    catalog: StepCatalog,
    host: ExamHost,
    session: ExamSession,
) {
    val blocks = materialWithoutAudio(group)
    if (blocks.isNotEmpty()) StemColumn(blocks, catalog, host)
    materialAudio(group).forEach { block ->
        ExamAudioBar(block = block, groupId = group.id, session = session, host = host)
    }
}

@Composable
private fun ExamRunFooter(
    paper: Paper,
    state: ExamState,
    sectionSubmit: Boolean,
    onPrev: () -> Unit,
    onOpenSheet: () -> Unit,
    onAction: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val position = state.position
    val action = remember(paper, position, sectionSubmit) { footerAction(paper, position, sectionSubmit) }
    val prevEnabled = remember(paper, position) { previousEnabled(paper, position) }
    Column(Modifier.fillMaxWidth().background(t.colors.card)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(t.colors.line))
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = t.spacing.md, vertical = t.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).alpha(if (prevEnabled) 1f else DISABLED_BUTTON_ALPHA)) {
                ExamButton(
                    text = s["exam.run.prev"],
                    onClick = { if (prevEnabled) onPrev() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            ExamButton(
                text = s.format("exam.run.answered", state.responses.size, totalItemCount(paper)),
                onClick = onOpenSheet,
                modifier = Modifier.weight(1f),
            )
            ExamButton(
                text = s[footerLabelKey(action)],
                onClick = onAction,
                modifier = Modifier.weight(1f),
                primary = true,
                trailingIcon = EIcons.ChevR,
            )
        }
    }
}
