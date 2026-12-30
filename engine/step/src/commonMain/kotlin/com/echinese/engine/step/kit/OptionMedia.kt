package com.echinese.engine.step.kit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.play.MediaRef
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.image.ImageContent
import com.echinese.engine.step.stem.image.ImageSpec
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * 选项 / 词块 / 候选 / 配对行的可呈现内容：文字（可带拼音）+ 可选图片 + 可选音频。
 *
 * 对应后端 ContentItem（document.ts）：插件 payload 里的文字、图片地址、音频地址和图片替代说明
 * 原样透传到这里。图片以 [MediaRef] 保存，音频同理；渲染由 [OptionMediaView] 负责。
 */
@Immutable
data class OptionMediaContent(
    val text: String? = null,
    val pinyin: String? = null,
    val image: MediaRef? = null,
    /** 后端 ContentItem 的 imageAlt（源语言字符串，考生包里可能缺失）。 */
    val imageAlt: String? = null,
    /** 旧 payload 的多语言替代说明（options[].alt）。 */
    val alt: LocalizedText? = null,
    val audio: MediaRef? = null,
) {
    val hasImage: Boolean get() = image != null

    val hasAudio: Boolean get() = audio != null

    /** 是否什么可呈现内容都没有（纯 imageAlt 不算内容，与后端发布检查一致）。 */
    val isEmpty: Boolean get() = text == null && image == null && audio == null

    /** 有主体内容（文字或图片）；只有音频时左侧按钮后面不需要画细竖线。 */
    val hasBody: Boolean get() = text != null || image != null

    /** 图片的无障碍说明：优先旧的 alt（按讲解语言取），再 ContentItem 的 imageAlt。 */
    fun imageDescription(explainLang: LangCode): String? =
        alt?.get(explainLang)?.trim()?.takeIf { it.isNotEmpty() }
            ?: imageAlt?.trim()?.takeIf { it.isNotEmpty() }

    companion object {
        /**
         * 从插件 payload 的内容项 JSON 解析。只认可呈现字段，未知字段忽略、坏字段退回缺失，不崩溃。
         * 文字 / 图片 / 音频都没有时 [isEmpty] 为 true（调用方可退回旧显示或跳过）。
         */
        fun from(json: JsonObject): OptionMediaContent {
            val image = ImageSpec.from(json)
            return OptionMediaContent(
                text = json.stringOrNull("text"),
                pinyin = json.stringOrNull("pinyin"),
                image = image?.ref,
                imageAlt = json.stringOrNull("imageAlt"),
                alt = image?.alt,
                audio = mediaRefOf(json["audio"]),
            )
        }

        private fun mediaRefOf(element: JsonElement?): MediaRef? = when (element) {
            is JsonObject -> runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), element) }.getOrNull()
                ?: (element["url"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let(::MediaRef)
            is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }?.let(::MediaRef)
            else -> null
        }
    }
}

/** 多模态选项内容的排版参数：不传文字样式时沿用选项卡默认样式（与 TextOption 一致）。 */
@Immutable
data class OptionMediaStyle(
    /** null = 选项卡默认样式：短词大号、长句正文、考试风格 20sp 常规。 */
    val textStyle: TextStyle? = null,
    val pinyinStyle: TextStyle = TextStyles.Pinyin,
    /** null = 默认对齐（选项卡默认样式长句左对齐，其余居中）。 */
    val textAlign: TextAlign? = null,
    /** 内容列的水平对齐；null = 沿用选项卡默认（长句 / 考试左对齐，其余居中），列表选项传 Start。 */
    val columnAlignment: Alignment.Horizontal? = null,
    val maxLines: Int = Int.MAX_VALUE,
    val imageSize: Dp = 96.dp,
    val audioButtonSize: Dp = 36.dp,
    val dividerHeight: Dp = 40.dp,
    val spacing: Dp = 8.dp,
    val textColor: Color? = null,
)

/** 考试风格选项文字（原型 .exam .opt）：20sp 常规字重；与 TextOption 的考试样式一致。 */
private val ExamOptionTextStyle = TextStyles.HanziS.copy(fontSize = 20.sp, fontWeight = FontWeight.Normal)

