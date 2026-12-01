package com.echinese.feature.account.onboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.MiniBar
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens

/*
 * 定级结果页的卡片：朱红印章级别、听读写说四条、为你推荐的课程与起点。
 * 图形只用静态布局（不做持续动画）；颜色全部来自 LocalTokens，文字全部来自 OnboardStrings。
 */

/** 朱红印章级别（原型 .lvl）：110dp 方框、3dp 朱红描边、整体 -4°，里面是「相当于」+「HSK n」。 */
@Composable
internal fun LevelSeal(level: Int) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val shape = RoundedCornerShape(t.radii.sm)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(LevelSealSize)
                .graphicsLayer { rotationZ = SealRotation }
                .border(SealBorderWidth, t.colors.bad, shape),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = strings["account.onboard.result_equivalent"],
                    style = TextStyles.Small,
                    color = t.colors.bad,
                    maxLines = 1,
                )
                EText(
                    text = strings.format("account.onboard.hsk_level", level),
                    style = LevelSealTextStyle,
                    color = t.colors.bad,
                    maxLines = 1,
                )
            }
        }
    }
}

/** 听 / 读 / 写 / 说四条（原型 .four）：名称 + 百分制进度条；缺的项按 0 分显示。 */
@Composable
internal fun FourSkillBars(state: PlacementResultUiState) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        RESULT_PARTS.forEach { part ->
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = fourPartLabel(part, strings),
                    style = SkillLabelStyle,
                    color = t.colors.muted,
                    maxLines = 1,
                )
                MiniBar(
                    progress = partFraction(state.scoreOf(part)),
                    height = SkillBarHeight,
                )
            }
        }
    }
}

/** 为你推荐（原型 .lesson-next）：左侧墨绿粗线；课程名、起点课、每周计划与每天分钟。 */
@Composable
internal fun RecommendCard(state: PlacementResultUiState) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val courseTitle = state.courseTitle[strings.lang].trim().ifEmpty {
        strings.format("account.onboard.hsk_level", state.level)
    }
    ECard(
        modifier = Modifier.fillMaxWidth(),
        radius = t.radii.lg,
        padding = PaddingValues(0.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(AccentWidth).fillMaxHeight().background(t.colors.brand))
            Column(
                Modifier.weight(1f).padding(t.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
            ) {
                EText(
                    text = strings["account.onboard.result_recommend"],
                    style = TextStyles.Micro,
                    color = t.colors.brand,
                    maxLines = 1,
                )
                EText(
                    text = courseTitle,
                    style = TextStyles.SerifTitle,
                    color = t.colors.ink,
                    maxLines = 2,
                )
                planStartLine(state, strings)?.let { line ->
                    EText(text = line, style = TextStyles.Small, color = t.colors.ink2)
                }
                EText(
                    text = weekLine(state.plan, strings),
                    style = TextStyles.Small,
                    color = t.colors.muted,
                )
                planDailyLine(state, strings)?.let { line ->
                    EText(text = line, style = TextStyles.Small, color = t.colors.muted)
                }
            }
        }
    }
}

private val LevelSealSize = 110.dp
private val SealBorderWidth = 3.dp
private const val SealRotation = -4f

/** 印章里的「HSK n」：宋体 30sp（原型 .lvl b 34px）。 */
private val LevelSealTextStyle = TextStyles.SerifDisplay.copy(
    fontSize = 30.sp,
    lineHeight = 34.sp,
    fontWeight = FontWeight.Black,
)

private val SkillBarHeight = 5.dp

/** 四条的名称：11sp、不加字距，短名称在 1/4 列宽里也放得下。 */
private val SkillLabelStyle = TextStyles.Micro.copy(fontSize = 11.sp, letterSpacing = 0.sp)

/** 推荐卡左侧墨绿粗线（原型 .lesson-next 的 border-left: 5px）。 */
private val AccentWidth = 5.dp
