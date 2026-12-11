package com.echinese.core.data.learn

import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText

/*
 * 课程文档里没有直接给出、但播放必须有的内容文案：
 * - 环节没有标题时的「第 N 部分」；
 * - 讲解 / 音频组件的兜底标题；
 * - 题干 instruction.key 形式的标准作答说明（后端 player-helpers.ts / i18n：平台标准说明在平台层翻译）。
 *
 * 这些是内容数据，不是界面文案；放三语是为了课程内容换语言时不用改代码。
 * 后端还没有公开的标准说明目录（docs/modules/teaching/course-editor-v3-phase1.md：尚无说明目录），
 * 这里收录后端仓库里实际出现过的 key；不认识的 key 返回 null（题干不显示说明，不崩溃）。
 */
internal object LearnLabels {

    /** 环节没有标题时的占位：第 N 部分。 */
    fun section(index: Int): LocalizedText = LocalizedText.of(
        Langs.ID to "Bagian $index",
        Langs.EN to "Part $index",
        Langs.ZH to "第 $index 部分",
    )

    /** 讲解组件没有标题时的兜底标题。 */
    val Explain: LocalizedText = LocalizedText.of(
        Langs.ID to "Penjelasan",
        Langs.EN to "Explanation",
        Langs.ZH to "讲解",
    )

    /** 只有音频、没有 transcript 时的兜底标题。 */
    val Listening: LocalizedText = LocalizedText.of(
        Langs.ID to "Dengarkan",
        Langs.EN to "Listen",
        Langs.ZH to "听一听",
    )

    /** 视频组件没有标题时的兜底标题。 */
    val Video: LocalizedText = LocalizedText.of(
        Langs.ID to "Video",
        Langs.EN to "Video",
        Langs.ZH to "视频",
    )

    /** 只有图片、没有图注 / 替代说明时的兜底标题。 */
    val Picture: LocalizedText = LocalizedText.of(
        Langs.ID to "Lihat gambar",
        Langs.EN to "Look at the picture",
        Langs.ZH to "看图",
    )

    /** 平台标准作答说明：后端 player-helpers.ts 只把 key 交给 i18n，实际目录仍未定；收录仓库里出现过的 key。 */
    private val instructions: Map<String, LocalizedText> = mapOf(
        "stem.choose" to chooseOne(),
        "stem.choice.single" to chooseOne(),
        "choice.pick" to chooseOne(),
        "instruction.choose" to chooseOne(),
        "answer.choice.single" to chooseOne(),
        "stem.input" to LocalizedText.of(
            Langs.ID to "Ketik jawabanmu",
            Langs.EN to "Type your answer",
            Langs.ZH to "输入答案",
        ),
        "stem.judge" to LocalizedText.of(
            Langs.ID to "Benar atau salah?",
            Langs.EN to "True or false?",
            Langs.ZH to "判断对错",
        ),
        "instruction.match" to LocalizedText.of(
            Langs.ID to "Pasangkan yang sesuai",
            Langs.EN to "Match the pairs",
            Langs.ZH to "把左右两边配对",
        ),
    )

    fun instruction(key: String): LocalizedText? = instructions[key.trim()]

    private fun chooseOne(): LocalizedText = LocalizedText.of(
        Langs.ID to "Pilih jawaban yang benar",
        Langs.EN to "Choose the correct answer",
        Langs.ZH to "选出正确答案",
    )
}
