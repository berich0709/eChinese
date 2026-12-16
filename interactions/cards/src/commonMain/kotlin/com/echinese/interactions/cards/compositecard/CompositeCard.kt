package com.echinese.interactions.cards.compositecard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.components.video.VideoPlayer
import com.echinese.core.designsystem.slot.LocalVideoEngine
import com.echinese.core.designsystem.slot.VideoEvent
import com.echinese.core.designsystem.slot.VideoSource
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.play.StemBlock
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.stem.AudioStem
import com.echinese.engine.step.stem.image.ImageStem
import com.echinese.interactions.cards.common.WordCardContent

/**
 * 组合讲解卡：按 payload 顺序纵向显示全部块。
 * 文字块用讲解文字样式；图片 / 音频块复用 engine:step 的题干块；视频块用 VideoPlayer；
 * 字词块复用词卡的展示组件。块之间的间距走 token。
 */
@Composable
internal fun CompositeCard(payload: CompositeCardPayload, host: StepHost) {
    val t = LocalTokens.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(t.spacing.lg),
    ) {
        payload.blocks.forEach { block ->
            when (block) {
                is CompositeCardBlock.Text -> TextBlock(block, host)
                is CompositeCardBlock.Image -> ImageStem.Render(StemBlock(type = "image", data = block.data), host)
                is CompositeCardBlock.Audio -> AudioBlock(block, host)
                is CompositeCardBlock.Video -> VideoBlock(block.source, host)
                is CompositeCardBlock.Entry -> WordCardContent(word = block.word, host = host)
            }
        }
    }
}

/** 文字块：白卡片里是标题（H2）+ 正文（Body），与讲解卡的讲解文字样式一致。 */
@Composable
private fun TextBlock(block: CompositeCardBlock.Text, host: StepHost) {
    val t = LocalTokens.current
    val title = block.title?.get(host.explainLang)?.trim().orEmpty()
    val body = block.body[host.explainLang].trim()
    if (title.isEmpty() && body.isEmpty()) return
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
                EText(text = title, style = TextStyles.H2, color = t.colors.ink)
            }
            if (body.isNotEmpty()) {
                EText(text = body, style = TextStyles.Body, color = t.colors.ink2)
            }
        }
    }
}

/** 音频块：题干块（大播放按钮 + 慢放）复用 engine:step；原文译文跟在下面。 */
@Composable
private fun AudioBlock(block: CompositeCardBlock.Audio, host: StepHost) {
    val t = LocalTokens.current
    AudioStem.Render(StemBlock(type = "audio", data = block.data), host)
    val transcript = block.transcript?.get(host.explainLang)?.trim().orEmpty()
    if (transcript.isNotEmpty()) {
        EText(text = transcript, style = TextStyles.Body, color = t.colors.ink2)
    }
}

/**
 * 视频块：designsystem 的 VideoPlayer 负责控制条 / 字幕 / 全屏 / 续播。
 * 视频步骤出现时先让引擎预热开头几秒；播放进度经 host 上报。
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
