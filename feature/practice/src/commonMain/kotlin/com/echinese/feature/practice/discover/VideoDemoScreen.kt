package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.components.video.VideoController
import com.echinese.core.designsystem.components.video.VideoOverlayInfo
import com.echinese.core.designsystem.components.video.VideoPlayer
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs

/**
 * 视频 Demo 页（探索 → Demo），对齐 HTML 原型 design/video-demo：
 *
 * - 上：VideoPlayer（倍速、全屏都是它的）；画面上叠可点字幕——当前小句，词上标拼音，下面一行印尼语；
 * - 中：上一句 / 重播这句 / 单句循环 / 下一句；
 * - 下：「讲解这句话 / 总结 / 生词本」三个页签，讲解跟着当前句走；
 * - 点词：竖屏底部面板、全屏右侧栏打开查词卡；全屏时右上角三个按钮在右侧栏打开讲解 / 总结 / 生词本。
 *
 * 只读 [VideoDemoUiState]，操作都交给 [VideoDemoModel]。
 */
@Composable
internal fun VideoDemoScreen(
    state: VideoDemoUiState,
    model: VideoDemoModel,
    source: VideoSource,
    controller: VideoController?,
    onBack: () -> Unit,
) {
    val t = LocalTokens.current
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            DemoTopBar(state = state, model = model, onBack = onBack)
            VideoPlayer(
                source = source,
                modifier = Modifier.fillMaxWidth().testTag(VideoDemoTags.Player),
                controller = controller,
                overlay = { info -> DemoOverlay(info = info, state = state, model = model) },
            )
            DemoSentenceBar(state = state, model = model)
            DemoTabs(state = state, model = model)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                when (state.tab) {
                    DemoTab.Explain -> model.content.sentences.getOrNull(state.explainIndex)?.let { ExplainBody(it, model) }
                    DemoTab.Summary -> SummaryBody(model)
                    DemoTab.Words -> WordsBody(state, model)
                }
                SourceLine(model.content.source)
            }
        }
        BottomSheet(onDismiss = model::closePanel, visible = !state.fullscreen && state.panel == DemoPanel.Word) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                state.word?.let { model.content.dict[it] }?.let { WordBody(it, state, model) }
            }
        }
    }
}

internal object VideoDemoTags {
    const val Player = "video_demo.player"
    const val Subtitle = "video_demo.subtitle"
    const val Panel = "video_demo.panel"
}

@Composable
private fun DemoTopBar(state: VideoDemoUiState, model: VideoDemoModel, onBack: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = s["discover.chat.back"], onClick = onBack)
        EText(s["discover.demo.title"], modifier = Modifier.weight(1f), style = TextStyles.SerifTitle, color = t.colors.ink, maxLines = 1)
        SmallButton(text = s["discover.demo.pinyin"], onClick = model::togglePinyin, primary = state.pinyin)
        SmallButton(text = s["discover.demo.translation"], onClick = model::toggleTranslation, primary = state.translation)
    }
}

