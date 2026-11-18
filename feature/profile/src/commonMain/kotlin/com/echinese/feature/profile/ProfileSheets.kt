package com.echinese.feature.profile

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.designsystem.tokens.Skins
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs

/** 「我的」页里的三个选择面板；只存在于页面状态，不注册路由。 */
internal enum class ProfileSheet(val titleKey: String) {
    UiLang("profile.row.ui_lang"),
    ExplainLang("profile.row.explain_lang"),
    Theme("profile.row.theme"),
}

/**
 * 语言 / 主题选择面板（designsystem 的 [BottomSheet]）。
 * 三个选项来自任务卡：语言固定 id / en / zh；主题来自 [Skins.all]。
 */
@Composable
internal fun ProfileOptionSheet(
    sheet: ProfileSheet,
    uiLang: LangCode,
    explainLang: LangCode,
    skinId: String,
    onDismiss: () -> Unit,
    onUiLang: (LangCode) -> Unit,
    onExplainLang: (LangCode) -> Unit,
    onSkin: (String) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = strings[sheet.titleKey],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        Spacer(Modifier.height(t.spacing.md))
        Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            when (sheet) {
                ProfileSheet.UiLang -> LANGUAGES.forEach { lang ->
                    OptionRow(
                        label = languageName(lang, strings),
                        selected = lang == uiLang,
                        onClick = { onUiLang(lang) },
                    )
                }

                ProfileSheet.ExplainLang -> LANGUAGES.forEach { lang ->
                    OptionRow(
                        label = languageName(lang, strings),
                        selected = lang == explainLang,
                        onClick = { onExplainLang(lang) },
                    )
                }

                ProfileSheet.Theme -> Skins.all.forEach { skin ->
                    OptionRow(
                        label = strings["profile.skin.${skin.skinId}"],
                        selected = skin.skinId == skinId,
                        swatch = skin.colors.brand,
                        onClick = { onSkin(skin.skinId) },
                    )
                }
            }
        }
    }
}

/** 一行选项：当前项品牌色浅底 + 描边 + 勾；点选后由调用方写回设置并关闭面板。 */
@Composable
private fun OptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    swatch: Color? = null,
) {
    val t = LocalTokens.current
    val shape = RoundedCornerShape(t.radii.lg)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) t.colors.brandSoft else t.colors.card)
            .then(if (selected) Modifier.border(OPTION_BORDER, t.colors.brand, shape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = t.spacing.md, vertical = t.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
    ) {
        if (swatch != null) {
            Box(
                Modifier
                    .size(SWATCH_SIZE)
                    .clip(CircleShape)
                    .background(swatch),
            )
        }
        EText(
            text = label,
            modifier = Modifier.weight(1f),
            style = TextStyles.Body,
            color = if (selected) t.colors.brandInk else t.colors.ink,
            maxLines = 1,
        )
        if (selected) {
            EIcon(EIcons.Check, t.colors.brand, size = CHECK_SIZE)
        }
    }
}

private val LANGUAGES = listOf(Langs.ID, Langs.EN, Langs.ZH)
private val OPTION_BORDER = 2.dp
private val SWATCH_SIZE = 16.dp
private val CHECK_SIZE = 20.dp
