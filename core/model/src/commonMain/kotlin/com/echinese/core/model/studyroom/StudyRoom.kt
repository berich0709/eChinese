package com.echinese.core.model.studyroom

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.study.Purpose
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * 书房（产品设计 v1，docs/sop/19 第 05 节）：三层书架，每本书是一个模块。
 * 哪些书、放在哪层、给谁看由后端配置（[StudyRoomConfig]）；书的「类型」由客户端插件实现（designsystem slot 的 BookType）。
 */
@Serializable
enum class ShelfKind {
    /** 积累：用户自己学出来的（错题本、生词本、收藏）。 */
    @SerialName("accumulate") Accumulate,
    /** 资料：拿来查的（考纲、词典、拼音表、汉字表）。 */
    @SerialName("reference") Reference,
    /** 训练：拿来做的（题型专项、模考、定级）。 */
    @SerialName("training") Training,
}

/**
 * 一本书。[type] 对应一个 BookType 插件（mistakes / words / favorites / syllabus / dictionary / pinyin / hanzi / drills / papers / placement…），
 * 客户端不认识的类型不显示。[tone]：封面色 red / green / ink / ochre。[params]：交给插件的参数（例如考纲的级别）。
 * [purposes] 为空表示所有学习目的都显示；[minLevel]..[maxLevel] 是适用的 HSK 级别（0 = 零基础）。
 */
@Serializable
data class BookSpec(
    val id: String,
    val type: String,
    val shelf: ShelfKind,
    val title: LocalizedText,
    val tone: String = "ink",
    val params: JsonObject = JsonObject(emptyMap()),
    val purposes: List<String> = emptyList(),
    val minLevel: Int = 0,
    val maxLevel: Int = 9,
    val order: Int = 0,
)

/** 书房配置（后端下发；未就绪前用 [DEFAULT]）。 */
@Serializable
data class StudyRoomConfig(val books: List<BookSpec> = emptyList()) {
    /** 这个人能看到的书：按目的和级别过滤，每层按 [BookSpec.order] 排序。 */
    fun booksFor(purpose: String, level: Int): List<BookSpec> =
        books.filter { (it.purposes.isEmpty() || purpose in it.purposes) && level in it.minLevel..it.maxLevel }
            .sortedWith(compareBy({ it.shelf.ordinal }, { it.order }))

    companion object {
        private fun t(id: String, en: String, zh: String) = LocalizedText(mapOf("id" to id, "en" to en, "zh" to zh))
        private val EXAM = listOf(Purpose.EXAM)

        /** 内置默认书架（sop/19 第 05 节的表）；后端配置到位后只作为离线兜底。 */
        val DEFAULT = StudyRoomConfig(
            listOf(
                BookSpec("mistakes", "mistakes", ShelfKind.Accumulate, t("Buku salah", "Mistakes", "错题本"), "red", order = 0),
                BookSpec("words", "words", ShelfKind.Accumulate, t("Buku kosakata", "My words", "生词本"), "green", order = 1),
                BookSpec("favorites", "favorites", ShelfKind.Accumulate, t("Favorit", "Saved", "收藏"), "ink", order = 2),
                BookSpec("syllabus", "syllabus", ShelfKind.Reference, t("Silabus HSK", "HSK syllabus", "HSK 考纲"), "green", purposes = EXAM, minLevel = 1, order = 0),
                BookSpec("dictionary", "dictionary", ShelfKind.Reference, t("Kamus", "Dictionary", "词典"), "ochre", order = 1),
                BookSpec("pinyin", "pinyin", ShelfKind.Reference, t("Tabel pinyin", "Pinyin chart", "拼音表"), "ink", order = 2),
                BookSpec("hanzi", "hanzi", ShelfKind.Reference, t("Daftar hanzi", "Characters", "汉字表"), "red", purposes = listOf(Purpose.HERITAGE), order = 3),
                BookSpec("drills", "drills", ShelfKind.Training, t("Latihan tipe soal", "Question types", "题型专项"), "ink", purposes = EXAM, minLevel = 1, order = 0),
                BookSpec("papers", "papers", ShelfKind.Training, t("Ujian simulasi", "Mock exams", "模考"), "red", purposes = EXAM, minLevel = 1, order = 1),
                BookSpec("placement", "placement", ShelfKind.Training, t("Tes penempatan", "Placement test", "定级测试"), "ochre", order = 2),
            ),
        )
    }
}
