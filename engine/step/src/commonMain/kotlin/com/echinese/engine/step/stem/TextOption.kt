package com.echinese.engine.step.stem

import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.echinese.engine.step.kit.OptionStyle
import com.echinese.engine.step.kit.LocalForceLongOptions
import com.echinese.engine.step.kit.LocalOptionStyle
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.engine.step.api.OptionRenderer
import com.echinese.engine.step.api.OptionVisual
import com.echinese.engine.step.api.StepHost
import com.echinese.engine.step.kit.PinyinTextRules
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

private val ExamOptionStyle = TextStyles.HanziS.copy(fontSize = 20.sp, fontWeight = FontWeight.Normal)

/** 文字选项：汉字 + 可选拼音（原型 .opt .hz / .py）。option：{"text": "菜单", "pinyin": "càidān"} */
object TextOption : OptionRenderer {
    override val type = "text"

    @Composable
    override fun Render(option: JsonObject, visual: OptionVisual, host: StepHost) {
        val c = LocalTokens.current.colors
        val text = option["text"]?.jsonPrimitive?.content.orEmpty()
        val pinyin = option["pinyin"]?.jsonPrimitive?.content
        // 短的（词）用大字号居中；长的（句子）用正文字号；考试风格（原型 .exam .opt）一律 20sp 常规字重、左对齐
        val exam = LocalOptionStyle.current == OptionStyle.Exam
        val long = exam || LocalForceLongOptions.current || text.length > 6
        val style = when {
            exam -> ExamOptionStyle
            long -> TextStyles.Body.copy(fontSize = TextStyles.HanziS.fontSize * 0.8f)
            else -> TextStyles.HanziM
        }
        Column(horizontalAlignment = if (long) Alignment.Start else Alignment.CenterHorizontally) {
            EText(text, style = style, color = c.ink)
            if (host.pinyinDisplay != "off") {
                PinyinTextRules.display(pinyin)?.let { shown ->
                    EText(shown, style = PinyinTextRules.style(style), color = c.muted)
                }
            }
        }
    }
}

/** 引擎内置的题干块与选项渲染器。其余（hanzi_text、image、tone、component、passage）由各自任务新增并在这里注册。 */
fun builtInStems() = listOf<com.echinese.engine.step.api.StemRenderer>(AudioStem)

fun builtInOptions() = listOf<OptionRenderer>(TextOption)
