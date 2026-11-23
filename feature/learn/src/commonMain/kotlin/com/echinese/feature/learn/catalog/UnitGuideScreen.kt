package com.echinese.feature.learn.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.RingProgress
import com.echinese.core.designsystem.components.button.LineButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.content.MediaRef

/**
 * P07 单元指南：单元标题 / 话题、关键句（逐字拼音 + 翻译 + 点读）、本单元考点（词 / 语法，带掌握小圈），
 * 有跳过测试时底部一个入口。整页只读 [UnitGuideUiState]；播放与导航都在 [UnitGuideEntry]。
 */
@Composable
internal fun UnitGuideScreen(
    state: UnitGuideUiState,
    onBack: () -> Unit,
    onPlay: (MediaRef) -> Unit,
    onPoint: (String) -> Unit,
    onTestOut: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        CatalogTopBar(title = unitGuideTitle(state, s), backLabel = s["learn.catalog.back"], onBack = onBack)
        when {
            !state.loaded -> Unit
            state.missing -> CatalogEmpty(s["learn.catalog.guide.missing"], Modifier.weight(1f))
            else -> UnitGuideList(state, Modifier.weight(1f), onPlay, onPoint, onTestOut)
        }
    }
}

/** 顶栏标题：第 x 单元 · 单元名（数据）；内容缺失时退到「单元指南」。 */
internal fun unitGuideTitle(state: UnitGuideUiState, strings: Strings): String {
    val title = state.unitTitle[strings.lang]
    if (title.isBlank()) return strings["learn.catalog.guide.title"]
    return if (state.unitOrder > 0) strings.format("learn.catalog.unit_title", state.unitOrder, title) else title
}

/** 话题行：多个话题用「·」连接，空标题跳过。 */
internal fun topicsText(topics: List<LocalizedText>, lang: LangCode): String =
    topics.map { it[lang] }.filter { it.isNotBlank() }.joinToString(" · ")

@Composable
private fun UnitGuideList(
    state: UnitGuideUiState,
    modifier: Modifier,
    onPlay: (MediaRef) -> Unit,
    onPoint: (String) -> Unit,
    onTestOut: (String) -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.sm,
            bottom = t.spacing.xxl,
        ),
        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        item(key = "header") { UnitHeader(state) }
        if (state.keySentences.isNotEmpty()) {
            item(key = "key_sentences_title") {
                CatalogSectionTitle(s["learn.catalog.guide.key_sentences"])
            }
            itemsIndexed(state.keySentences) { _, sentence -> GuideSentenceCard(sentence, onPlay) }
        }
        item(key = "points_title") { CatalogSectionTitle(s["learn.catalog.guide.points"]) }
        item(key = "points") { GuidePointsCard(state.groups, onPoint) }
        val paperId = state.testOutPaperId
        if (paperId != null) {
            item(key = "test_out") {
                LineButton(
                    text = s["learn.catalog.guide.test_out"],
                    onClick = { onTestOut(paperId) },
                )
            }
        }
    }
}

/** 单元序号 chip + 话题。 */
@Composable
private fun UnitHeader(state: UnitGuideUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val topics = topicsText(state.topics, s.lang)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (state.unitOrder > 0) {
            Chip(text = s.format("learn.catalog.guide.unit", state.unitOrder), tone = ChipTone.Brand)
        }
        if (topics.isNotBlank()) {
            EText(
                text = s.format("learn.catalog.guide.topic", topics),
                modifier = Modifier.weight(1f).padding(start = t.spacing.sm),
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 2,
            )
        }
    }
}

/** 关键句卡：逐字拼音、汉字、翻译；有音频时整卡可点，点一下走平台播放器。 */
@Composable
private fun GuideSentenceCard(sentence: GuideSentenceUi, onPlay: (MediaRef) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val translation = sentence.translation[LocalExplainLang.current]
    val audio = sentence.audio
    val click = audio?.let { ref: MediaRef -> { onPlay(ref) } }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = click,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.md),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            if (audio != null) {
                EIcon(
                    icon = EIcons.Speaker,
                    tint = t.colors.brand,
                    size = 18.dp,
                    contentDescription = s["learn.catalog.guide.play"],
                )
            }
            Column(Modifier.weight(1f)) {
                if (sentence.pinyin.isNotBlank()) {
                    EText(text = sentence.pinyin, style = TextStyles.Pinyin, color = t.colors.brandInk)
                }
                EText(text = sentence.text, style = TextStyles.HanziS, color = t.colors.ink)
                if (translation.isNotBlank()) {
                    EText(
                        text = translation,
                        modifier = Modifier.padding(top = 2.dp),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                    )
                }
            }
        }
    }
}

/** 本单元考点卡：词 / 语法两组，每个考点前一个小圈表示掌握度，点 chip 去词条。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuidePointsCard(groups: List<GuidePointGroup>, onPoint: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
            if (groups.isEmpty()) {
                EText(text = s["learn.catalog.guide.empty"], style = TextStyles.Small, color = t.colors.muted)
            }
            groups.forEach { group ->
                Column {
                    EText(
                        text = guideGroupTitle(group.kind, group.points.size, s),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 1,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                    ) {
                        group.points.forEach { point -> GuidePointChip(point, onPoint) }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidePointChip(point: GuidePointUi, onPoint: (String) -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        RingProgress(
            progress = point.mastery.toFloat(),
            size = MasteryDotSize,
            strokeWidth = MasteryDotStroke,
        )
        Chip(
            text = guidePointLabel(point.point, s.lang),
            tone = if (point.mastered) ChipTone.Brand else ChipTone.Grey,
            onClick = { onPoint(point.point.id) },
        )
    }
}

private val MasteryDotSize = 12.dp
private val MasteryDotStroke = 2.dp
