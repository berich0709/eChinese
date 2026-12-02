package com.echinese.feature.exam.run

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.Chip
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 练习模式的「提示」（B-7）：题目自带解析（Step.explanation）时，交卷前可以展开看一眼。
 * 正式模式不渲染这个组件（计时不停、不能暂停，也不给提示）。
 * 只展示已有的解析内容，不判分、不写作答；解析缺失时显示一句通用说明。
 */

/** 提示胶囊 + 展开后的解析卡；状态只存在本题内，换题重置。 */
@Composable
internal fun ExamHintToggle(explanation: String?) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val text = explanation.orEmpty().trim().ifBlank { s["exam.run.hint_empty"] }
    var open by remember(explanation) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Chip(
                text = s["exam.run.hint"],
                tone = if (open) ChipTone.Brand else ChipTone.Grey,
                icon = EIcons.Spark,
                onClick = { open = !open },
            )
        }
        if (open) {
            ECard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = t.colors.gold,
                background = t.colors.goldSoft,
                radius = t.radii.xl,
                padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                    EText(
                        text = s["exam.run.hint"],
                        style = TextStyles.Label,
                        color = t.colors.goldDark,
                        maxLines = 1,
                    )
                    EText(
                        text = text,
                        style = TextStyles.Body,
                        color = t.colors.ink2,
                    )
                }
            }
        }
    }
}
