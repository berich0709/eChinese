package com.echinese.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.button.IconButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig
import com.echinese.feature.profile.me.OptionRow
import com.echinese.feature.profile.me.languageName

/** 语言面板内的两级：菜单与某个子项的选项列表。 */
private enum class LanguagePage(val titleKey: String) {
    Menu("profile.lang.title"),
    UiLang("profile.lang.ui"),
    ExplainLang("profile.lang.explain"),
    Pinyin("profile.lang.pinyin"),
}

/**
 * 「语言」二级菜单（designsystem 的 [BottomSheet]）：界面语言 / 讲解语言 / 拼音显示三行，
 * 每行带一句说明和当前值；点一行在同一面板内切到选项列表，顶部箭头回到菜单。
 *
 * 选中后只把新值交给调用方写设置：面板不关闭，设置流回推后菜单上的当前值随之更新；
 * 界面语言变了以后，整个面板的文案由 App 根重新提供的 LocalStrings 立刻切换。
 *
 * 选项来自服务端 AppConfig：界面语言 [uiLangs]、讲解语言 [explainLangs]，显示名取 [langNames]；
 * 列表里出现内置没有的语言（如 th）也能直接选，不再写死 id / en / zh。
 */
@Composable
internal fun LanguageMenuSheet(
    uiLang: LangCode,
    explainLang: LangCode,
    pinyinDisplay: String,
    onDismiss: () -> Unit,
    onUiLang: (LangCode) -> Unit,
    onExplainLang: (LangCode) -> Unit,
    onPinyinDisplay: (String) -> Unit,
    uiLangs: List<LangCode> = AppConfig().uiLangs,
    explainLangs: List<LangCode> = AppConfig().explainLangs,
    langNames: Map<LangCode, String> = AppConfig().langNames,
) {
    var page by remember { mutableStateOf(LanguagePage.Menu) }
    BottomSheet(onDismiss = onDismiss) {
        when (page) {
            LanguagePage.Menu -> LanguageMenu(
                uiLang = uiLang,
                explainLang = explainLang,
                pinyinDisplay = pinyinDisplay,
                langNames = langNames,
                onOpen = { page = it },
            )

            else -> LanguageOptions(
                page = page,
                uiLang = uiLang,
                explainLang = explainLang,
                pinyinDisplay = pinyinDisplay,
                uiLangs = uiLangs,
                explainLangs = explainLangs,
                langNames = langNames,
                onBack = { page = LanguagePage.Menu },
                onUiLang = { lang ->
                    onUiLang(lang)
                    page = LanguagePage.Menu
                },
                onExplainLang = { lang ->
                    onExplainLang(lang)
                    page = LanguagePage.Menu
                },
                onPinyinDisplay = { value ->
                    onPinyinDisplay(value)
                    page = LanguagePage.Menu
                },
            )
        }
    }
}

/** 菜单页：标题 + 三个带说明和当前值的行。 */
@Composable
private fun LanguageMenu(
    uiLang: LangCode,
    explainLang: LangCode,
    pinyinDisplay: String,
    langNames: Map<LangCode, String>,
    onOpen: (LanguagePage) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    val values = languageMenuValues(uiLang, explainLang, pinyinDisplay, strings, langNames)
    EText(
        text = strings[LanguagePage.Menu.titleKey],
        style = TextStyles.H2,
        color = t.colors.ink,
        maxLines = 1,
    )
    Spacer(Modifier.height(t.spacing.md))
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        LanguageMenuRow(
            title = strings[LanguagePage.UiLang.titleKey],
            description = strings["profile.lang.ui_desc"],
            value = values.uiLang,
            onClick = { onOpen(LanguagePage.UiLang) },
        )
        LanguageMenuRow(
            title = strings[LanguagePage.ExplainLang.titleKey],
            description = strings["profile.lang.explain_desc"],
            value = values.explainLang,
            onClick = { onOpen(LanguagePage.ExplainLang) },
        )
        LanguageMenuRow(
            title = strings[LanguagePage.Pinyin.titleKey],
            description = strings["profile.lang.pinyin_desc"],
            value = values.pinyinDisplay,
            onClick = { onOpen(LanguagePage.Pinyin) },
        )
    }
}

