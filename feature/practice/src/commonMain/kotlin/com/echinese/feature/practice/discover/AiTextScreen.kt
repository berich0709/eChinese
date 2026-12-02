package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.DictionaryRepository
import com.echinese.core.data.api.NoLookup
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ai.AiText
import androidx.compose.foundation.layout.ExperimentalLayoutApi

/**
 * AI 课文页（docs/sop/19 第 06 节第 3 张图）：标题、AI / HSK / 学过的词 / 新词标签、宋体正文
 * （新词金线，点句子显示拼音和翻译）、朗读全文 / 逐句跟读 / 显示拼音、读后练习与「换一篇」。
 *
 * 整页只读 [AiTextUiState]；返回、换一篇、朗读、展开句子、开始做题都只回调。
 * 正文用 designsystem 的 EText(AnnotatedString) 画新词金线；样式仍全部来自 TextStyles 与 LocalTokens。
 */
@Composable
internal fun AiTextScreen(
    state: AiTextUiState,
    onBack: () -> Unit,
    onSwap: () -> Unit,
    onUseFeatured: () -> Unit,
    onStartQuiz: () -> Unit,
    onTogglePinyin: () -> Unit,
    onToggleFollow: () -> Unit,
    onPlayAll: () -> Unit,
    onSentenceClick: (Int) -> Unit,
    onSelectAnswer: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onBackToReading: () -> Unit,
    dictionary: DictionaryRepository = NoLookup,
    onFavorite: suspend (String) -> Unit = {},
) {
    val t = LocalTokens.current
    val lookup = rememberLongPressLookup(dictionary, onFavorite)
    Box(Modifier.fillMaxSize()) {
    Column(
        Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
    ) {
        AiTextTopBar(state = state, onBack = onBack, onSwap = onSwap)
        when {
            !state.loaded -> LoadingBody(modifier = Modifier.weight(1f))
            state.text == null -> EmptyBody(
                state = state,
                onUseFeatured = onUseFeatured,
                modifier = Modifier.weight(1f),
            )

            state.stage == AiTextStage.Quiz -> AiTextQuizBody(
                state = state,
                text = state.text,
                onSelectAnswer = onSelectAnswer,
                onNextQuestion = onNextQuestion,
                modifier = Modifier.weight(1f),
            )

            state.stage == AiTextStage.Result -> ResultBody(
                state = state,
                text = state.text,
                onSwap = onSwap,
                onBackToReading = onBackToReading,
                modifier = Modifier.weight(1f),
            )

            else -> ReadingBody(
                state = state,
                text = state.text,
                onStartQuiz = onStartQuiz,
                onTogglePinyin = onTogglePinyin,
                onToggleFollow = onToggleFollow,
                onPlayAll = onPlayAll,
                onSentenceClick = onSentenceClick,
                onSwap = onSwap,
                lookup = lookup,
                modifier = Modifier.weight(1f),
            )
        }
    }
    LongPressLookupPanel(lookup)
    }
}

/** 顶栏：返回 + 页面名 + 换一篇（生成中时换成一句静态提示）。 */
@Composable
private fun AiTextTopBar(state: AiTextUiState, onBack: () -> Unit, onSwap: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = s["discover.chat.back"], onClick = onBack)
        EText(
            text = if (state.stage == AiTextStage.Reading) {
                s["discover.title"]
            } else {
                s["discover.text.quiz.title"]
            },
            modifier = Modifier.weight(1f),
            style = TextStyles.SerifTitle,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (state.generating) {
            EText(
                text = s["discover.text.loading"],
                style = TextStyles.Micro,
                color = t.colors.ai,
                maxLines = 1,
            )
        } else if (state.stage == AiTextStage.Reading && state.text != null) {
            GhostButton(
                text = s["discover.text.swap"],
                onClick = onSwap,
                color = t.colors.ai,
            )
        }
    }
}

