package com.echinese.feature.practice.points

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.RingProgress
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.MediaRef

/**
 * P19 词条 / 字 / 语法点详情：顶栏收藏、所属课与等级、大字 / 句型 + 掌握度、释义 / 例句 / 搭配、
 * 字的笔顺 / 读写等级 / 部件、语法的讲解 / 印尼语对比 / 常错 / 例句、掌握度条与下次复习、所属课入口。
 *
 * 整页只读 [PointDetailUiState]；点击只回调，收藏、已熟悉与播放由 [PointEntry] 调仓库和平台音频。
 */
@Composable
internal fun PointDetailScreen(
    state: PointDetailUiState,
    onBack: () -> Unit,
    onFavorite: (Boolean) -> Unit,
    onFamiliar: (Boolean) -> Unit,
    onPlay: (MediaRef) -> Unit,
    onPoint: (String) -> Unit,
    onLesson: (String, String) -> Unit,
) {
    val t = LocalTokens.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        PointTopBar(
            favorite = state.favorite,
            // 加载中 / 找不到考点时不显示收藏按钮，避免对不存在的考点写入收藏。
            showFavorite = state.loaded && !state.missing,
            onBack = onBack,
            onFavorite = onFavorite,
        )
        when {
            !state.loaded -> Unit
            state.missing -> PointMissing(Modifier.weight(1f).fillMaxWidth())
            else -> PointBody(
                state = state,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                onFamiliar = onFamiliar,
                onPlay = onPlay,
                onPoint = onPoint,
                onLesson = onLesson,
            )
        }
    }
}

@Composable
private fun PointTopBar(
    favorite: Boolean,
    showFavorite: Boolean,
    onBack: () -> Unit,
    onFavorite: (Boolean) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = t.spacing.sm, end = t.spacing.sm, top = t.spacing.xs, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = s["practice.points.back"], onClick = onBack)
        Spacer(Modifier.weight(1f))
        if (showFavorite) {
            IconButton(
                icon = EIcons.Star,
                contentDescription = s[
                    if (favorite) "practice.points.detail.favorite_on" else "practice.points.detail.favorite_off",
                ],
                onClick = { onFavorite(!favorite) },
                tint = if (favorite) t.colors.gold else t.colors.muted,
            )
        }
    }
}

@Composable
private fun PointBody(
    state: PointDetailUiState,
    modifier: Modifier,
    onFamiliar: (Boolean) -> Unit,
    onPlay: (MediaRef) -> Unit,
    onPoint: (String) -> Unit,
    onLesson: (String, String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = LocalExplainLang.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item(key = "meta") { PointMetaRow(state, onFamiliar, onLesson) }
        item(key = "hero") { PointHero(state, onPlay) }
        if (state.word) {
            if (state.pos.isNotEmpty()) {
                item(key = "pos") { PointPosRow(state.pos) }
            }
            if (state.meaning[lang].isNotBlank()) {
                item(key = "meaning") { PointTextCard(s["practice.points.detail.meaning"], state.meaning) }
            }
            if (state.examples.isNotEmpty()) {
                item(key = "examples") { PointExamplesCard(state.examples, onPlay) }
            }
            if (state.collocations.isNotEmpty()) {
                item(key = "collocations") { PointCollocationsCard(state.collocations) }
            }
            if (state.chars.isNotEmpty()) {
                item(key = "chars") {
                    PointRelatedCard(s["practice.points.detail.chars"], state.chars, onPoint)
                }
            }
        }
        if (state.char) {
            if (state.strokes.isNotEmpty()) {
                item(key = "strokes") { PointStrokeOrderCard(state.strokes) }
            }
            if (state.readLevel != null || state.writeLevel != null) {
                item(key = "levels") { PointCharLevelCard(state) }
            }
            if (state.components.isNotEmpty()) {
                item(key = "components") {
                    PointRelatedCard(s["practice.points.detail.components"], state.components, onPoint)
                }
            }
        }
        if (state.grammar) {
            if (state.explain[lang].isNotBlank()) {
                item(key = "explain") { PointTextCard(s["practice.points.detail.explain"], state.explain) }
            }
            if (state.contrast[lang].isNotBlank()) {
                item(key = "contrast") { PointTextCard(s["practice.points.detail.contrast"], state.contrast) }
            }
            if (state.pitfalls.isNotEmpty()) {
                item(key = "pitfalls") { PointPitfallsCard(state.pitfalls) }
            }
            if (state.examples.isNotEmpty()) {
                item(key = "examples") { PointExamplesCard(state.examples, onPlay) }
            }
        }
        item(key = "review") { PointReviewCard(state) }
        if (state.lessonId != null && state.courseId.isNotEmpty()) {
            item(key = "lesson") { PointLessonCard(state, onLesson) }
        }
    }
}

