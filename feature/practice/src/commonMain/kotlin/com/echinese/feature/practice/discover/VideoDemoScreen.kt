package com.echinese.feature.practice.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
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
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.Langs

/**
 * 视频 Demo 页（探索 → Demo）：把 design/video-demo 的 HTML 原型搬进 App。
 *
 * 上：16:9 视频，画面里叠一层可点的字幕（当前小句，词上标拼音，下面一行印尼语翻译）；
 * 中：进度、上一句 / 播放 / 下一句、重播这句、单句循环、倍速；下：全部句子（点一句跳过去）+ 视频来源；
 * 底部三个按钮：讲解这句话 / 总结一下视频 / 生词本。点字幕里的词打开查词面板。
 *
 * 整页只读 [VideoDemoUiState]，操作都交给 [VideoDemoModel]；画面由 [surface] 提供（没有视频引擎时为 null，画占位）。
 */
@Composable
internal fun VideoDemoScreen(
    state: VideoDemoUiState,
    model: VideoDemoModel,
    onBack: () -> Unit,
    surface: (@Composable (Modifier) -> Unit)? = null,
) {
    val t = LocalTokens.current
    val content = model.content
    Box(Modifier.fillMaxSize().background(t.colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            DemoTopBar(state = state, model = model, onBack = onBack)
            DemoStage(state = state, model = model, surface = surface)
            DemoProgress(state = state, onSeek = model::seekTo)
            DemoControls(state = state, model = model)
            DemoSentenceList(state = state, content = content, onSentence = model::seekToSentence, modifier = Modifier.weight(1f))
            DemoDock(state = state, model = model)
        }
        DemoSheets(state = state, model = model)
    }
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
        EText(
            text = s["discover.demo.title"],
            modifier = Modifier.weight(1f),
            style = TextStyles.SerifTitle,
            color = t.colors.ink,
            maxLines = 1,
        )
        SmallButton(text = s["discover.demo.pinyin"], onClick = model::togglePinyin, primary = state.pinyin)
        SmallButton(text = s["discover.demo.translation"], onClick = model::toggleTranslation, primary = state.translation)
    }
}