/** 画面上的叠加层：回报播放状态；可点字幕；全屏时的右上角按钮和右侧栏。 */
@Composable
private fun BoxScope.DemoOverlay(info: VideoOverlayInfo, state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    LaunchedEffect(info) { model.onOverlay(info) }
    val panelOpen = info.fullscreen && state.panel != DemoPanel.None
    model.content.sentences.getOrNull(state.sentence)?.let { sentence ->
        DemoSubtitle(
            sentence = sentence,
            clause = state.clause,
            state = state,
            model = model,
            large = info.fullscreen,
            modifier = Modifier
                .align(if (panelOpen) Alignment.BottomStart else Alignment.BottomCenter)
                .fillMaxWidth(if (panelOpen) 0.58f else 1f)
                .padding(bottom = info.bottomInset),
        )
    }
    if (!info.fullscreen) return
    if (info.controlsVisible || panelOpen) {
        Row(
            Modifier.align(Alignment.TopEnd).padding(t.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            SmallButton(s["discover.demo.explain"], onClick = { model.togglePanel(DemoPanel.Explain) }, primary = state.panel == DemoPanel.Explain)
            SmallButton(s["discover.demo.summary"], onClick = { model.togglePanel(DemoPanel.Summary) }, primary = state.panel == DemoPanel.Summary)
            SmallButton(s["discover.demo.words"], onClick = { model.togglePanel(DemoPanel.Words) }, primary = state.panel == DemoPanel.Words)
        }
    }
    if (panelOpen) {
        Column(
            Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.42f)
                .padding(top = 56.dp, end = t.spacing.sm, bottom = info.bottomInset + t.spacing.sm)
                .clip(RoundedCornerShape(t.radii.lg))
                .background(t.colors.card)
                .verticalScroll(rememberScrollState())
                .padding(t.spacing.md)
                .testTag(VideoDemoTags.Panel),
            verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f))
                SmallButton(s["discover.demo.close"], onClick = model::closePanel)
            }
            when (state.panel) {
                DemoPanel.Word -> state.word?.let { model.content.dict[it] }?.let { WordBody(it, state, model) }
                DemoPanel.Explain -> model.content.sentences.getOrNull(state.explainIndex)?.let { ExplainBody(it, model) }
                DemoPanel.Summary -> SummaryBody(model)
                DemoPanel.Words -> WordsBody(state, model)
                DemoPanel.None -> Unit
            }
        }
    }
}

/** 字幕：当前小句（词可点，上标拼音，重点词金色）+ 整句印尼语。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DemoSubtitle(
    sentence: DemoSentence,
    clause: Int,
    state: VideoDemoUiState,
    model: VideoDemoModel,
    large: Boolean,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val dict = model.content.dict
    Column(
        modifier
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs)
            .clip(RoundedCornerShape(t.radii.sm))
            .background(t.colors.scrim.copy(alpha = 0.62f))
            .padding(horizontal = t.spacing.sm, vertical = 6.dp)
            .testTag(VideoDemoTags.Subtitle),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FlowRow(horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            sentence.clauseTokens(clause).filter { it.w != "，" }.forEach { token ->
                DemoTokenView(
                    token = token,
                    highlight = token.w in sentence.cards,
                    pinyin = state.pinyin,
                    onDark = true,
                    large = large,
                    selected = token.w == state.word,
                    onClick = if (!token.punct && token.w in dict) ({ model.tapWord(token.w) }) else null,
                )
            }
        }
        if (state.translation && sentence.id.isNotBlank()) {
            EText(
                sentence.id,
                style = TextStyles.Small.copy(fontSize = if (large) 15.sp else 12.sp, lineHeight = if (large) 20.sp else 16.sp),
                color = t.colors.onBrand.copy(alpha = 0.88f),
                align = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

/** 一个词：上面拼音、下面汉字。 */
@Composable
private fun DemoTokenView(
    token: DemoToken,
    highlight: Boolean,
    pinyin: Boolean,
    onDark: Boolean,
    large: Boolean,
    selected: Boolean,
    onClick: (() -> Unit)?,
) {
    val t = LocalTokens.current
    val base = if (onDark) t.colors.onBrand else t.colors.ink
    Column(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .then(if (selected) Modifier.background(t.colors.brand.copy(alpha = 0.45f)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (pinyin) {
            EText(
                if (token.punct) " " else token.py.orEmpty(),
                style = TextStyles.Micro.copy(fontSize = if (large) 13.sp else 10.sp, lineHeight = if (large) 16.sp else 12.sp, letterSpacing = 0.sp),
                color = if (onDark) base.copy(alpha = 0.8f) else t.colors.brandInk,
                maxLines = 1,
            )
        }
        EText(
            token.w,
            style = TextStyles.SerifSmall.copy(fontSize = if (large) 26.sp else 18.sp, lineHeight = if (large) 32.sp else 24.sp),
            color = if (highlight) t.colors.gold else base,
            maxLines = 1,
        )
    }
}

@Composable
private fun DemoSentenceBar(state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = s["discover.demo.prev"], onClick = model::previousSentence)
        EText(
            s.format("discover.demo.sentence_n", state.explainIndex + 1, model.content.sentences.size),
            style = TextStyles.Small,
            color = t.colors.muted,
        )
        IconButton(icon = EIcons.ChevR, contentDescription = s["discover.demo.next"], onClick = model::nextSentence)
        Box(Modifier.weight(1f))
        SmallButton(s["discover.demo.replay"], onClick = model::replaySentence)
        SmallButton(s["discover.demo.loop"], onClick = model::toggleLoop, primary = state.loop)
    }
}

