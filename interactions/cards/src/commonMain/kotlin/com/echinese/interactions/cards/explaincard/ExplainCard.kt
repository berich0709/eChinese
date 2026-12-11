package com.echinese.interactions.cards.explaincard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.components.video.VideoPlayer
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.core.designsystem.slot.VideoEvent
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LocalizedText
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.lookup.LocalLookupController
import com.echinese.engine.step.stem.text.HanziTextRow
import com.echinese.engine.step.stem.text.HanziTextSize
import com.echinese.engine.step.stem.text.PinyinMode

/** 常错卡的警示标记（原型 .pit 的 ⚠️）。符号不随语言变化，不是界面文案。 */
private const val PitfallMark = "⚠️"

/** 截图 / 交互测试用的语义标记：按 payload 顺序的第 index 个块是例句。 */
object ExplainCardTags {
    fun example(index: Int): String = "explaincard.example.$index"
}

/**
 * 讲解卡：白卡片里依次是标题（H2）、段落、例句块、强调条，以及语法讲解的
 * badge / pattern / contrast / pitfall。例句的逐字排版、拼音档位和点字查词都复用 engine:step 的公共能力。
 */
@Composable
internal fun ExplainCard(payload: ExplainCardPayload, host: StepHost) {
    val t = LocalTokens.current
    val title = payload.title[host.explainLang].trim()
    ECard(
        modifier = Modifier.fillMaxWidth(),
        raised = true,
        radius = t.radii.card,
        padding = PaddingValues(horizontal = t.spacing.xl, vertical = t.spacing.xxl),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            if (title.isNotEmpty()) {
                EText(
                    text = title,
                    style = TextStyles.H2,
                    color = t.colors.ink,
                )
            }
            payload.blocks.forEachIndexed { index, block ->
                when (block) {
                    is ExplainBlock.Paragraph -> Paragraph(block.text, host)
                    is ExplainBlock.Example -> Example(block, host, index)
                    is ExplainBlock.Emphasis -> Emphasis(block.text, host)
                    is ExplainBlock.Badge -> Badge(block.text, host)
                    is ExplainBlock.Pattern -> Pattern(block.text)
                    is ExplainBlock.Contrast -> Contrast(block.title, block.text, host)
                    is ExplainBlock.Pitfall -> Pitfall(block, host)
                    is ExplainBlock.Video -> VideoBlock(block.source, host)
                }
            }
        }
    }
}

/** 段落：正文用 ink2，比标题轻一档。 */
@Composable
private fun Paragraph(text: LocalizedText, host: StepHost) {
    val t = LocalTokens.current
    val value = text[host.explainLang].trim()
    if (value.isNotEmpty()) {
        EText(
            text = value,
            style = TextStyles.Body,
            color = t.colors.ink2,
        )
    }
}

/** 强调条（原型 .explain 的主色浅底条）：brandSoft 底 + brandInk 字。 */
@Composable
private fun Emphasis(text: LocalizedText, host: StepHost) {
    val t = LocalTokens.current
    val value = text[host.explainLang].trim()
    if (value.isEmpty()) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.brandSoft)
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        EText(
            text = value,
            style = TextStyles.Body,
            color = t.colors.brandInk,
        )
    }
}

/** 等级 / 环节标签（原型 .chip.p）：复用设计系统的胶囊标签。 */
@Composable
private fun Badge(text: LocalizedText, host: StepHost) {
    val value = text[host.explainLang].trim()
    if (value.isEmpty()) return
    Chip(value, tone = ChipTone.Brand)
}

/** 大号句型（原型 R.explain 的 .h1）：整个讲解卡里最重的一行。 */
@Composable
private fun Pattern(text: String) {
    if (text.isBlank()) return
    EText(
        text = text,
        style = TextStyles.H1,
        color = LocalTokens.current.colors.ink,
    )
}

/** 与学习者母语的对比卡（原型 R.explain 的白底描边卡）：小号灰色标题 + 正文。 */
@Composable
private fun Contrast(title: LocalizedText, text: LocalizedText, host: StepHost) {
    val t = LocalTokens.current
    val body = text[host.explainLang].trim()
    if (body.isEmpty()) return
    val heading = title[host.explainLang].trim()
    ECard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = t.colors.line,
        background = t.colors.card,
        radius = t.radii.lg,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            if (heading.isNotEmpty()) {
                EText(
                    text = heading,
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
            }
            EText(
                text = body,
                style = TextStyles.Body,
                color = t.colors.ink2,
            )
        }
    }
}

