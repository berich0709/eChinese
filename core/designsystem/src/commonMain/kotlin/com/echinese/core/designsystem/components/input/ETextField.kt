package com.echinese.core.designsystem.components.input

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.icons.EIcons
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.tokens.LocalTokens

private val FieldHeight = 56.dp
private val FieldTextStyle = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium)

/**
 * 单行输入框（原型 .inp）：56dp 高、2dp 边框（聚焦时主色）、圆角 16dp、可选前置图标或前缀（如手机区号 +62）。
 * 登录、兑换码、班级码都用它。[placeholder] 由调用方从 LocalStrings 取好传入。
 */
@Composable
fun ETextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    prefix: String? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    /** 密码框：输入内容显示为圆点，右侧眼睛按钮切换可见。 */
    password: Boolean = false,
) {
    var revealed by remember { mutableStateOf(false) }
    val t = LocalTokens.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val borderColor = when {
        isError -> t.colors.bad
        focused -> t.colors.brand
        else -> t.colors.line
    }
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        textStyle = FieldTextStyle.copy(color = t.colors.ink),
        cursorBrush = SolidColor(t.colors.brand),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = source,
        visualTransformation = if (password && !revealed) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().height(FieldHeight).border(2.dp, borderColor, shape).background(t.colors.card, shape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (leadingIcon != null) EIcon(leadingIcon, t.colors.muted)
                if (prefix != null) {
                    EText(prefix, style = FieldTextStyle.copy(fontWeight = FontWeight.ExtraBold), color = t.colors.ink)
                    Box(Modifier.width(2.dp).height(24.dp).background(t.colors.line))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) EText(placeholder, style = FieldTextStyle, color = t.colors.muted, maxLines = 1)
                    inner()
                }
                if (password) {
                    EIcon(
                        if (revealed) EIcons.EyeOff else EIcons.Eye,
                        t.colors.muted,
                        Modifier.clickable(role = Role.Button) { revealed = !revealed },
                    )
                }
            }
        },
    )
}
