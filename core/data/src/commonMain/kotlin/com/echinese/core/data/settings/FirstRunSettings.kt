package com.echinese.core.data.settings

import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.config.AppConfig

/**
 * 本机还没有保存过设置时的默认设置（Q-09）：
 * 界面语言跟随系统语言 [languageTag]（BCP 47 主标签），讲解语言默认同界面语言；
 * 中文界面用印尼语讲解（学习者是印尼人）。[base] 提供语言以外的其他默认值（例如演示包的当前课程）。
 *
 * [uiLangs] 是服务端 AppConfig 下发的可用界面语言（需求池 14）：调用方传入后，首次启动只接受
 * 列表里的语言——系统语言不在列表里时用列表中的印尼语（有的话），否则用第一个。服务端新增语言
 * （如 th）后，泰国设备把列表传进来就能直接落到泰语，不需要发版。
 *
 * 皮肤用服务端 AppConfig 的 [defaultSkin]（需求池 22）：换地区默认皮肤不发版。
 * 这里不校验皮肤 id，内置皮肤与 skinThemes 都没有时由 Skins.resolve 回退默认皮肤。
 */
fun firstRunSettings(
    languageTag: String,
    base: UserSettings = UserSettings(),
    uiLangs: List<LangCode> = AppConfig().uiLangs,
    defaultSkin: String = AppConfig().defaultSkin,
): UserSettings {
    val uiLang = uiLangForLanguageTag(languageTag, uiLangs)
    return base.copy(
        uiLang = uiLang,
        explainLang = if (uiLang == Langs.ZH) Langs.ID else uiLang,
        skinId = defaultSkin,
    )
}

/**
 * 系统语言主标签 → 可用的界面语言。
 *
 * 规则：zh / en / id（含旧代码 in）先按内置代码匹配；其他主标签直接看作语言代码，
 * 服务端列表里恰好有它（例如 th）就用它。匹配结果不在 [uiLangs] 里、或系统语言不认识时，
 * 优先回退印尼语，再回退列表第一个；列表为空时回退印尼语（不出现空白的界面语言）。
 */
fun uiLangForLanguageTag(
    languageTag: String?,
    uiLangs: List<LangCode> = AppConfig().uiLangs,
): LangCode {
    val supported = uiLangs.filter { it.isNotBlank() }.distinct()
    if (supported.isEmpty()) return Langs.ID
    val primary = languageTag?.trim()?.lowercase()?.substringBefore('-')?.substringBefore('_').orEmpty()
    val matched = when (primary) {
        Langs.ZH -> Langs.ZH
        Langs.EN -> Langs.EN
        Langs.ID, LEGACY_ID_TAG -> Langs.ID
        else -> primary.takeIf { it.isNotBlank() }
    }
    return when {
        matched != null && matched in supported -> matched
        Langs.ID in supported -> Langs.ID
        else -> supported.first()
    }
}

/** 印尼语的旧 ISO 639 代码（旧系统会返回 in）。 */
private const val LEGACY_ID_TAG = "in"
