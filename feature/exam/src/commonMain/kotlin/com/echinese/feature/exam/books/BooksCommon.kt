package com.echinese.feature.exam.books

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.shelf.CoverTone
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.feature.exam.prep.PrepStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/*
 * 训练书（书房训练层的题型专项、模考）共用的取数与排版辅助。
 *
 * 两本书的 BookType 由 feature:exam 实现（不能依赖 feature:practice），书架配置里的 BookSpec.id
 * 与内置默认书架一致；数据一律走 Repositories，纯计算函数由 commonTest 直接覆盖。
 */

/** 题型专项书的类型 / 默认书 id（StudyRoomConfig.DEFAULT）。 */
internal const val DRILLS_BOOK_TYPE = "drills"

/** 模考书的类型 / 默认书 id（StudyRoomConfig.DEFAULT）。 */
internal const val PAPERS_BOOK_TYPE = "papers"

/**
 * 书的封面色：BookSpec.tone → 封面四色；不认识的值按墨色（原型 inkc），不崩溃。
 * 与书房书架使用同一套映射（feature:practice 的 coverTone），因为跨模块不能引用，这里保留一份。
 */
internal fun bookCoverTone(tone: String): CoverTone = when (tone.lowercase()) {
    "red" -> CoverTone.Red
    "green" -> CoverTone.Green
    "ochre" -> CoverTone.Ochre
    else -> CoverTone.Ink
}

/**
 * 书的界面文案：BookType.status 是挂起函数，拿不到 LocalStrings，所以按当前界面语言重建一份
 * 只含训练书与备考文案的 [Strings]，并叠加服务端下发的文案覆盖（取不到时忽略）。
 */
internal suspend fun booksStrings(repos: Repositories): Strings {
    val lang = repos.settings.settings.value.uiLang
    val overrides = try {
        repos.strings.strings(lang).first()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }
    return Strings(lang, listOf(BooksStrings, PrepStrings), overrides)
}

/** 书的标题（数据里的 LocalizedText，按当前界面语言回退）。 */
internal fun bookTitle(book: BookSpec, strings: Strings): String = book.title[strings.lang]
