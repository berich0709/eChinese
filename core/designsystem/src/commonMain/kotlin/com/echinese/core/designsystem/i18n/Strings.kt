package com.echinese.core.designsystem.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs

/**
 * 一个模块的界面文案表。每个模块自带一张（键名以 [prefix] 开头，如 "learn."），由 shell 统一注册；
 * 这样做任何板块、题型都不需要改别的模块。三种语言的键必须一致（用 [assertComplete] 在单测里检查）。
 * 只放界面文案；释义、例句、课程标题是内容，来自数据，跟随讲解语言。
 */
interface StringTable {
    val prefix: String
    val id: Map<String, String>
    val en: Map<String, String>
    val zh: Map<String, String>

    /**
     * 内置三语之外的语言（如 th / vi），键 = 语言代码。默认空：新语言不靠内置，靠服务端下发的
     * [Strings] overrides（需求池 14）；这里留给以后想把某种语言打进包里的情况。
     */
    val extra: Map<LangCode, Map<String, String>> get() = emptyMap()

    /** 该语言的文案；没有这种语言时返回空表，由 [Strings] 按回退链补（不再默认落到印尼语）。 */
    fun forLang(lang: LangCode): Map<String, String> = when (lang) {
        Langs.ID -> id
        Langs.EN -> en
        Langs.ZH -> zh
        else -> extra[lang].orEmpty()
    }
}

/**
 * 合并后的文案。查不到的键按「当前语言 → 印尼语 → 英语 → 键名本身」回退，绝不崩溃。
 * [overrides] 是服务端下发的本语言文案（UiStringsRepository）：覆盖内置、也可以是内置没有的新语言——
 * 所以界面语言列表可以来自 AppConfig.uiLangs，不受内置三语限制。
 */
@Immutable
class Strings(val lang: LangCode, tables: List<StringTable>, overrides: Map<String, String> = emptyMap()) {
    private val current: Map<String, String> = tables.fold(emptyMap<String, String>()) { acc, t -> acc + t.forLang(lang) } + overrides
    private val fallbacks: List<Map<String, String>> = Langs.FALLBACK.map { l -> tables.fold(emptyMap()) { acc, t -> acc + t.forLang(l) } }

    operator fun get(key: String): String = current[key] ?: fallbacks.firstNotNullOfOrNull { it[key] } ?: key

    /** 带参数的文案：「{0} hari lagi」→ format(key, 114) */
    fun format(key: String, vararg args: Any): String =
        args.foldIndexed(get(key)) { i, acc, a -> acc.replace("{$i}", a.toString()) }

    companion object {
        val Empty = Strings(Langs.ID, emptyList())
    }
}

val LocalStrings = staticCompositionLocalOf { Strings.Empty }

/** 组合函数里取文案的简写：str("ds.check") */
@Composable
fun str(key: String): String = LocalStrings.current[key]

/** 单测用：检查一张文案表三种语言的键完全一致、键名都带前缀、没有空值。返回问题列表（为空表示完整）。 */
fun StringTable.problems(): List<String> {
    val keys = listOf("id" to id, "en" to en, "zh" to zh)
    val all = keys.flatMap { it.second.keys }.toSet()
    return keys.flatMap { (lang, map) ->
        (all - map.keys).map { "$lang 缺少 $it" } + map.filterValues { it.isBlank() }.keys.map { "$lang 的 $it 为空" }
    } + all.filterNot { it.startsWith(prefix) }.map { "$it 没有以 $prefix 开头" }
}
