package com.echinese.engine.step.stem

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.EJson
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.play.StemBlock
import com.echinese.engine.step.api.StemRenderer
import com.echinese.engine.step.api.StepHost
import kotlinx.serialization.json.JsonPrimitive

/**
 * 音频题干（原型 .aud）：大播放按钮 + 0.6× 慢放按钮。data：{"audio": MediaRef, "slow": true}
 */
object AudioStem : StemRenderer {
    override val type = "audio"

    @Composable
    override fun Render(block: StemBlock, host: StepHost) {
        val ref = block.data["audio"]?.let { runCatching { EJson.decodeFromJsonElement(MediaRef.serializer(), it) }.getOrNull() } ?: return
        val slow = (block.data["slow"] as? JsonPrimitive)?.content != "false"
        val autoplay = LocalAutoplayAudio.current
        LaunchedEffect(ref) { autoplayAudioOnce(autoplay, host.audio, ref) }
        val t = LocalTokens.current
        val c = t.colors
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.Bottom) {
            Box(
                Modifier.size(100.dp).clip(RoundedCornerShape(30.dp)).background(c.brandDark).clickable { host.audio.play(ref, 1f) },
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(Modifier.size(100.dp, 96.dp).clip(RoundedCornerShape(30.dp)).background(c.brand), contentAlignment = Alignment.Center) {
                    Image(rememberVectorPainter(EIcons.Speaker), null, Modifier.size(46.dp), colorFilter = ColorFilter.tint(c.onBrand))
                }
            }
            if (slow) {
                Box(
                    Modifier.size(60.dp).clip(RoundedCornerShape(20.dp)).background(c.card).border(2.dp, c.line, RoundedCornerShape(20.dp))
                        .clickable { host.audio.play(ref, 0.6f) },
                    contentAlignment = Alignment.Center,
                ) { EText("0.6×", style = TextStyles.Title, color = c.brandInk) }
            }
        }
    }
}