/** 菜单行：标题 + 灰色说明 + 右侧当前值 + 箭头。 */
@Composable
private fun LanguageMenuRow(
    title: String,
    description: String,
    value: String,
    onClick: () -> Unit,
) {
    val t = LocalTokens.current
    ECard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        borderColor = t.colors.line,
        radius = t.radii.xl,
        padding = PaddingValues(horizontal = t.spacing.lg, vertical = t.spacing.md),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MENU_ROW_GAP),
            ) {
                EText(
                    text = title,
                    style = TextStyles.Body.copy(fontWeight = FontWeight.Bold),
                    color = t.colors.ink,
                    maxLines = 1,
                )
                EText(
                    text = description,
                    style = TextStyles.Small,
                    color = t.colors.muted,
                    maxLines = 3,
                )
            }
            EText(
                text = value,
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 1,
            )
            EIcon(EIcons.ChevR, t.colors.muted, size = MENU_CHEVRON)
        }
    }
}

/** 选项页：顶部返回箭头 + 标题，下面是单选选项。 */
@Composable
private fun LanguageOptions(
    page: LanguagePage,
    uiLang: LangCode,
    explainLang: LangCode,
    pinyinDisplay: String,
    uiLangs: List<LangCode>,
    explainLangs: List<LangCode>,
    langNames: Map<LangCode, String>,
    onBack: () -> Unit,
    onUiLang: (LangCode) -> Unit,
    onExplainLang: (LangCode) -> Unit,
    onPinyinDisplay: (String) -> Unit,
) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            icon = EIcons.ChevL,
            contentDescription = strings["profile.lang.back"],
            onClick = onBack,
        )
        EText(
            text = strings[page.titleKey],
            modifier = Modifier.weight(1f),
            style = TextStyles.H2,
            color = t.colors.ink,
            align = TextAlign.Center,
            maxLines = 1,
        )
        Spacer(Modifier.size(HEADER_ACTION_SIZE))
    }
    Spacer(Modifier.height(t.spacing.sm))
    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
        when (page) {
            LanguagePage.UiLang -> uiLangs.filter { it.isNotBlank() }.distinct().forEach { lang ->
                OptionRow(
                    label = languageName(lang, langNames),
                    selected = lang == uiLang,
                    onClick = { onUiLang(lang) },
                )
            }

            LanguagePage.ExplainLang -> explainLangs.filter { it.isNotBlank() }.distinct().forEach { lang ->
                OptionRow(
                    label = languageName(lang, langNames),
                    selected = lang == explainLang,
                    onClick = { onExplainLang(lang) },
                )
            }

            LanguagePage.Pinyin -> PinyinDisplay.entries.forEach { mode ->
                OptionRow(
                    label = strings[mode.labelKey],
                    selected = mode == PinyinDisplay.from(pinyinDisplay),
                    onClick = { onPinyinDisplay(mode.value) },
                )
            }

            LanguagePage.Menu -> Unit
        }
    }
}

/** 拼音显示设置（与 UserSettings.pinyinDisplay 的三个字符串一致）。 */
internal enum class PinyinDisplay(val value: String, val labelKey: String) {
    All("all", "profile.lang.pinyin.all"),
    NewWords("new_words", "profile.lang.pinyin.new_words"),
    Off("off", "profile.lang.pinyin.off"),
    ;

    companion object {
        /** 未知值按默认档位（new_words）处理，界面不崩。 */
        fun from(value: String): PinyinDisplay = entries.firstOrNull { it.value == value } ?: NewWords
    }
}

/** 语言菜单三行右侧显示的当前值；随设置和界面语言变化。 */
internal data class LanguageMenuValues(
    val uiLang: String,
    val explainLang: String,
    val pinyinDisplay: String,
)

internal fun languageMenuValues(
    uiLang: LangCode,
    explainLang: LangCode,
    pinyinDisplay: String,
    strings: Strings,
    langNames: Map<LangCode, String> = AppConfig().langNames,
): LanguageMenuValues = LanguageMenuValues(
    uiLang = languageName(uiLang, langNames),
    explainLang = languageName(explainLang, langNames),
    pinyinDisplay = strings[PinyinDisplay.from(pinyinDisplay).labelKey],
)

private val MENU_ROW_GAP = 2.dp
private val MENU_CHEVRON = 18.dp

/** 与 designsystem 的 IconButton 同宽，让选项页标题保持在面板正中。 */
private val HEADER_ACTION_SIZE = 40.dp