@Composable
private fun DemoTabs(state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        SmallButton(s["discover.demo.explain"], { model.selectTab(DemoTab.Explain) }, Modifier.weight(1f), state.tab == DemoTab.Explain)
        SmallButton(s["discover.demo.summary"], { model.selectTab(DemoTab.Summary) }, Modifier.weight(1f), state.tab == DemoTab.Summary)
        SmallButton(
            if (state.saved.isEmpty()) s["discover.demo.words"] else s.format("discover.demo.words_count", state.saved.size),
            { model.selectTab(DemoTab.Words) },
            Modifier.weight(1f),
            state.tab == DemoTab.Words,
        )
    }
}

/** 讲解语言是中文时显示中文，其他都显示印尼语（数据只有中文 / 印尼语两种）。 */
@Composable
private fun pick(zh: String, id: String): String = if (LocalExplainLang.current == Langs.ZH || id.isBlank()) zh else id

@Composable
private fun isZh(): Boolean = LocalExplainLang.current == Langs.ZH

@Composable
private fun SectionTitle(text: String) {
    val t = LocalTokens.current
    EText(text, modifier = Modifier.padding(top = t.spacing.xs), style = TextStyles.Label, color = t.colors.brand)
}

/** 讲解这句话：带拼音原句（词可点）、翻译、句子结构、语法点（含例句）、重点词与其他词。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExplainBody(sentence: DemoSentence, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val dict = model.content.dict
    Row(verticalAlignment = Alignment.CenterVertically) {
        FlowRow(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            sentence.tokens.forEach { token ->
                DemoTokenView(
                    token = token,
                    highlight = token.w in sentence.cards,
                    pinyin = true,
                    onDark = false,
                    large = false,
                    selected = false,
                    onClick = if (!token.punct && token.w in dict) ({ model.tapWord(token.w) }) else null,
                )
            }
        }
        IconButton(icon = EIcons.Speaker, contentDescription = s["discover.demo.speak"], onClick = { model.speak(sentence.zh) })
    }
    EText(sentence.id, style = TextStyles.Body, color = t.colors.ink)
    if (sentence.structure.isNotEmpty()) {
        SectionTitle(s["discover.demo.structure"])
        sentence.structure.forEach { note ->
            Column {
                EText("· " + pick(note.zh, note.id), style = TextStyles.Small, color = t.colors.ink)
                if (!isZh()) EText(note.zh, modifier = Modifier.padding(start = 10.dp), style = TextStyles.Small.copy(fontSize = 12.sp), color = t.colors.muted)
            }
        }
    }
    sentence.grammar.forEach { g ->
        SectionTitle(s["discover.demo.grammar"])
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(t.radii.sm))
                .background(t.colors.goldSoft)
                .padding(t.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EText(g.pattern, style = TextStyles.SerifSmall, color = t.colors.ink)
            if (g.gloss.isNotBlank()) EText(g.gloss, style = TextStyles.Small, color = t.colors.goldDark)
            EText(pick(g.zh, g.id), style = TextStyles.Small, color = t.colors.ink)
            if (!isZh() && g.zh.isNotBlank()) EText(g.zh, style = TextStyles.Small.copy(fontSize = 12.sp), color = t.colors.muted)
            g.examples.forEach { ExampleView(it, model) }
        }
    }
    val keys = sentence.keyWords(dict)
    if (keys.isNotEmpty()) {
        SectionTitle(s["discover.demo.vocab"])
        keys.forEach { WordRow(it, model, withUsage = true) }
    }
    val others = sentence.otherWords(dict).filter { it.hsk != null && it.hsk != "1" }
    if (others.isNotEmpty()) {
        SectionTitle(s["discover.demo.other_words"])
        others.forEach { WordRow(it, model, withUsage = false) }
    }
}

/** 词语一行：汉字 + 拼音 + HSK + 印尼语释义；重点词再加一行印尼语用法。点了打开查词卡。 */
@Composable
private fun WordRow(word: DemoWord, model: VideoDemoModel, withUsage: Boolean) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.sm))
            .border(1.dp, t.colors.line, RoundedCornerShape(t.radii.sm))
            .clickable { model.tapWord(word.w) }
            .padding(horizontal = t.spacing.sm, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(word.w, style = TextStyles.SerifSmall, color = t.colors.ink, maxLines = 1)
            EText(word.py, style = TextStyles.Pinyin, color = t.colors.brandInk, maxLines = 1)
            Box(Modifier.weight(1f))
            word.hsk?.let { HskChip(it) }
        }
        EText(pick(word.note.orEmpty().ifBlank { word.id.orEmpty() }, word.id.orEmpty()), style = TextStyles.Small, color = t.colors.ink, maxLines = 2)
        if (withUsage && !isZh()) word.noteId?.let { EText(it, style = TextStyles.Small.copy(fontSize = 12.sp), color = t.colors.muted, maxLines = 3) }
    }
}