/** 视频画面 + 字幕层。点画面：在播就暂停并讲解，暂停中继续播。 */
@Composable
private fun DemoStage(
    state: VideoDemoUiState,
    model: VideoDemoModel,
    surface: (@Composable (Modifier) -> Unit)?,
) {
    val s = LocalStrings.current
    val sentence = model.content.sentences.getOrNull(state.sentence)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black)
            .testTag("video_demo_stage"),
    ) {
        if (surface != null) {
            surface(Modifier.fillMaxSize())
        } else {
            EText(
                text = s["discover.demo.no_video"],
                modifier = Modifier.align(Alignment.Center),
                style = TextStyles.Small,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
        // 透明点击层盖在画面上（SurfaceView 不接收 Compose 手势）；字幕层在它上面，点词不会触发暂停。
        Box(Modifier.fillMaxSize().clickable(onClick = model::tapVideo))
        if (!state.playing) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(onClick = model::play)
                    .padding(14.dp),
            ) {
                EIcon(EIcons.Play, Color.White, size = 28.dp)
            }
        }
        if (state.failed) {
            EText(
                text = s["discover.demo.failed"],
                modifier = Modifier.align(Alignment.TopCenter).padding(8.dp),
                style = TextStyles.Small,
                color = Color.White,
            )
        }
        if (sentence != null) {
            DemoSubtitle(
                sentence = sentence,
                clause = state.clause,
                state = state,
                dict = model.content.dict,
                onWord = model::tapWord,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/** 画面底部的字幕：当前小句的词（可点，上标拼音）+ 整句印尼语翻译。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DemoSubtitle(
    sentence: DemoSentence,
    clause: Int,
    state: VideoDemoUiState,
    dict: Map<String, DemoWord>,
    onWord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs)
            .clip(RoundedCornerShape(t.radii.sm))
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = t.spacing.sm, vertical = 6.dp)
            .testTag("video_demo_subtitle"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FlowRow(horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            sentence.clauseTokens(clause).forEach { token ->
                DemoTokenView(
                    token = token,
                    highlight = token.w in sentence.cards,
                    pinyin = state.pinyin,
                    dark = true,
                    onClick = if (!token.punct && token.w in dict) ({ onWord(token.w) }) else null,
                )
            }
        }
        if (state.translation && sentence.id.isNotBlank()) {
            EText(
                text = sentence.id,
                style = TextStyles.Small.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = Color.White.copy(alpha = 0.85f),
                align = TextAlign.Center,
                maxLines = 3,
            )
        }
    }
}

/** 一个词：上面拼音、下面汉字；重点词金色。[dark] 为画面上的白字。 */
@Composable
private fun DemoTokenView(
    token: DemoToken,
    highlight: Boolean,
    pinyin: Boolean,
    dark: Boolean,
    onClick: (() -> Unit)?,
) {
    val t = LocalTokens.current
    val base = if (dark) Color.White else t.colors.ink
    val wordColor = if (highlight) t.colors.gold else base
    Column(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (pinyin) {
            EText(
                text = if (token.punct) " " else token.py.orEmpty(),
                style = TextStyles.Micro.copy(fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.sp),
                color = base.copy(alpha = 0.75f),
                maxLines = 1,
            )
        }
        EText(
            text = token.w,
            style = TextStyles.SerifSmall.copy(fontSize = 18.sp, lineHeight = 24.sp),
            color = wordColor,
            maxLines = 1,
        )
    }
}

/** 进度条：点哪跳哪；左右是当前时间和总时长。 */
@Composable
private fun DemoProgress(state: VideoDemoUiState, onSeek: (Long) -> Unit) {
    val t = LocalTokens.current
    val duration = state.durationMs
    val fraction = if (duration > 0L) (state.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page, vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EText(demoTimeLabel(state.positionMs), style = TextStyles.Micro, color = t.colors.muted)
        Box(
            Modifier
                .weight(1f)
                .height(20.dp)
                .pointerInput(duration) {
                    detectTapGestures { offset ->
                        if (duration > 0L && size.width > 0) {
                            onSeek((offset.x / size.width * duration).toLong())
                        }
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(t.colors.line))
            Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(RoundedCornerShape(2.dp)).background(t.colors.brand))
        }
        EText(demoTimeLabel(duration), style = TextStyles.Micro, color = t.colors.muted)
    }
}

@Composable
private fun DemoControls(state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = t.spacing.page),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = s["discover.demo.prev"], onClick = model::previousSentence)
        IconButton(
            icon = if (state.playing) EIcons.Pause else EIcons.Play,
            contentDescription = s[if (state.playing) "discover.demo.pause" else "discover.demo.play"],
            onClick = model::togglePlay,
            tint = t.colors.brand,
        )
        IconButton(icon = EIcons.ChevR, contentDescription = s["discover.demo.next"], onClick = model::nextSentence)
        Box(Modifier.weight(1f))
        SmallButton(text = s["discover.demo.replay"], onClick = model::replaySentence)
        SmallButton(text = s["discover.demo.loop"], onClick = model::toggleLoop, primary = state.loop)
        SmallButton(text = s.format("discover.demo.speed", demoSpeedLabel(state.speed)), onClick = model::cycleSpeed)
    }
}

private fun demoSpeedLabel(speed: Float): String = when {
    kotlin.math.abs(speed - 0.75f) < 0.01f -> "0.75"
    kotlin.math.abs(speed - 1.25f) < 0.01f -> "1.25"
    else -> "1"
}

/** 全部句子：当前句高亮并自动滚到可见；点一句跳到句首播放。最后是视频来源（CC BY 4.0 必须署名）。 */
@Composable
private fun DemoSentenceList(
    state: VideoDemoUiState,
    content: VideoDemoContent,
    onSentence: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val listState = rememberLazyListState()
    LaunchedEffect(state.sentence) {
        if (state.sentence >= 0) listState.animateScrollToItem(state.sentence)
    }
    LazyColumn(
        modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        itemsIndexed(content.sentences, key = { _, item -> item.index }) { index, sentence ->
            val current = index == state.sentence
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(t.radii.sm))
                    .background(if (current) t.colors.brandSoft else t.colors.card)
                    .clickable { onSentence(index) }
                    .padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                Column(Modifier.width(44.dp)) {
                    EText(demoTimeLabel(sentence.startMs), style = TextStyles.Micro, color = t.colors.muted)
                    demoSpeakerKey(sentence.speaker)?.let { key ->
                        EText(s[key], style = TextStyles.Micro.copy(letterSpacing = 0.sp), color = t.colors.muted, maxLines = 1)
                    }
                }
                Column(Modifier.weight(1f)) {
                    EText(
                        sentence.zh,
                        style = TextStyles.SerifSmall,
                        color = if (current) t.colors.brandInk else t.colors.ink,
                    )
                    if (state.translation) {
                        EText(sentence.id, style = TextStyles.Small, color = t.colors.muted)
                    }
                }
            }
        }
        item(key = "source") {
            EText(
                text = s.format("discover.demo.source", content.source.author, content.source.license),
                modifier = Modifier.padding(top = t.spacing.sm),
                style = TextStyles.Micro.copy(letterSpacing = 0.sp),
                color = t.colors.muted,
            )
            EText(
                text = content.source.title,
                style = TextStyles.Micro.copy(letterSpacing = 0.sp),
                color = t.colors.muted,
            )
        }
    }
}

