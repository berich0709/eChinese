package com.echinese.engine.lesson.ui.done

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.NextCard
import com.echinese.core.designsystem.components.seal.Seal
import com.echinese.core.designsystem.components.seal.SealShape
import com.echinese.core.designsystem.components.seal.SealTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiSlots
import com.echinese.core.platform.api.Sfx
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.step.kit.LocalFeedbackCues

/**
 * 课时完成页（产品设计 v1，sop/19 第 04 节第 3 张图）：翠绿方章「课成」代替庆祝动画，
 * 课名 + 用时 · 正确率、「这节课学会了」（新考点标签 + 语法一句）、AI 小结入口、下一课卡与两个按钮。
 *
 * 纯界面：连续天数、游客状态、学到什么、下一课都由宿主传入，本页不读仓库；AI 小结只放插槽。
 * 旧版的奖杯 / 星级 / XP / 学到的词 / 预计分数卡 / 错题重做卡已按新设计下线；对应参数保留只为不破坏
 * 已有调用方（复习完成页仍按 [subtitle] 显示自己的标题）。
 *
 * 页面整体是 LazyColumn：完成页内容随页面滚动，低端机不会一次渲染整页。
 */
@Composable
fun LessonDoneScreen(
    state: LessonState,
    streakDays: Int,
    isGuest: Boolean,
    motion: MotionLevel,
    onRetryWrong: (() -> Unit)? = null,
    onContinue: () -> Unit,
    onSignUp: () -> Unit,
    /** 副标题（复习页的「今日复习」等）；有 [lessonTitle] 时只作为兜底标题。 */
    subtitle: String? = null,
    /** 旧版「本课学到的词」；新设计不再显示，参数保留给已有调用方。 */
    learnedWords: List<LearnedWord> = emptyList(),
    /** 下一课存在时主按钮「继续下一课」；为空时只有「今天先到这里」。 */
    onNext: (() -> Unit)? = null,
    /** 旧版点词发音；新设计不再显示词表，参数保留给已有调用方。 */
    onPlayWord: ((LearnedWord) -> Unit)? = null,
    /** 旧版预计分数卡；新设计不再显示，参数保留给已有调用方。 */
    scoreFrom: Int? = null,
    /** 旧版本课完成后的预计分数；新设计不再显示，参数保留给已有调用方。 */
    scoreTo: Int? = null,
    /** 本课新考点里已经掌握的（「这节课学会了」）。 */
    learnedPoints: List<LearnedPoint> = emptyList(),
    /** 旧版「再练一遍本课」；新设计不再显示，参数保留给已有调用方。 */
    onRetryLesson: (() -> Unit)? = null,
    /** 课在课程大纲里的序号；与 [lessonTitle] 一起组成「第 5 课　点菜」。 */
    lessonOrder: Int = 0,
    /** 课的本地化标题；为空时退回 [subtitle]。 */
    lessonTitle: String = "",
    /** 下一课卡的数据；为空时不显示这张卡。 */
    nextLesson: DoneNextLesson? = null,
    /**
     * 「学会了」下方的额外区块（答题纸）：宿主提供，引擎不关心内容。
     * 网格和底部面板由宿主实现，面板要放在本页之外，避免被 LazyColumn 裁掉。
     */
    answerSheet: (@Composable () -> Unit)? = null,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val cues = LocalFeedbackCues.current
    LaunchedEffect(state.lessonId) {
        if (cues.soundOn) cues.play(Sfx.Complete, null)
    }
    val minutes = durationMinutes(state.finishedAtMs - state.startedAtMs)
    val accuracy = accuracyPercent(state.correct, state.answered)
    val headline = if (lessonOrder > 0 && lessonTitle.isNotBlank()) {
        s.format("lesson.done.lesson_title", lessonOrder, lessonTitle)
    } else {
        subtitle.orEmpty()
    }
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xl,
                bottom = t.spacing.xxl,
            ),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            item(key = "hero") {
                DoneHero(headline = headline, meta = doneMeta(minutes, accuracy, s))
            }
            if (learnedPoints.isNotEmpty()) {
                item(key = "learned") { LearnedCard(learnedPoints) }
            }
            answerSheet?.let { sheet ->
                item(key = "answer_sheet") { sheet() }
            }
            item(key = "ai") {
                // AI 小结位（sop/19 第 08 节）：页面只放插槽，总开关 / 展开 / 取数都在 shell 的宿主里。
                AiSlot(
                    slot = AiSlots.SESSION_COMPLETE,
                    payload = remember(state, minutes, accuracy, lessonOrder, lessonTitle) {
                        doneAiPayload(state, minutes, accuracy, lessonOrder, lessonTitle)
                    },
                    title = s["lesson.done.ai_title"],
                )
            }
            nextLesson?.let { next ->
                item(key = "next") {
                    NextCard(
                        kicker = nextKicker(next, s),
                        title = nextTitle(next, s),
                        subtitle = next.subtitle,
                    )
                }
            }
        }
        DoneBottom(
            isGuest = isGuest,
            onNext = onNext,
            onContinue = onContinue,
            onSignUp = onSignUp,
            onRetryLesson = onRetryLesson,
        )
    }
}

/** 印章 + 课名 + 用时 · 正确率。 */
@Composable
private fun DoneHero(headline: String, meta: String) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        Seal(
            text = s["lesson.done.seal"],
            shape = SealShape.Square,
            tone = SealTone.Pass,
            modifier = Modifier.padding(top = t.spacing.xs),
        )
        if (headline.isNotBlank()) {
            EText(
                text = headline,
                style = TextStyles.SerifTitle,
                color = t.colors.ink,
                align = TextAlign.Center,
                maxLines = 2,
            )
        }
        EText(
            text = meta,
            style = TextStyles.Small,
            color = t.colors.muted,
            align = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** 「用时 14 分钟 · 正确率 86%」；没作答时只显示用时。 */
internal fun doneMeta(minutes: Int, accuracy: Int?, strings: Strings): String =
    if (accuracy == null) {
        strings.format("lesson.done.meta_time", minutes.coerceAtLeast(0))
    } else {
        strings.format("lesson.done.meta", minutes.coerceAtLeast(0), accuracy)
    }

/** 下一课眉标「下一课 · 12 分钟」；没有预计时长时只显示「下一课」。 */
private fun nextKicker(
    next: DoneNextLesson,
    strings: Strings,
): String = if (next.minutes > 0) {
    strings.format("lesson.done.next_kicker", next.minutes)
} else {
    strings["lesson.done.next_kicker_plain"]
}

/** 下一课标题「第 6 课　付钱」；没有序号时只显示课名。 */
private fun nextTitle(
    next: DoneNextLesson,
    strings: Strings,
): String = if (next.order > 0 && next.title.isNotBlank()) {
    strings.format("lesson.done.lesson_title", next.order, next.title)
} else {
    next.title.ifBlank { next.subtitle }
}
