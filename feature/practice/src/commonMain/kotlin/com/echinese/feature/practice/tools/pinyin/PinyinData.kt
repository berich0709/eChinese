package com.echinese.feature.practice.tools.pinyin

/** 拼音表的三类内容（原型 #s-practice 的「工具」入口小字：声调、声母、韵母）。 */
enum class PinyinSection { Tone, Initial, Final }

/** 韵母的三个教学分组；分组标题是界面文案，键在 ToolsStrings。 */
enum class FinalGroup { Simple, Compound, Nasal }

/**
 * 拼音表的一格：[display] 是格子上的写法，[spoken] + [tone] 决定点读音轨。
 * 显示与发音可能不同：韵母 i / u / ü 单独成音节时按拼音正字法写作 yi / wu / yu；
 * 声母按教学读音配第一声（b → bo、zh → zhi …），四个声调以 ma 为例。
 */
data class PinyinCell(
    val id: String,
    val display: String,
    val spoken: String,
    val tone: Int,
    val section: PinyinSection,
    val group: FinalGroup? = null,
) {
    /** 点读音轨：media/pinyin/<音节><声调>.m4a，如 ma1、bo1。 */
    val audioUrl: String get() = pinyinAudioUrl(spoken, tone)
}

/** 点读音轨在资源包里的目录。 */
const val PINYIN_AUDIO_DIR = "media/pinyin"

/**
 * 生成点读音轨的相对路径：<音节><声调数字>.m4a，声调 1–4（拼音表不含轻声）。
 * 例：ma + 3 → media/pinyin/ma3.m4a。
 */
fun pinyinAudioUrl(syllable: String, tone: Int): String {
    require(tone in 1..4) { "tone must be 1..4: $tone" }
    return "$PINYIN_AUDIO_DIR/$syllable$tone.m4a"
}

/**
 * 拼音表固定的教学数据（不是界面文案）：4 个声调、21 个声母、24 个韵母（单 6 / 复 9 / 鼻 9）。
 * 韵母按小学拼音教学的 24 韵母表分组；声母是标准的 21 个（不含 y、w）。
 */
object PinyinData {
    /** 声调：以 ma 为例，四声各一格。 */
    val tones: List<PinyinCell> = listOf(
        PinyinCell("tone1", "mā", "ma", 1, PinyinSection.Tone),
        PinyinCell("tone2", "má", "ma", 2, PinyinSection.Tone),
        PinyinCell("tone3", "mǎ", "ma", 3, PinyinSection.Tone),
        PinyinCell("tone4", "mà", "ma", 4, PinyinSection.Tone),
    )

    /** 21 个声母，按传统顺序；读音是教学音节（bo、po、mo…），第一声。 */
    val initials: List<PinyinCell> = listOf(
        initialCell("b", "bo"), initialCell("p", "po"), initialCell("m", "mo"), initialCell("f", "fo"),
        initialCell("d", "de"), initialCell("t", "te"), initialCell("n", "ne"), initialCell("l", "le"),
        initialCell("g", "ge"), initialCell("k", "ke"), initialCell("h", "he"),
        initialCell("j", "ji"), initialCell("q", "qi"), initialCell("x", "xi"),
        initialCell("zh", "zhi"), initialCell("ch", "chi"), initialCell("sh", "shi"), initialCell("r", "ri"),
        initialCell("z", "zi"), initialCell("c", "ci"), initialCell("s", "si"),
    )

    /** 单韵母 6 个：a o e i u ü。 */
    private val simpleFinals: List<PinyinCell> = listOf(
        finalCell("a", "a", "a", FinalGroup.Simple),
        finalCell("o", "o", "o", FinalGroup.Simple),
        finalCell("e", "e", "e", FinalGroup.Simple),
        finalCell("i", "i", "yi", FinalGroup.Simple),
        finalCell("u", "u", "wu", FinalGroup.Simple),
        finalCell("ü", "ü", "yu", FinalGroup.Simple),
    )

    /** 复韵母 9 个：ai ei ui ao ou iu ie üe er。 */
    private val compoundFinals: List<PinyinCell> = listOf(
        finalCell("ai", "ai", "ai", FinalGroup.Compound),
        finalCell("ei", "ei", "ei", FinalGroup.Compound),
        finalCell("ui", "ui", "wei", FinalGroup.Compound),
        finalCell("ao", "ao", "ao", FinalGroup.Compound),
        finalCell("ou", "ou", "ou", FinalGroup.Compound),
        finalCell("iu", "iu", "you", FinalGroup.Compound),
        finalCell("ie", "ie", "ye", FinalGroup.Compound),
        finalCell("üe", "üe", "yue", FinalGroup.Compound),
        finalCell("er", "er", "er", FinalGroup.Compound),
    )

    /** 鼻韵母 9 个：an en in un ün ang eng ing ong。 */
    private val nasalFinals: List<PinyinCell> = listOf(
        finalCell("an", "an", "an", FinalGroup.Nasal),
        finalCell("en", "en", "en", FinalGroup.Nasal),
        finalCell("in", "in", "yin", FinalGroup.Nasal),
        finalCell("un", "un", "wen", FinalGroup.Nasal),
        finalCell("ün", "ün", "yun", FinalGroup.Nasal),
        finalCell("ang", "ang", "ang", FinalGroup.Nasal),
        finalCell("eng", "eng", "eng", FinalGroup.Nasal),
        finalCell("ing", "ing", "ying", FinalGroup.Nasal),
        finalCell("ong", "ong", "ong", FinalGroup.Nasal),
    )

    /** 韵母按 单 → 复 → 鼻 排列。 */
    val finalGroups: Map<FinalGroup, List<PinyinCell>> = linkedMapOf(
        FinalGroup.Simple to simpleFinals,
        FinalGroup.Compound to compoundFinals,
        FinalGroup.Nasal to nasalFinals,
    )

    /** 24 个韵母（保持分组顺序）。 */
    val finals: List<PinyinCell> = finalGroups.values.flatten()

    /** 某一组的韵母。 */
    fun finalsOf(group: FinalGroup): List<PinyinCell> = finalGroups.getValue(group)

    /** 某个分段的全部格子。 */
    fun cells(section: PinyinSection): List<PinyinCell> = when (section) {
        PinyinSection.Tone -> tones
        PinyinSection.Initial -> initials
        PinyinSection.Final -> finals
    }

    private fun initialCell(display: String, spoken: String) =
        PinyinCell("initial-$display", display, spoken, 1, PinyinSection.Initial)

    private fun finalCell(id: String, display: String, spoken: String, group: FinalGroup) =
        PinyinCell("final-$id", display, spoken, 1, PinyinSection.Final, group)
}
