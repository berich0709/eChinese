package com.echinese.engine.lesson.ui.done

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.motion.MotionLevel
import com.echinese.core.designsystem.motion.popIn
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.completionCue
import com.echinese.engine.step.kit.LocalFeedbackCues

/**
 * 课时完成页（原型 #s-l-done）：奖杯、星级、XP / 正确率 / 用时、本课学到的词、连续天数。
 * 纯界面：连续天数、游客状态、学到的词、下一课与发音回调都由宿主传入，本页不读仓库。
 * [motion] 决定星星是否播放弹出动画；Off 时直接显示终态。
 *
 * 课时页在流程里自动重做错题（LP-02），因此不再传 [onRetryWrong]，完成页也没有「重做错题」卡；
 * 只有复习播放器（feature:practice 的复习页）还会传它，保留这个入口。
 *
 * 页面整体是 LazyColumn：学到的词最多 8 行，随页面一起滚动，低端机也不会一次渲染整页。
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
    /** 课时副标题（原型「在饭馆 · 点菜」），由宿主按单元与课时标题拼好传入。 */
    subtitle: String? = null,
    /** 本课学到的词；为空时不显示这一区块。 */
    learnedWords: List<LearnedWord> = emptyList(),
    /** 「下一课」；为空时主按钮仍是「继续」（回到学习路径）。 */
    onNext: (() -> Unit)? = null,
    /** 点词发音；为空时不显示发音图标。 */
    onPlayWord: ((LearnedWord) -> Unit)? = null,
    /** 本课开始前的预计分数；与 [scoreTo] 同时有值时才显示「预计分数」卡（P14）。 */
    scoreFrom: Int? = null,
    /** 本课完成后的预计分数；与 [scoreFrom] 同时有值时才显示。 */
    scoreTo: Int? = null,
    /** 本课新考点里已经掌握的（P14「学会的考点」）；为空时不显示这一区块。 */
    learnedPoints: List<LearnedPoint> = emptyList(),
    /** 「再练一遍本课」：小测正确率低于 60% 时由宿主传入；为空时次按钮维持原行为。 */
    onRetryLesson: (() -> Unit)? = null,
) {
    val t = LocalTokens.current
    val words = learnedWords.take(MAX_LEARNED_WORDS)
    val wrongCount = state.wrongStepIds.distinct().size
    // 课时完成反馈：进入完成页时播放一次 Complete + success（体感规范第 3 节）；开关由 App 根部提供。
    val cues = LocalFeedbackCues.current
    LaunchedEffect(Unit) {
        val cue = completionCue(cues.soundOn, cues.hapticsOn)
        cues.play(cue?.sfx, cue?.haptic)
    }
    // 页面拿到的档位优先于外层主题：Off 时星星不播放动画，直接显示。
    CompositionLocalProvider(LocalMotion provides motion) {
        Column(
            Modifier
                .fillMaxSize()
                .background(t.colors.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = t.spacing.page, end = t.spacing.page, bottom = t.spacing.xxl),
            ) {
                item { DoneHero(stars = state.stars, subtitle = subtitle) }
                item { StatsRow(state) }
                if (scoreFrom != null && scoreTo != null) {
                    item { EstimatedScoreCard(scoreFrom = scoreFrom, scoreTo = scoreTo) }
                }
                if (learnedPoints.isNotEmpty()) {
                    item { LearnedPointsCard(learnedPoints) }
                }
                if (words.isNotEmpty()) {
                    item {
                        LearnedWordsTitle(Modifier.padding(top = t.spacing.lg, bottom = t.spacing.xs))
                    }
                    itemsIndexed(words, key = { index, word -> "${word.hanzi}|${word.pinyin}|$index" }) { _, word ->
                        LearnedWordRow(
                            word = word,
                            onPlay = onPlayWord?.let { play -> { play(word) } },
                        )
                    }
                }
                item { Spacer(Modifier.height(t.spacing.lg)) }
                item { StreakCard(streakDays) }
                if (onRetryWrong != null && wrongCount > 0) {
                    item {
                        Spacer(Modifier.height(t.spacing.md))
                        RetryCard(wrongCount, onRetryWrong)
                    }
                }
            }
            DoneBottom(isGuest, onNext, onContinue, onSignUp, onRetryLesson)
        }
    }
}

/** 奖杯 + 星级 + 标题；原型里奖杯外还有一圈浅金色光晕和 7dp 的底部厚度。 */
@Composable
private fun DoneHero(stars: Int, subtitle: String?) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier.fillMaxWidth().padding(top = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(158.dp).background(t.colors.goldSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(130.dp)
                    .drawBehind {
                        drawCircle(
                            color = t.colors.goldDark,
                            radius = size.minDimension / 2f,
                            center = Offset(center.x, center.y + 7.dp.toPx()),
                        )
                    }
                    .background(t.colors.gold, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = rememberVectorPainter(EIcons.Trophy),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    colorFilter = ColorFilter.tint(t.colors.onBrand),
                )
            }
        }
        Row(
            Modifier.padding(top = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { index ->
                Image(
                    painter = rememberVectorPainter(EIcons.Star),
                    contentDescription = null,
                    modifier = Modifier
                        .size(42.dp)
                        .popIn(visible = true, index = index),
                    colorFilter = ColorFilter.tint(if (index < stars) t.colors.gold else t.colors.line),
                )
            }
        }
        Spacer(Modifier.height(t.spacing.sm))
        EText(
            text = s["lesson.done.title"],
            style = TextStyles.H1,
            color = t.colors.ink,
            align = TextAlign.Center,
        )
        if (subtitle != null) EText(subtitle, style = TextStyles.Body, color = t.colors.muted, align = TextAlign.Center)
    }
}
