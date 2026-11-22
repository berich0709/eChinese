package com.echinese.core.data.settings

import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings

/**
 * 本机还没有保存过设置时的默认设置（Q-09）：
 * 界面语言跟随系统语言 [languageTag]（BCP 47 主标签），讲解语言默认同界面语言；
 * 中文界面用印尼语讲解（学习者是印尼人）。[base] 提供语言以外的其他默认值（例如演示包的当前课程）。
 */
fun firstRunSettings(languageTag: String, base: UserSettings = UserSettings()): UserSettings {
    val uiLang = uiLangForLanguageTag(languageTag)
    return base.copy(
        uiLang = uiLang,
        explainLang = if (uiLang == Langs.ZH) Langs.ID else uiLang,
    )
}

/** 系统语言主标签 → 支持的界面语言：zh / id / en，其余（含旧代码 in）用印尼语。 */
fun uiLangForLanguageTag(languageTag: String?): LangCode {
    val primary = languageTag?.trim()?.lowercase()?.substringBefore('-')?.substringBefore('_').orEmpty()
    return when (primary) {
        Langs.ZH -> Langs.ZH
        Langs.EN -> Langs.EN
        else -> Langs.ID
    }
}
