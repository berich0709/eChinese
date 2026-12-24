package com.echinese.core.designsystem.components.learner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LearnerThemeFamily
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.designsystem.tokens.Tokens

/**
 * Figma `M-TS1a / M-TS1b` 两级双主题切换器：
 * ① 主题风格（画报策展 Editorial vs 潮流色块 Pop-Bento）
 * ② 当前风格下的 5 套专属配色（带微缩 Bento 色盘）
 * ③ 明暗外观（浅色 / 深色 / 跟随系统）
 */
@Composable
fun FigmaTwoTierThemeSelector(
    activeSkinId: String,
    darkModeValue: String,
    editorialTitle: String,
    editorialDesc: String,
    popTitle: String,
    popDesc: String,
    colorwaySectionTitle: String,
    modeSectionTitle: String,
    lightLabel: String,
    darkLabel: String,
    systemLabel: String,
    skinLabelFor: (String) -> String,
    onSelectSkin: (String) -> Unit,
    onSelectDarkMode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalTokens.current.colors
    val normalizedId = Skins.normalizeSkinId(activeSkinId) ?: Skins.default.skinId
    val selectedFamily = Skins.familyOf(normalizedId)
    val familySkins = if (selectedFamily == LearnerThemeFamily.PopBento) Skins.popBentoSkins else Skins.editorialSkins

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FamilyStyleCard(
                title = editorialTitle,
                desc = editorialDesc,
                selected = selectedFamily == LearnerThemeFamily.Editorial,
                previewTokens = Skins.porcelain,
                isPopPreview = false,
                onClick = { if (selectedFamily != LearnerThemeFamily.Editorial) onSelectSkin(Skins.porcelain.skinId) },
                modifier = Modifier.weight(1f),
            )
            FamilyStyleCard(
                title = popTitle,
                desc = popDesc,
                selected = selectedFamily == LearnerThemeFamily.PopBento,
                previewTokens = Skins.tangerinePop,
                isPopPreview = true,
                onClick = { if (selectedFamily != LearnerThemeFamily.PopBento) onSelectSkin(Skins.tangerinePop.skinId) },
                modifier = Modifier.weight(1f),
            )
        }

        EText(text = colorwaySectionTitle, style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = c.muted)

        val rows = remember(familySkins) { familySkins.chunked(2) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowItems.forEach { skinTokens ->
                        ColorwayBentoSwatchTile(
                            skinTokens = skinTokens,
                            label = skinLabelFor(skinTokens.skinId),
                            selected = normalizedId == skinTokens.skinId,
                            onClick = { onSelectSkin(skinTokens.skinId) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(text = modeSectionTitle, style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold), color = c.muted)
            LearnerSegmentedSwitch(
                options = listOf(
                    Skins.DARK_MODE_LIGHT to lightLabel,
                    Skins.DARK_MODE_DARK to darkLabel,
                    Skins.DARK_MODE_SYSTEM to systemLabel,
                ),
                selectedKey = when (darkModeValue) {
                    Skins.DARK_MODE_DARK -> Skins.DARK_MODE_DARK
                    Skins.DARK_MODE_LIGHT -> Skins.DARK_MODE_LIGHT
                    else -> Skins.DARK_MODE_SYSTEM
                },
                onSelect = onSelectDarkMode,
            )
        }
    }
}

@Composable
private fun FamilyStyleCard(
    title: String,
    desc: String,
    selected: Boolean,
    previewTokens: Tokens,
    isPopPreview: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusLg)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) c.brandSoft else c.card, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.brand else c.line, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val pShape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier
                    .weight(1.4f)
                    .height(26.dp)
                    .clip(pShape)
                    .background(previewTokens.bento.heroBg, pShape)
                    .then(if (isPopPreview) Modifier.border(1.5.dp, previewTokens.bento.heroBorder, pShape) else Modifier),
            )
            Box(Modifier.weight(1f).height(26.dp).clip(pShape).background(previewTokens.colors.brand, pShape))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EText(
                text = title,
                style = TextStyles.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                color = if (selected) c.brandInk else c.ink,
                maxLines = 1,
            )
            if (selected) EIcon(EIcons.Check, c.brand, size = 15.dp)
        }
        EText(text = desc, style = TextStyles.Small.copy(fontSize = 11.sp, lineHeight = 15.sp), color = c.ink2, maxLines = 2)
    }
}

@Composable
private fun ColorwayBentoSwatchTile(
    skinTokens: Tokens,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalTokens.current.colors
    val shape = RoundedCornerShape(LearnerRadiusMd)
    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) c.brandSoft else c.card, shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.brand else c.line, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            SwatchDot(skinTokens.colors.brand)
            SwatchDot(skinTokens.bento.heroBg, skinTokens.colors.line)
            SwatchDot(skinTokens.bento.tile2Bg, skinTokens.bento.tile2Border)
        }
        EText(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) c.brandInk else c.ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun SwatchDot(fill: Color, borderColor: Color? = null) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(fill, CircleShape)
            .then(if (borderColor != null) Modifier.border(1.dp, borderColor, CircleShape) else Modifier),
    )
}
