package com.echinese.engine.step.stem.image

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.StemBlock
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepHost

/**
 * 图片题干（`type` = `image`）。data：`{"image": MediaRef, "alt": LocalizedText, "caption": LocalizedText, "aspect": 1.6}`。
 * 图片铺满卡片宽度并按 [ImageSpec.aspect] 留出高度，Coil 接入后可用约束直接按显示尺寸解码。
 */
object ImageStem : StemRenderer {
    override val type = "image"

    @Composable
    override fun Render(block: StemBlock, host: StepHost) {
        val spec = ImageSpec.from(block.data) ?: return
        val t = LocalTokens.current
        val alt = spec.alt?.get(host.explainLang)?.trim()?.takeIf { it.isNotEmpty() }
        val caption = spec.caption?.get(host.explainLang)?.trim().orEmpty()
        ECard(
            modifier = Modifier.fillMaxWidth(),
            radius = t.radii.xxl,
            padding = PaddingValues(t.spacing.sm),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(spec.aspect)
                        .clip(RoundedCornerShape(t.radii.xl)),
                ) {
                    ImageContent(
                        spec = spec,
                        host = host,
                        contentDescription = alt ?: str("image.stem"),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                if (caption.isNotEmpty()) {
                    EText(
                        text = caption,
                        style = TextStyles.Small,
                        color = t.colors.muted,
                        align = TextAlign.Center,
                    )
                }
            }
        }
    }
}
