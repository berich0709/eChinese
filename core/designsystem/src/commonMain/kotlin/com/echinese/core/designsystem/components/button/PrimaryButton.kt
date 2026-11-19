package com.echinese.core.designsystem.components.button

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.tokens.LocalTokens

/** 主按钮的语义状态（原型 .btn / .btn.ok / .btn.bad / [disabled]）。 */
enum class ButtonTone { Brand, Ok, Bad }

/**
 * 3D 主按钮（学习板块使用）：底边是深色「厚度」，按下时整体下沉并轻微缩放
 * （[pressable]：press.depth + pressScale）。文案全部大写（原型 text-transform: uppercase）。
 * 考试板块不用它，用扁平的 ExamButton。
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: ButtonTone = ButtonTone.Brand,
    /** 文字前的图标（如「通过 WhatsApp 发送」）。 */
    icon: ImageVector? = null,
) {
    val t = LocalTokens.current
    val c = t.colors
    val (face, edge, label) = when {
        !enabled -> Triple(c.lock, c.lockDark, c.lockInk)
        tone == ButtonTone.Ok -> Triple(c.ok, c.okDark, c.onBrand)
        tone == ButtonTone.Bad -> Triple(c.bad, c.badDark, c.onBrand)
        else -> Triple(c.brand, c.brandDark, c.onBrand)
    }
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(t.radii.lg)
    Box(
        modifier
            .fillMaxWidth()
            .height(t.buttonHeight + t.buttonDepth)
            .pressable(source, enabled = enabled)
            .clip(shape)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        // 厚度层
        Box(Modifier.fillMaxWidth().height(t.buttonHeight).offset(y = t.buttonDepth).background(edge, shape))
        // 按钮面
        Box(
            Modifier.fillMaxWidth().height(t.buttonHeight).background(face, shape).padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (icon != null) EIcon(icon, label, size = 22.dp)
                EText(text.uppercase(), style = TextStyles.Button, color = label, maxLines = 1)
            }
        }
    }
}

/** 文字按钮（原型 .btn-ghost）。 */
@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = LocalTokens.current.colors.brandInk) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(46.dp)
            .pressable(source)
            .clip(RoundedCornerShape(LocalTokens.current.radii.md))
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        EText(text, style = TextStyles.Title.copy(fontWeight = TextStyles.Button.fontWeight), color = color, maxLines = 1)
    }
}