/** 常错卡（原型 .pit）：goldSoft 浅黄底，⚠️ 注解 + ✗ 错例 / ✓ 对例两行。 */
@Composable
private fun Pitfall(block: ExplainBlock.Pitfall, host: StepHost) {
    val t = LocalTokens.current
    val note = block.note[host.explainLang].trim()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(t.radii.md))
            .background(t.colors.goldSoft)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.md),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        if (note.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                verticalAlignment = Alignment.Top,
            ) {
                EText(PitfallMark, style = TextStyles.Body, color = t.colors.goldDark, maxLines = 1)
                EText(note, style = TextStyles.Body, color = t.colors.goldDark)
            }
        }
        PitfallLine(icon = EIcons.X, tint = t.colors.bad, text = block.wrong)
        PitfallLine(icon = EIcons.Check, tint = t.colors.ok, text = block.right)
    }
}

/** 常错卡的一行：✗ / ✓ 图标 + 例句。 */
@Composable
private fun PitfallLine(icon: ImageVector, tint: Color, text: String) {
    val t = LocalTokens.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EIcon(icon = icon, tint = tint, size = 16.dp)
        EText(text = text, style = TextStyles.Body, color = t.colors.ink2)
    }
}

/**
 * 视频块（MD-2）：designsystem 的 VideoPlayer 负责控制条 / 字幕 / 全屏 / 续播。
 * 视频步骤出现时先让引擎预热开头几秒（下一步就是视频时也能提前缓存）；播放进度经 host 上报。
 * 课时里「继续」不依赖视频看完，这里不拦截引擎的下一步。
 */
@Composable
private fun VideoBlock(source: VideoSource, host: StepHost) {
    val engine = LocalVideoEngine.current
    LaunchedEffect(source.id) { engine?.preload(source) }
    VideoPlayer(
        source = source,
        modifier = Modifier.fillMaxWidth(),
        onEvent = { event ->
            when (event) {
                is VideoEvent.Progress -> host.event(
                    "video_progress",
                    mapOf(
                        "positionMs" to event.positionMs.toString(),
                        "durationMs" to event.durationMs.toString(),
                    ),
                )
                VideoEvent.Completed -> host.event("video_progress", mapOf("completed" to "true"))
                else -> Unit
            }
        },
    )
}

/**
 * 例句块（原型 .explain 的灰底圆角块）：逐字拼音跟随 host.pinyinDisplay，下面是讲解语言译文。
 * 带 audio 时整块可点并显示 🔊，点字查词仍然优先（点字弹词条，点空白处播放）。
 */
@Composable
private fun Example(block: ExplainBlock.Example, host: StepHost, index: Int) {
    val t = LocalTokens.current
    val lookup = LocalLookupController.current
    val translation = block.translation?.get(host.explainLang)?.trim().orEmpty()
    val audio = block.audio?.takeIf { it.url.isNotBlank() }
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ExplainCardTags.example(index))
            .pressable(source, enabled = audio != null)
            .clip(RoundedCornerShape(t.radii.lg))
            .background(t.colors.bg)
            .then(
                if (audio != null) {
                    Modifier.clickable(
                        interactionSource = source,
                        indication = null,
                        role = Role.Button,
                    ) { host.audio.play(audio, 1f) }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
        verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (audio != null) {
                EIcon(icon = EIcons.Speaker, tint = t.colors.brandInk, size = 16.dp)
            }
            Box(Modifier.weight(1f)) {
                HanziTextRow(
                    chars = block.chars,
                    pinyinMode = PinyinMode.from(host.pinyinDisplay),
                    onCharTap = { char ->
                        val charIndex = block.chars.indexOf(char)
                        if (lookup != null) {
                            lookup.onCharTap(host, charIndex, char)
                        } else {
                            host.event("lookup", mapOf("char" to char.text))
                        }
                    },
                    size = HanziTextSize.Small,
                    align = Alignment.Start,
                )
            }
        }
        if (translation.isNotEmpty()) {
            EText(
                text = translation,
                style = TextStyles.Small,
                color = t.colors.ink2,
            )
        }
    }
}
