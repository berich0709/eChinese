package com.echinese.feature.account.goal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.button.SmallButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * 考试日期面板（designsystem 没有日期选择器，本卡在 goal/ 包内做一个简单版本）。
 * 年 / 月 / 日各一行，−/+ 按日历单位步进，非法日期由 LocalDate 夹住；确定写回考试日期，清除置空。
 */
@Composable
internal fun GoalDateSheet(
    date: LocalDate,
    onDismiss: () -> Unit,
    onStep: (DateField, Int) -> Unit,
    onConfirm: () -> Unit,
    onClear: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = strings["account.goal.date.title"],
            modifier = Modifier.fillMaxWidth(),
            style = TextStyles.H2,
            color = t.colors.ink,
        )
        Spacer(Modifier.height(t.spacing.md))
        DateFieldRow(
            label = strings["account.goal.date.year"],
            value = date.year.toString(),
            onMinus = { onStep(DateField.Year, -1) },
            onPlus = { onStep(DateField.Year, 1) },
        )
        DateFieldRow(
            label = strings["account.goal.date.month"],
            value = date.month.number.toString(),
            onMinus = { onStep(DateField.Month, -1) },
            onPlus = { onStep(DateField.Month, 1) },
        )
        DateFieldRow(
            label = strings["account.goal.date.day"],
            value = date.day.toString(),
            onMinus = { onStep(DateField.Day, -1) },
            onPlus = { onStep(DateField.Day, 1) },
        )
        Spacer(Modifier.height(t.spacing.lg))
        PrimaryButton(strings["account.goal.date.confirm"], onConfirm)
        GhostButton(
            text = strings["account.goal.date.clear"],
            onClick = onClear,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 一行：字段名 + 减号 + 数值 + 加号。 */
@Composable
private fun DateFieldRow(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = t.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        EText(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyles.Body,
            color = t.colors.ink2,
            maxLines = 1,
        )
        SmallButton(strings["account.goal.date.minus"], onMinus)
        EText(
            text = value,
            modifier = Modifier.width(56.dp),
            style = TextStyles.H2,
            color = t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
        SmallButton(strings["account.goal.date.plus"], onPlus)
    }
}
