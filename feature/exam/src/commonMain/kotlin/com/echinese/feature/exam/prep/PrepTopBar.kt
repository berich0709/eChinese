package com.echinese.feature.exam.prep

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/**
 * 备考二级页的顶栏（返回 + 标题）：P21 预计分数、P22 分项练习、P23 模考报告共用同一规格。
 * 文案由调用方传入（已经是当前语言的界面文案），组件本身不写死任何字符串。
 */
@Composable
internal fun PrepTopBar(title: String, backLabel: String, onBack: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = t.spacing.sm, end = t.spacing.page, top = t.spacing.xs, bottom = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(icon = EIcons.ChevL, contentDescription = backLabel, onClick = onBack)
        EText(
            text = title,
            modifier = Modifier.weight(1f).padding(start = t.spacing.xs),
            style = TextStyles.Title,
            color = t.colors.ink,
            maxLines = 1,
        )
    }
}