/** 顶部的所属课 / 等级 / 已熟悉开关（原型 P19 第一行胶囊）。 */
@Composable
private fun PointMetaRow(
    state: PointDetailUiState,
    onFamiliar: (Boolean) -> Unit,
    onLesson: (String, String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lessonId = state.lessonId
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        if (lessonId != null && state.courseId.isNotEmpty()) {
            Chip(
                text = s.format("practice.points.lesson", state.lessonOrder),
                tone = ChipTone.Grey,
                onClick = { onLesson(state.courseId, lessonId) },
            )
        }
        Chip(text = s.format("practice.points.level", state.level), tone = ChipTone.Prem)
        Spacer(Modifier.weight(1f))
        Chip(
            text = s[
                if (state.familiar) "practice.points.detail.familiar_on" else "practice.points.detail.familiar_off",
            ],
            tone = if (state.familiar) ChipTone.Free else ChipTone.Grey,
            onClick = { onFamiliar(!state.familiar) },
        )
    }
}

/** 大字 / 句型 + 拼音 + 发音 + 掌握度小圈（原型 P19 的头图）。 */
@Composable
private fun PointHero(state: PointDetailUiState, onPlay: (MediaRef) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val lang = LocalExplainLang.current
    Row(
        Modifier.fillMaxWidth().padding(top = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        Column(Modifier.weight(1f)) {
            if (state.grammar) {
                val title = state.title[lang]
                if (title.isNotBlank()) {
                    EText(text = title, style = TextStyles.Pinyin, color = t.colors.brandInk, maxLines = 2)
                }
                EText(
                    text = state.pattern,
                    modifier = Modifier.padding(top = t.spacing.xs),
                    style = TextStyles.H1,
                    color = t.colors.ink,
                    maxLines = 3,
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    EText(text = state.pinyin, style = TextStyles.Pinyin, color = t.colors.brandInk, maxLines = 1)
                    val audio = state.audio
                    if (audio != null) {
                        IconButton(
                            icon = EIcons.Speaker,
                            contentDescription = s["practice.points.detail.play_audio"],
                            onClick = { onPlay(audio) },
                            tint = t.colors.brandInk,
                        )
                    }
                }
                EText(text = state.hanzi, style = TextStyles.HanziXL, color = t.colors.ink, maxLines = 1)
            }
        }
        RingProgress(
            progress = state.mastery.toFloat(),
            size = HeroRingSize,
            strokeWidth = HeroRingStroke,
            color = t.colors.gold,
        ) {
            EText(
                text = s.format("practice.points.percent", state.percent),
                style = TextStyles.Micro,
                color = t.colors.ink,
                maxLines = 1,
            )
        }
    }
}

/** 找不到考点：一句提示，不显示假内容。 */
@Composable
private fun PointMissing(modifier: Modifier) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Box(modifier, contentAlignment = Alignment.Center) {
        EText(
            text = s["practice.points.detail.missing"],
            modifier = Modifier.padding(horizontal = t.spacing.page),
            style = TextStyles.Body,
            color = t.colors.muted,
        )
    }
}

/** 头图的掌握度小圈（原型 .ring 44dp；词条页放大到 48dp 与大字对齐）。 */
private val HeroRingSize = 48.dp
private val HeroRingStroke = 5.dp
