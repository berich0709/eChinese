package com.echinese.core.designsystem.components.ai

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.slot.AiSlot
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.serialization.json.JsonObject

/**
 * 插件里长按一句课文 / 对话时，把「解释这句」的 AI 插槽放进底部面板（产品设计 v1，sop/19 第 08 节）。
 *
 * 面板和查词面板一样挂在页面根部（课时页），插件只调 [AiSlotSheetController.open]：
 * 插件不能自己画全屏遮罩（它在可滚动的题干里，会被裁剪），所以由页面挂一个 [AiSlotSheetHost]，
 * 插件通过 [LocalAiSlotSheet] 拿到同一个控制器。没有控制器（后台预览、别的页面）时插件不弹面板。
 */
data class AiSlotSheetRequest(
    val slot: String,
    val payload: JsonObject = JsonObject(emptyMap()),
    val title: String? = null,
    /** 面板顶部显示的原句（内容数据，如课文句子）；为空时不显示。 */
    val caption: String? = null,
)

/** 页面级 AI 插槽面板的控制器：同一时间只显示一个面板，新的请求覆盖旧的。 */
class AiSlotSheetController {
    var request by mutableStateOf<AiSlotSheetRequest?>(null)
        private set

    fun open(request: AiSlotSheetRequest) {
        this.request = request
    }

    fun dismiss() {
        request = null
    }
}

/** 页面在根部 `remember` 一个控制器，经 [LocalAiSlotSheet] 提供给题干 / 插件。 */
@Composable
fun rememberAiSlotSheetController(): AiSlotSheetController = remember { AiSlotSheetController() }

/** 页面提供的 AI 插槽面板控制器；为 null 时插件不弹面板。 */
val LocalAiSlotSheet = staticCompositionLocalOf<AiSlotSheetController?> { null }

/**
 * 页面根部的 AI 插槽面板：底部面板里先显示原句，再放 [AiSlot]（入口 / 生成中 / 结果 / 失败都由宿主决定）。
 * 没有请求时不进入组合；点遮罩或系统返回由调用方（课时页）收起。
 */
@Composable
fun AiSlotSheetHost(controller: AiSlotSheetController, modifier: Modifier = Modifier) {
    val request = controller.request ?: return
    val t = LocalTokens.current
    BottomSheet(onDismiss = controller::dismiss, modifier = modifier) {
        if (!request.caption.isNullOrBlank()) {
            EText(
                text = request.caption,
                modifier = Modifier.fillMaxWidth().padding(bottom = t.spacing.md),
                style = TextStyles.SerifSmall,
                color = t.colors.ink,
                maxLines = 4,
            )
        }
        AiSlot(slot = request.slot, payload = request.payload, title = request.title)
    }
}
