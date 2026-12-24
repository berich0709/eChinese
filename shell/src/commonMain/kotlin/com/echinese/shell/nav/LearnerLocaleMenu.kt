package com.echinese.shell.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import com.echinese.core.designsystem.components.learner.LearnerRadiusMd
import com.echinese.core.designsystem.components.learner.LearnerRadiusSm
import com.echinese.core.designsystem.components.pressable
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs

private val LOCALE_CODES: List<LangCode> = listOf(Langs.ID, Langs.EN, Langs.ZH)

/**
 * Web Learner 顶栏右侧界面语言下拉胶囊（`ID ▾` / `EN ▾` / `中文 ▾` + 浮层单选菜单）。
 */
@Composable
internal fun LearnerLocaleMenuPill(currentLang: LangCode, onSelect: (LangCode) -> Unit) {
    val t = LocalTokens.current
    val c = t.colors
    var open by remember { mutableStateOf(false) }
    val pillShape = RoundedCornerShape(t.radii.pill)
    val source = remember { MutableInteractionSource() }
    val shortKey = when (currentLang) {
        Langs.ZH -> "nav.locale.zh.short"
        Langs.EN -> "nav.locale.en.short"
        else -> "nav.locale.id.short"
    }
    Box {
        Box(
            modifier = Modifier
                .pressable(source)
                .clip(pillShape)
                .background(c.card, pillShape)
                .border(1.dp, c.line, pillShape)
                .defaultMinSize(minHeight = 34.dp)
                .clickable(interactionSource = source, indication = null, role = Role.Button) { open = !open }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            EText(
                text = str(shortKey),
                style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = c.ink,
                maxLines = 1,
            )
        }
        if (open) {
            val offsetY = with(LocalDensity.current) { 40.dp.roundToPx() }
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, offsetY),
                onDismissRequest = { open = false },
            ) {
                val menuShape = RoundedCornerShape(LearnerRadiusMd)
                Column(
                    modifier = Modifier
                        .width(196.dp)
                        .clip(menuShape)
                        .background(c.card, menuShape)
                        .border(1.dp, c.line, menuShape)
                        .padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    LOCALE_CODES.forEach { code ->
                        val selected = code == currentLang
                        val itemShape = RoundedCornerShape(LearnerRadiusSm)
                        val fullKey = when (code) {
                            Langs.ZH -> "nav.locale.zh.full"
                            Langs.EN -> "nav.locale.en.full"
                            else -> "nav.locale.id.full"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(if (selected) c.brandSoft else c.card, itemShape)
                                .clickable(role = Role.Button) {
                                    open = false
                                    onSelect(code)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            EText(
                                text = str(fullKey),
                                style = TextStyles.Small.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) c.brand else c.ink,
                                maxLines = 1,
                            )
                            if (selected) {
                                EIcon(EIcons.Check, c.brand, size = 14.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}
