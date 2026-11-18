package com.echinese.engine.step.stem.image

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.i18n.str
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import kotlinx.serialization.json.JsonObject

/**
 * 图片选项（option 的 `render` = `image`，原型 `.img-opt`）。
 * 选项数据形如 `{"id":"a","render":"image","image":{"url":"media/img/rice.webp"}}`；
 * 图片解码尺寸按原型固定 96×96dp，外层选中 / 对错样式仍由 [com.echinese.engine.step.kit.OptionCard] 负责。
 */
object ImageOption : OptionRenderer {
    override val type = "image"

    @Composable
    override fun Render(option: JsonObject, visual: OptionVisual, host: StepHost) {
        val spec = ImageSpec.from(option)
        val alt = spec?.alt?.get(host.explainLang)?.trim()?.takeIf { it.isNotEmpty() }
        val description = alt ?: str("image.option")
        if (spec == null) {
            PlaceholderImage(str("image.unavailable"), Modifier.size(96.dp))
        } else {
            ImageContent(spec, host, description, Modifier.size(96.dp))
        }
    }
}
