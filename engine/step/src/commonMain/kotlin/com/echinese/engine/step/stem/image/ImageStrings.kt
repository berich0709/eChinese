package com.echinese.engine.step.stem.image

import com.echinese.core.designsystem.i18n.StringTable

/** 图片题干 / 图片选项的界面文案（无图片时的无障碍描述）。 */
object ImageStrings : StringTable {
    override val prefix = "image."
    override val id = mapOf(
        "image.option" to "Gambar pilihan",
        "image.stem" to "Gambar soal",
        "image.unavailable" to "Gambar tidak tersedia",
    )
    override val en = mapOf(
        "image.option" to "Answer image",
        "image.stem" to "Question image",
        "image.unavailable" to "Image unavailable",
    )
    override val zh = mapOf(
        "image.option" to "选项图片",
        "image.stem" to "题目图片",
        "image.unavailable" to "图片不可用",
    )
}
