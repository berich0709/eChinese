package com.echinese.feature.exam.placement

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.LinearBar
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.button.PrimaryButton
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.exam.PlacementOutcome

private const val BADGE_ROTATION = -4f
private const val BADGE_CAPTION_ALPHA = 0.85f
private const val BADGE_LONG_LEVEL_CHARS = 5
private val BadgeSize = 174.dp
private val BadgeFaceRadius = 44.dp
private val BadgeRing = 12.dp
private val BadgeDepth = 7.dp
private val AbilityBarHeight = 10.dp
private val AbilityLabelWidth = 96.dp
private val AbilityPercentWidth = 40.dp
private val AbilityGap = 12.dp
private val ActionGap = 6.dp

private val BadgeCaptionStyle = TextStyles.Small.copy(
    fontSize = 13.sp,
    fontWeight = FontWeight.ExtraBold,
    letterSpacing = 1.sp,
)
private val BadgeLevelStyle = TextStyles.PageTitle.copy(
    fontSize = 44.sp,
    lineHeight = 46.sp,
    fontWeight = FontWeight.Black,
)
private val BadgeLevelLongStyle = BadgeLevelStyle.copy(fontSize = 34.sp, lineHeight = 36.sp)
private val AbilityLabelStyle = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold)
private val AbilityPercentStyle = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold)

/**
 * 定级结果页（原型 #s-place）：倾斜的等级徽章、建议等级与起始单元说明、三档能力条，
 * 底部是「从推荐单元开始」和「自己选课程」。文案与数值由 [placementCopy] / [placementAbilities] 整理，
 * 本页只负责渲染；两个按钮只向上回调，写设置和导航由宿主 [PlacementEntry] 做。
 */
@Composable
internal fun PlacementResultScreen(
    outcome: PlacementOutcome,
    onClose: () -> Unit,
    onStart: () -> Unit,
    onPickCourse: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val copy = remember(outcome) { placementCopy(outcome) }
    val abilities = remember(outcome) { placementAbilities(outcome) }
    Column(Modifier.fillMaxSize().background(t.colors.bg)) {
        PlacementTopBar(s["exam.placement.close"], onClose)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = t.spacing.page),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PlacementBadge(level = outcome.level.trim())
            EText(
                text = copy.title.text(s),
                modifier = Modifier.padding(top = 30.dp),
                style = TextStyles.H1,
                color = t.colors.ink,
                align = TextAlign.Center,
            )
            EText(
                text = copy.subtitle.text(s),
                modifier = Modifier.padding(top = t.spacing.sm).padding(horizontal = 10.dp),
                style = TextStyles.Body,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
            PlacementAbilityCard(abilities)
        }
        PlacementActions(
            startText = copy.start.text(s),
            pickText = s["exam.placement.pick"],
            onStart = onStart,
            onPickCourse = onPickCourse,
        )
    }
}

/** 加载 / 计算中的过渡页：关闭按钮 + 居中提示；不放动画，避免低端机上的持续绘制。 */
@Composable
internal fun PlacementStatusScreen(messageKey: String, onClose: () -> Unit) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().background(t.colors.bg)) {
        PlacementTopBar(s["exam.placement.close"], onClose)
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = t.spacing.page),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = s[messageKey],
                style = TextStyles.Title,
                color = t.colors.muted,
                align = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PlacementTopBar(closeLabel: String, onClose: () -> Unit) {
    val t = LocalTokens.current
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = t.spacing.lg, end = t.spacing.page, top = t.spacing.xs, bottom = t.spacing.sm),
    ) {
        IconButton(icon = EIcons.X, contentDescription = closeLabel, onClick = onClose)
    }
}

/** 倾斜的主色 3D 徽章：外层 12dp 品牌浅色光环、150dp 徽章面、底部 7dp 深色厚度。 */
@Composable
private fun PlacementBadge(level: String) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val ringShape = RoundedCornerShape(BadgeFaceRadius + BadgeRing)
    Box(
        Modifier
            .padding(top = t.spacing.xl)
            .size(BadgeSize)
            .rotate(BADGE_ROTATION)
            .background(t.colors.brandSoft, ringShape)
            .padding(BadgeRing),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxSize().drawBehind { drawBadgeFace(t.colors.brand, t.colors.brandDark) },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EText(
                    text = s["exam.placement.badge"],
                    style = BadgeCaptionStyle,
                    color = t.colors.onBrand.copy(alpha = BADGE_CAPTION_ALPHA),
                    maxLines = 1,
                )
                EText(
                    text = level,
                    style = if (level.length > BADGE_LONG_LEVEL_CHARS) BadgeLevelLongStyle else BadgeLevelStyle,
                    color = t.colors.onBrand,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun DrawScope.drawBadgeFace(face: Color, depthColor: Color) {
    val radius = CornerRadius(BadgeFaceRadius.toPx())
    drawRoundRect(
        color = depthColor,
        topLeft = Offset(0f, BadgeDepth.toPx()),
        size = size,
        cornerRadius = radius,
    )
    drawRoundRect(color = face, size = size, cornerRadius = radius)
}

@Composable
private fun PlacementAbilityCard(abilities: List<PlacementAbility>) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth().padding(top = t.spacing.xxl),
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AbilityGap)) {
            abilities.forEach { ability -> AbilityRow(ability) }
        }
    }
}

@Composable
private fun AbilityRow(ability: PlacementAbility) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AbilityGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EText(
            text = s[ability.labelKey],
            modifier = Modifier.width(AbilityLabelWidth),
            style = AbilityLabelStyle,
            color = t.colors.ink,
            maxLines = 1,
        )
        LinearBar(
            progress = ability.fraction,
            modifier = Modifier.weight(1f),
            height = AbilityBarHeight,
        )
        EText(
            text = s.format("exam.placement.percent", ability.percent),
            modifier = Modifier.width(AbilityPercentWidth),
            style = AbilityPercentStyle,
            color = t.colors.muted,
            align = TextAlign.End,
            maxLines = 1,
        )
    }
}

@Composable
private fun PlacementActions(
    startText: String,
    pickText: String,
    onStart: () -> Unit,
    onPickCourse: () -> Unit,
) {
    val t = LocalTokens.current
    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = t.spacing.page, end = t.spacing.page, top = t.spacing.md, bottom = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ActionGap),
    ) {
        PrimaryButton(text = startText, onClick = onStart, modifier = Modifier.fillMaxWidth())
        GhostButton(text = pickText, onClick = onPickCourse, modifier = Modifier.fillMaxWidth())
    }
}