/** 底部三个按钮（原型的 dock）。 */
@Composable
private fun DemoDock(state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .background(t.colors.card)
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        SmallButton(
            text = s["discover.demo.explain"],
            onClick = { model.openSheet(DemoSheet.Explain) },
            modifier = Modifier.weight(1f),
            primary = true,
        )
        SmallButton(
            text = s["discover.demo.summary"],
            onClick = { model.openSheet(DemoSheet.Summary) },
            modifier = Modifier.weight(1f),
        )
        SmallButton(
            text = if (state.saved.isEmpty()) s["discover.demo.words"] else s.format("discover.demo.words_count", state.saved.size),
            onClick = { model.openSheet(DemoSheet.Words) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DemoSheets(state: VideoDemoUiState, model: VideoDemoModel) {
    val content = model.content
    BottomSheet(onDismiss = model::closeSheet, visible = state.sheet == DemoSheet.Explain) {
        content.sentences.getOrNull(state.sentence)?.let { sentence ->
            ExplainSheet(sentence = sentence, state = state, model = model)
        }
    }
    BottomSheet(onDismiss = model::closeSheet, visible = state.sheet == DemoSheet.Summary) {
        SummarySheet(model = model)
    }
    BottomSheet(onDismiss = model::closeSheet, visible = state.sheet == DemoSheet.Words) {
        WordsSheet(state = state, model = model)
    }
    BottomSheet(onDismiss = model::closeSheet, visible = state.sheet == DemoSheet.Word) {
        state.word?.let { word -> content.dict[word] }?.let { word ->
            WordSheet(word = word, state = state, model = model)
        }
    }
}

/** 讲解语言是中文时显示中文说明，其他都显示印尼语（数据只有中文 / 印尼语两种）。 */
@Composable
private fun pick(zh: String, id: String): String = if (LocalExplainLang.current == Langs.ZH) zh else id

@Composable
private fun SheetBody(content: @Composable () -> Unit) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = t.spacing.page, vertical = t.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        content()
    }
}

@Composable
private fun SectionTitle(text: String) {
    val t = LocalTokens.current
    EText(text, modifier = Modifier.padding(top = t.spacing.xs), style = TextStyles.Label, color = t.colors.brand)
}

/** 讲解这句话：带拼音的原句、翻译、句子结构、语法点、这句里的词（点词查词）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExplainSheet(sentence: DemoSentence, state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val dict = model.content.dict
    SheetBody {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EText(s["discover.demo.explain"], modifier = Modifier.weight(1f), style = TextStyles.H2, color = t.colors.ink)
            IconButton(icon = EIcons.Speaker, contentDescription = s["discover.demo.speak"], onClick = { model.speak(sentence.zh) })
        }
        FlowRow(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            sentence.tokens.forEach { token ->
                DemoTokenView(
                    token = token,
                    highlight = token.w in sentence.cards,
                    pinyin = true,
                    dark = false,
                    onClick = if (!token.punct && token.w in dict) ({ model.tapWord(token.w) }) else null,
                )
            }
        }
        EText(sentence.id, style = TextStyles.Body, color = t.colors.ink)
        if (sentence.structure.isNotEmpty()) {
            SectionTitle(s["discover.demo.structure"])
            sentence.structure.forEach { note ->
                EText("· " + pick(note.zh, note.id), style = TextStyles.Small, color = t.colors.ink)
            }
        }
        if (sentence.grammar.isNotEmpty()) {
            SectionTitle(s["discover.demo.grammar"])
            sentence.grammar.forEach { g ->
                Column {
                    EText(g.pattern, style = TextStyles.SerifSmall, color = t.colors.ink)
                    if (g.gloss.isNotBlank()) EText(g.gloss, style = TextStyles.Small, color = t.colors.muted)
                    EText(pick(g.zh, g.id), style = TextStyles.Small, color = t.colors.ink)
                }
            }
        }
        val words = sentence.words(dict)
        if (words.isNotEmpty()) {
            SectionTitle(s["discover.demo.vocab"])
            words.forEach { word -> WordRow(word = word, onClick = { model.tapWord(word.w) }) }
        }
    }
}

/** 词语一行：汉字 + 拼音 + HSK + 释义。 */
@Composable
private fun WordRow(word: DemoWord, onClick: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.sm))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        EText(word.w, style = TextStyles.SerifSmall, color = t.colors.ink, maxLines = 1)
        EText(word.py, style = TextStyles.Pinyin, color = t.colors.muted, maxLines = 1)
        word.hsk?.let { HskChip(it, s) }
        EText(
            word.id.orEmpty(),
            modifier = Modifier.weight(1f),
            style = TextStyles.Small,
            color = t.colors.ink,
            align = TextAlign.End,
            maxLines = 2,
        )
    }
}

