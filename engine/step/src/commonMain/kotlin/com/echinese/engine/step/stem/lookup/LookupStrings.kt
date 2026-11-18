package com.echinese.engine.step.stem.lookup

import com.echinese.core.designsystem.i18n.StringTable

/** 点字查词面板的界面文案；汉字、拼音、释义、组词都是内容数据，来自 DictionaryRepository。 */
object LookupStrings : StringTable {
    override val prefix = "lookup."
    override val id = mapOf(
        "lookup.words" to "Kata terkait",
        "lookup.add" to "Tambah ke kosakata saya",
        "lookup.added" to "Sudah ada di kosakata",
        "lookup.play_audio" to "Putar audio",
        "lookup.loading" to "Memuat…",
        "lookup.not_found" to "Kata tidak ditemukan",
    )
    override val en = mapOf(
        "lookup.words" to "Related words",
        "lookup.add" to "Add to my vocabulary",
        "lookup.added" to "Already in vocabulary",
        "lookup.play_audio" to "Play audio",
        "lookup.loading" to "Loading…",
        "lookup.not_found" to "Word not found",
    )
    override val zh = mapOf(
        "lookup.words" to "组词",
        "lookup.add" to "加入生词本",
        "lookup.added" to "已加入生词本",
        "lookup.play_audio" to "播放发音",
        "lookup.loading" to "加载中…",
        "lookup.not_found" to "未找到该字",
    )
}