/** 课文主体：标题与标签、正文、朗读控制、读后题入口；底部固定「开始做题」。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingBody(
    state: AiTextUiState,
    text: AiText,
    onStartQuiz: () -> Unit,
    onTogglePinyin: () -> Unit,
    onToggleFollow: () -> Unit,
    onPlayAll: () -> Unit,
    onSentenceClick: (Int) -> Unit,
    onSwap: () -> Unit,
    lookup: LongPressLookupState,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = t.spacing.page,
                end = t.spacing.page,
                top = t.spacing.xs,
                bottom = t.spacing.md,
            ),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            item(key = "head") { Head(state = state, text = text) }
            item(key = "passage") {
                AiTextPassage(
                    state = state,
                    text = text,
                    onSentenceClick = onSentenceClick,
                    lookup = lookup,
                )
            }
            item(key = "controls") {
                Controls(
                    state = state,
                    onTogglePinyin = onTogglePinyin,
                    onToggleFollow = onToggleFollow,
                    onPlayAll = onPlayAll,
                )
            }
            if (text.questions.isNotEmpty()) {
                item(key = "quiz") { QuizPreview(text = text) }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        ) {
            if (text.questions.isNotEmpty()) {
                PrimaryButton(text = s["discover.text.start_quiz"], onClick = onStartQuiz)
            } else {
                PrimaryButton(text = s["discover.text.swap"], onClick = onSwap)
            }
        }
    }
}

/** 标题 + AI / 级别 / 学过的词 / 新词标签。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Head(state: AiTextUiState, text: AiText) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        AiTag(text = s["discover.text.ai_tag"])
        EText(
            text = text.title,
            style = TextStyles.SerifTitle.copy(fontSize = 22.sp, lineHeight = 30.sp),
            color = t.colors.ink,
            maxLines = 3,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            Chip(text = s.format("discover.level", state.level), tone = ChipTone.Grey)
            Chip(text = s.format("discover.text.known", text.knownWordCount), tone = ChipTone.Grey)
            Chip(text = s.format("discover.text.new_words", text.newWords.size), tone = ChipTone.Grey)
            if (state.fromFeatured) {
                Chip(text = s["discover.text.featured"], tone = ChipTone.Pend)
            }
        }
    }
}

/** AI 小标签：aiSoft 底 + ai 字，全 App 的 AI 长相。 */
@Composable
internal fun AiTag(text: String) {
    val t = LocalTokens.current
    Box(
        Modifier
            .clip(RoundedCornerShape(t.radii.xs))
            .background(t.colors.aiSoft)
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
    ) {
        EText(text = text, style = TextStyles.Micro, color = t.colors.ai, maxLines = 1)
    }
}

/** 朗读全文 / 逐句跟读 / 显示拼音；没有 TTS 时只保留拼音开关。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls(
    state: AiTextUiState,
    onTogglePinyin: () -> Unit,
    onToggleFollow: () -> Unit,
    onPlayAll: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            if (state.ttsAvailable) {
                SmallButton(
                    text = s[if (state.playingAll) "discover.text.stop" else "discover.text.read_all"],
                    onClick = onPlayAll,
                    primary = state.playingAll,
                )
                SmallButton(
                    text = s["discover.text.follow"],
                    onClick = onToggleFollow,
                    primary = state.followRead,
                )
            }
            SmallButton(
                text = s[if (state.showPinyin) "discover.text.pinyin_hide" else "discover.text.pinyin"],
                onClick = onTogglePinyin,
                primary = state.showPinyin,
            )
        }
        if (state.followRead && state.ttsAvailable) {
            EText(
                text = s["discover.text.follow_hint"],
                style = TextStyles.Small,
                color = t.colors.ai,
                maxLines = 1,
            )
        }
    }
}

/** 读后题入口：做完多少题 + 题目预览。 */
@Composable
private fun QuizPreview(text: AiText) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.md,
        padding = PaddingValues(t.spacing.md),
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
            EText(
                text = s.format("discover.text.quiz_kicker", text.questions.size),
                style = TextStyles.Micro,
                color = t.colors.muted,
                maxLines = 1,
            )
            EText(
                text = text.questions.joinToString(separator = "  ") { it.prompt },
                style = TextStyles.SerifSmall,
                color = t.colors.ink,
                maxLines = 2,
            )
        }
    }
}