@Composable
private fun HskChip(hsk: String) {
    val s = LocalStrings.current
    when (hsk) {
        "超纲" -> Chip(s["discover.demo.hsk.beyond"], tone = ChipTone.Prem)
        "专名" -> Chip(s["discover.demo.hsk.proper"], tone = ChipTone.Grey)
        else -> Chip(s.format("discover.level", hsk), tone = ChipTone.Brand)
    }
}

/** 例句 / 搭配：中文（可朗读）、拼音、印尼语。 */
@Composable
private fun ExampleView(example: DemoExample, model: VideoDemoModel, speakable: Boolean = true) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.sm))
            .background(t.colors.card)
            .border(1.dp, t.colors.line, RoundedCornerShape(t.radii.sm))
            .padding(horizontal = t.spacing.sm, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EText(example.zh, modifier = Modifier.weight(1f), style = TextStyles.SerifSmall, color = t.colors.ink)
            if (speakable) IconButton(icon = EIcons.Speaker, contentDescription = s["discover.demo.speak"], onClick = { model.speak(example.zh) })
        }
        if (example.py.isNotBlank()) EText(example.py, style = TextStyles.Pinyin.copy(fontSize = 12.sp), color = t.colors.brandInk)
        if (example.id.isNotBlank()) EText(example.id, style = TextStyles.Small, color = t.colors.ink)
    }
}

