package com.echinese.interactions.objective.fillblank

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.echinese.core.designsystem.components.input.ETextField
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 打字作答空（后端 cloze 的 input 空、input 组件的单空形态）：每个空一个输入框。
 *
 * 空序号放在 placeholder 里（「第 1 空」），打字内容回填到句子的空槽；输入即更新草稿，
 * 全部空填满才由 [onChange] 的调用方上报完整作答（插件不判分）。检查后错答用输入框的错误态标出。
 */
@Composable
internal fun FillBlankTypingFields(
    payload: FillBlankPayload,
    blanks: List<String?>,
    answering: Boolean,
    marks: List<FillMark>,
    onChange: (Int, String) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val indices = payload.inputBlankIndices.sorted()
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
        indices.forEach { index ->
            val mark = marks.getOrNull(index) ?: FillMark.None
            ETextField(
                value = blanks.getOrNull(index).orEmpty(),
                onValueChange = { onChange(index, it) },
                placeholder = strings.format("fillblank.blank", payload.gradedOrdinalOf(index)),
                enabled = answering,
                isError = mark == FillMark.Wrong,
                keyboardOptions = if (payload.inputModeOf(index) == "number") {
                    KeyboardOptions(keyboardType = KeyboardType.Number)
                } else {
                    KeyboardOptions.Default
                },
            )
        }
    }
}
