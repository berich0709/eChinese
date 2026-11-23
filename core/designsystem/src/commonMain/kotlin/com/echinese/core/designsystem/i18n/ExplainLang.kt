package com.echinese.core.designsystem.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs

/**
 * 讲解语言（设置里的 explainLang，默认印尼语）。
 * 内容的翻译——释义、例句译文、语法讲解、常错说明、题目译文——一律按它取；
 * 界面文案仍按 [LocalStrings] 的语言。题目引擎里插件走 StepHost.explainLang，页面里用这个（缺陷 B-8）。
 * 由 ETheme 提供；没有主题时退回印尼语。
 */
val LocalExplainLang = staticCompositionLocalOf<LangCode> { Langs.ID }
