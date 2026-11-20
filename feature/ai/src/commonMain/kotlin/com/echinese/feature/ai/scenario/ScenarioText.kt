package com.echinese.feature.ai.scenario

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.i18n.LocalStrings

/*
 * 情景对话取文案：优先用 shell 注册的文案表（插件注册后和别的模块一致，可被设置覆盖），
 * 未注册时回退到本包的 [ScenarioStrings]，保证 AI-03 的允许路径不包含 Plugins.kt 时界面也不是键名。
 */

@Composable
internal fun scenarioString(key: String): String {
    val strings = LocalStrings.current
    val registered = strings[key]
    if (registered != key) return registered
    return ScenarioStrings.forLang(strings.lang)[key] ?: key
}

@Composable
internal fun scenarioFormat(key: String, vararg args: Any): String {
    val template = scenarioString(key)
    return args.foldIndexed(template) { index, acc, arg -> acc.replace("{$index}", arg.toString()) }
}