/**
 * 多模态选项内容（CC-5）：
 * - 文字 + 可选图片 + 可选音频；图片在上、文字在下（没有文字时图片就是主体）；
 * - 有音频时左侧一个播放圆钮（独立点击区，只播放、不选中外层选项），中间细竖线，右侧主体由外层点选；
 * - 拼音跟随 [StepHost.pinyinDisplay]（off 时不显示）。
 *
 * 外层选项卡片 / 词块 / 候选 / 配对单元格负责选中与点击，组件本身不改变作答。
 */
@Composable
fun OptionMediaView(
    content: OptionMediaContent,
    host: StepHost,
    modifier: Modifier = Modifier,
    style: OptionMediaStyle = OptionMediaStyle(),
    audioEnabled: Boolean = true,
    playLabel: String? = null,
    imageLabel: String? = null,
) {
    val t = LocalTokens.current
    val resolvedPlayLabel = playLabel ?: str("lookup.play_audio")
    val resolvedImageLabel = imageLabel ?: str("image.option")
    val exam = LocalOptionStyle.current == OptionStyle.Exam
    val long = exam || LocalForceLongOptions.current || (content.text?.length ?: 0) > 6
    val defaultStyle = style.textStyle == null
    val textStyle = style.textStyle ?: when {
        exam -> ExamOptionTextStyle
        long -> TextStyles.Body.copy(fontSize = TextStyles.HanziS.fontSize * 0.8f)
        else -> TextStyles.HanziM
    }
    val textAlign = style.textAlign ?: if (defaultStyle && long) TextAlign.Start else TextAlign.Center
    val columnAlignment = style.columnAlignment
        ?: if (defaultStyle && long) Alignment.Start else Alignment.CenterHorizontally
    val textColor = style.textColor ?: t.colors.ink
    // 规范第 4 节：拼音字号 0.55em、全小写、默认 muted。
    val pinyinStyle = remember(textStyle, style.pinyinStyle) {
        PinyinTextRules.style(textStyle, style.pinyinStyle)
    }

    val body: @Composable () -> Unit = {
        Column(
            horizontalAlignment = columnAlignment,
            verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
        ) {
            content.image?.let { ref ->
                val description = content.imageDescription(host.explainLang) ?: resolvedImageLabel
                ImageContent(
                    spec = ImageSpec(ref = ref),
                    host = host,
                    contentDescription = description,
                    modifier = Modifier
                        .size(style.imageSize)
                        .clip(RoundedCornerShape(t.radii.lg)),
                )
            }
            content.text?.let { text ->
                EText(
                    text = text,
                    style = textStyle,
                    color = textColor,
                    align = textAlign,
                    maxLines = style.maxLines,
                )
            }
            PinyinTextRules.display(content.pinyin)?.takeIf { host.pinyinDisplay != "off" }?.let { pinyin ->
                EText(
                    text = pinyin,
                    style = pinyinStyle,
                    color = t.colors.muted,
                    align = textAlign,
                    maxLines = 1,
                )
            }
        }
    }

    val audio = content.audio
    if (audio == null) {
        Box(modifier) { body() }
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(style.spacing),
    ) {
        AudioPlayButton(audio, host, style.audioButtonSize, resolvedPlayLabel, audioEnabled)
        if (content.hasBody) {
            // 中间细竖线把「播放」与「主体点选」分开。
            Box(Modifier.width(1.dp).height(style.dividerHeight).background(t.colors.line))
            body()
        }
    }
}

/** 播放圆钮：独立点击区，只播放音频，不冒泡到外层的选中 / 配对点击。 */
@Composable
private fun AudioPlayButton(
    ref: MediaRef,
    host: StepHost,
    size: Dp,
    label: String,
    enabled: Boolean,
) {
    val t = LocalTokens.current
    val shape = CircleShape
    val button = Modifier
        .size(size)
        .clip(shape)
        .background(t.colors.brandSoft, shape)
        .then(if (enabled) Modifier.clickable(onClickLabel = label) { host.audio.play(ref, 1f) } else Modifier)
    Box(button, contentAlignment = Alignment.Center) {
        Image(
            painter = rememberVectorPainter(EIcons.Play),
            contentDescription = label,
            modifier = Modifier.size(size * 0.5f),
            colorFilter = ColorFilter.tint(t.colors.brandInk),
        )
    }
}

private fun JsonObject.stringOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
