package com.echinese.feature.learn.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import com.echinese.core.designsystem.components.button.IconButton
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
import com.echinese.core.model.play.MediaRef
import com.echinese.feature.learn.lesson.CourseLoadingReveal

/**
 * 单元要点页（[com.echinese.core.model.route.Route.UnitRoute]）：纸墨样式的单页要点。
 *
 * 结构照 sop/21 第 01 节：单元能力句 → 关键句（拼音、印尼语 / 讲解语言、发音）→ 语法 → 生词。
 * 每个考点旁有收藏星标（写回 repos.study 的收藏，和书房「收藏」同一份数据）；底部保留跳过测试入口。
 * 整页只读 [UnitGuideUiState]；播放、导航与收藏都在 [UnitGuideEntry]。
 */
@Composable
internal fun UnitGuideScreen(
    state: UnitGuideUiState,
    onBack: () -> Unit,
    onPlay: (MediaRef) -> Unit,
    onPoint: (String) -> Unit,
    onTestOut: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit = { _, _ -> },
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg).statusBarsPadding()) {
        CatalogTopBar(title = unitGuideTitle(s), backLabel = s["learn.catalog.back"], onBack = onBack)
        // 数据没回来时先画本地骨架（PF-1 ①）；超过 400ms 才叠加写字（PF-3 ⑤）。
        CourseLoadingReveal(
            loaded = state.loaded,
            modifier = Modifier.weight(1f),
            skeleton = { UnitGuideLoadingSkeleton(Modifier.fillMaxSize()) },
        ) {
            if (state.missing) {
                CatalogEmpty(s["learn.catalog.guide.missing"], Modifier.fillMaxSize())
            } else {
                UnitGuideList(state, Modifier.fillMaxSize(), onPlay, onPoint, onTestOut, onToggleFavorite)
            }
        }
    }
}

/** 顶栏标题：入口与页面同名「要点」（sop/21 第 01 节）。 */
internal fun unitGuideTitle(strings: Strings): String = strings["learn.catalog.guide.title"]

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
    onToggleFavorite: (String, Boolean) -> Unit,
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
        item(key = "header") { GuideHeader(state) }
        if (state.keySentences.isNotEmpty()) {
            item(key = "key_sentences_title") {
                CatalogSectionTitle(s["learn.catalog.guide.key_sentences"])
            }
            itemsIndexed(state.keySentences) { _, sentence -> GuideSentenceCard(sentence, onPlay) }
        }
        item(key = "points_title") { CatalogSectionTitle(s["learn.catalog.guide.points"]) }
        item(key = "points") {
            GuidePointsCard(state.groups, state.favoriteIds, onPoint, onToggleFavorite)
        }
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

/** 纸墨单元头：琥珀金竖线 + 单元序号 + 能力句（宋体）+ 话题；不再显示旧的「Makan / 吃饭」场景名。 */
@Composable
private fun GuideHeader(state: UnitGuideUiState) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val topics = topicsText(state.topics, s.lang)
    val title = state.unitTitle[s.lang]
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(t.spacing.lg),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(GuideRailWidth).fillMaxHeight().background(t.colors.gold))
            Column(Modifier.padding(start = t.spacing.md)) {
                if (state.unitOrder > 0) {
                    EText(
                        text = s.format("learn.catalog.guide.unit", state.unitOrder),
                        style = TextStyles.Micro,
                        color = t.colors.goldDark,
                        maxLines = 1,
                    )
                }
                if (title.isNotBlank()) {
                    EText(
                        text = title,
                        modifier = Modifier.padding(top = 2.dp),
                        style = TextStyles.SerifTitle,
                        color = t.colors.ink,
                        maxLines = 3,
                    )
                }
                if (topics.isNotBlank()) {
                    EText(
                        text = s.format("learn.catalog.guide.topic", topics),
                        modifier = Modifier.padding(top = t.spacing.xs),
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

/** 关键句卡：逐字拼音、汉字（宋体）、讲解语言翻译；有音频时整卡可点，点一下走平台播放器。 */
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
        radius = t.radii.md,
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
                EText(
                    text = sentence.text,
                    modifier = Modifier.padding(top = 2.dp),
                    style = TextStyles.HanziS,
                    color = t.colors.ink,
                )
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

/** 生词 / 语法卡：每组一个小标题，考点 chip 前是掌握度小圈，后面是收藏星标。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuidePointsCard(
    groups: List<GuidePointGroup>,
    favoriteIds: Set<String>,
    onPoint: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
) {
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
                        style = TextStyles.SerifSmall,
                        color = t.colors.ink,
                        maxLines = 1,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                    ) {
                        group.points.forEach { point ->
                            GuidePointChip(
                                point = point,
                                favorite = point.point.id in favoriteIds,
                                onPoint = onPoint,
                                onToggleFavorite = onToggleFavorite,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidePointChip(
    point: GuidePointUi,
    favorite: Boolean,
    onPoint: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
) {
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
        IconButton(
            icon = EIcons.Star,
            contentDescription = s[
                if (favorite) "learn.catalog.guide.favorited" else "learn.catalog.guide.favorite"
            ],
            onClick = { onToggleFavorite(point.point.id, !favorite) },
            tint = if (favorite) t.colors.gold else t.colors.muted,
        )
    }
}

private val GuideRailWidth = 3.dp
private val MasteryDotSize = 12.dp
private val MasteryDotStroke = 2.dp