@Composable
private fun HskChip(hsk: String, s: Strings) {
    when (hsk) {
        "超纲" -> Chip(s["discover.demo.hsk.beyond"], tone = ChipTone.Prem)
        "专名" -> Chip(s["discover.demo.hsk.proper"], tone = ChipTone.Grey)
        else -> Chip(s.format("discover.level", hsk), tone = ChipTone.Brand)
    }
}

/** 总结一下视频：内容概要、重点词（点词查词）、语法点。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummarySheet(model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val summary = model.content.summary
    SheetBody {
        EText(s["discover.demo.summary"], style = TextStyles.H2, color = t.colors.ink)
        EText(summary.zh, style = TextStyles.SerifSmall, color = t.colors.ink)
        if (LocalExplainLang.current != Langs.ZH) {
            EText(summary.id, style = TextStyles.Small, color = t.colors.muted)
        }
        SectionTitle(s["discover.demo.key_words"])
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            summary.words.forEach { word -> Chip(word, onClick = { model.tapWord(word) }) }
        }
        SectionTitle(s["discover.demo.grammar"])
        summary.grammar.forEach { pattern ->
            EText("· $pattern", style = TextStyles.SerifSmall, color = t.colors.ink)
        }
    }
}

/** 生词本：本次收藏的词；没有时提示怎么收藏。 */
@Composable
private fun WordsSheet(state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    SheetBody {
        EText(s["discover.demo.words"], style = TextStyles.H2, color = t.colors.ink)
        if (state.saved.isEmpty()) {
            EText(s["discover.demo.words_empty"], style = TextStyles.Small, color = t.colors.muted)
        }
        state.saved.mapNotNull { model.content.dict[it] }.forEach { word ->
            WordRow(word = word, onClick = { model.tapWord(word.w) })
        }
    }
}

/** 查词：汉字、拼音（可朗读）、HSK、词性、印尼语释义、中文说明、英文、视频里出现的位置（点了跳过去）、收藏。 */
@Composable
private fun WordSheet(word: DemoWord, state: VideoDemoUiState, model: VideoDemoModel) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val saved = word.w in state.saved
    val occurrences = model.content.occurrences(word.w)
    SheetBody {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            EText(word.w, style = TextStyles.HanziM, color = t.colors.ink)
            Column(Modifier.weight(1f)) {
                EText(word.py, style = TextStyles.Pinyin, color = t.colors.muted)
                Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    word.hsk?.let { HskChip(it, s) }
                    word.pos.firstOrNull()?.let { Chip(it, tone = ChipTone.Grey) }
                }
            }
            IconButton(icon = EIcons.Speaker, contentDescription = s["discover.demo.speak"], onClick = { model.speak(word.w) })
            SmallButton(
                text = s[if (saved) "discover.demo.saved" else "discover.demo.save"],
                onClick = { model.toggleSaved(word.w) },
                primary = saved,
            )
        }
        word.id?.let { EText(it, style = TextStyles.Title, color = t.colors.ink) }
        word.note?.let { EText(it, style = TextStyles.Small, color = t.colors.ink) }
        word.en?.let { EText(it, style = TextStyles.Small, color = t.colors.muted) }
        if (occurrences.isNotEmpty()) {
            SectionTitle(s.format("discover.demo.occurrences", occurrences.size))
            occurrences.forEach { index ->
                val sentence = model.content.sentences[index]
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(t.radii.sm))
                        .clickable { model.seekToSentence(index) }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                ) {
                    EText(demoTimeLabel(sentence.startMs), style = TextStyles.Micro, color = t.colors.brand)
                    EText(sentence.zh, modifier = Modifier.weight(1f), style = TextStyles.Small, color = t.colors.ink)
                }
            }
        }
    }
}