/**
 * 查词卡：汉字、拼音（朗读）、收藏、HSK、词性；印尼语释义；用法；给印尼学习者的提示；常用搭配；例句；
 * 最后小字中文说明和英文释义。讲解语言是中文时用法显示中文说明。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WordBody(word: DemoWord, state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val saved = word.w in state.saved
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        EText(word.w, style = TextStyles.HanziM, color = t.colors.ink)
        Column(Modifier.weight(1f)) {
            EText(word.py, style = TextStyles.Pinyin, color = t.colors.brandInk)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                word.hsk?.let { HskChip(it) }
                word.pos.forEach { Chip(it, tone = ChipTone.Grey) }
            }
        }
        IconButton(icon = EIcons.Speaker, contentDescription = s["discover.demo.speak"], onClick = { model.speak(word.w) })
        SmallButton(s[if (saved) "discover.demo.saved" else "discover.demo.save"], onClick = { model.toggleSaved(word.w) }, primary = saved)
    }
    word.id?.let { EText(it, style = TextStyles.Title, color = t.colors.ink) }
    val usage = if (isZh()) word.note ?: word.noteId else word.noteId
    usage?.let {
        SectionTitle(s["discover.demo.usage"])
        EText(it, style = TextStyles.Body, color = t.colors.ink)
    }
    word.tipId?.let {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(t.radii.sm))
                .background(t.colors.blueSoft)
                .padding(t.spacing.sm),
        ) {
            EText(s["discover.demo.tip"], style = TextStyles.Micro, color = t.colors.blueDark)
            EText(it, style = TextStyles.Small, color = t.colors.blueDark)
        }
    }
    if (word.colloc.isNotEmpty()) {
        SectionTitle(s["discover.demo.colloc"])
        word.colloc.forEach { c ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                EText(c.zh, style = TextStyles.SerifSmall, color = t.colors.ink)
                EText(c.py, style = TextStyles.Pinyin.copy(fontSize = 12.sp), color = t.colors.brandInk)
                EText(c.id, style = TextStyles.Small, color = t.colors.ink)
            }
        }
    }
    if (word.examples.isNotEmpty()) {
        SectionTitle(s["discover.demo.examples"])
        word.examples.forEach { ExampleView(it, model) }
    }
    if (!isZh()) word.note?.let { EText(s.format("discover.demo.note_zh", it), style = TextStyles.Small.copy(fontSize = 12.sp), color = t.colors.muted) }
    word.en?.let { EText(s.format("discover.demo.english", it), style = TextStyles.Small.copy(fontSize = 12.sp), color = t.colors.muted) }
}

/** 总结：摘要（印尼语，讲解语言中文时显示中文）、重点词（可点）、重点句型（含例句）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryBody(model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val summary = model.content.summary
    EText(pick(summary.zh, summary.id), style = TextStyles.Body, color = t.colors.ink)
    if (!isZh()) EText(summary.zh, style = TextStyles.Small, color = t.colors.muted)
    SectionTitle(s["discover.demo.key_words"])
    FlowRow(horizontalArrangement = Arrangement.spacedBy(t.spacing.xs), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
        summary.words.forEach { w -> Chip(w, onClick = { model.tapWord(w) }) }
    }
    SectionTitle(s["discover.demo.key_grammar"])
    summary.grammarDetail.forEach { g ->
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(t.radii.sm))
                .background(t.colors.goldSoft)
                .padding(t.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            EText(g.pattern, style = TextStyles.SerifSmall, color = t.colors.ink)
            if (g.gloss.isNotBlank()) EText(g.gloss, style = TextStyles.Small, color = t.colors.goldDark)
            g.example?.let { ExampleView(it, model) }
        }
    }
}

/** 生词本：本次收藏的词；没有时提示怎么收藏。 */
@Composable
private fun WordsBody(state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    if (state.saved.isEmpty()) {
        EText(s["discover.demo.words_empty"], style = TextStyles.Small, color = t.colors.muted)
    }
    state.saved.mapNotNull { model.content.dict[it] }.forEach { WordRow(it, model, withUsage = true) }
}

/** 视频来源（CC BY 4.0 必须署名）。 */
@Composable
private fun SourceLine(source: DemoSource) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    EText(
        s.format("discover.demo.source", source.author, source.license) + "\n" + source.title,
        modifier = Modifier.padding(top = t.spacing.md),
        style = TextStyles.Micro.copy(letterSpacing = 0.sp),
        color = t.colors.muted,
    )
}

/** mm:ss（字幕时间等）。 */
internal fun demoTimeLabel(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60L
    val sec = total % 60L
    return "$m:" + if (sec < 10L) "0$sec" else "$sec"
}
