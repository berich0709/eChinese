package com.echinese.feature.practice.studyroom

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.echinese.core.designsystem.components.shelf.BookFilterUi
import com.echinese.core.designsystem.components.shelf.BookPageUi
import com.echinese.core.designsystem.components.shelf.BookRowUi
import com.echinese.core.designsystem.components.shelf.BookTabUi
import com.echinese.core.designsystem.components.shelf.BookTemplate
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.studyroom.BookSpec

/*
 * 书内页的数据 → 书的统一模板（designsystem 的 BookPageUi）。
 * 模板不认识业务，字符串全部在这里按当前界面语言 / 讲解语言拼好；界面只读算好的结果。
 */

/**
 * 书页的公共壳：把算好的数据交给 [BookTemplate]，返回按钮的名字取自文案表。
 * [onPoint] 是点列表行的回调（去考点详情），[onTab] / [onFilter] 是章节与筛选，
 * [onExpand] / [rowExtra] 是列表行的展开动作与展开后的内容（B-7 的错题本 AI 插槽）。
 * [search] / [body] / [showPractice] 透传给模板：词典加搜索框，拼音表、汉字表用自定义主体并隐藏底栏。
 */
@Composable
internal fun BookTemplatePage(
    book: BookSpec,
    caption: String,
    progress: Float?,
    rows: List<BookRowData>,
    practiceCount: Int,
    onBack: () -> Unit,
    onPractice: () -> Unit,
    onPoint: (String) -> Unit,
    tabs: List<BookTabUi> = emptyList(),
    filters: List<BookFilterUi> = emptyList(),
    onTab: (String) -> Unit = {},
    onFilter: (String) -> Unit = {},
    onExpand: (String) -> Unit = {},
    rowExtra: (@Composable (String) -> Unit)? = null,
    headerExtra: (@Composable () -> Unit)? = null,
    search: (@Composable () -> Unit)? = null,
    body: (@Composable () -> Unit)? = null,
    showPractice: Boolean = true,
    emptyText: String? = null,
) {
    val s = LocalStrings.current
    BookTemplate(
        page = bookPageUi(
            book = book,
            caption = caption,
            progress = progress,
            rows = rows,
            practiceCount = practiceCount,
            tabs = tabs,
            filters = filters,
            emptyText = emptyText,
        ),
        backLabel = s["studyroom.book.back"],
        onBack = onBack,
        onPractice = onPractice,
        onRow = onPoint,
        onTab = onTab,
        onFilter = onFilter,
        search = search,
        body = body,
        showPractice = showPractice,
        onRowExpand = onExpand,
        rowExtra = rowExtra,
        headerExtra = headerExtra,
    )
}

/**
 * 把一本书的数据拼成模板要的整页：书名、说明、进度、章节、筛选、行、底部「练这些 · n」。
 * 行里的「拼音 · 释义」「第 n 课学过 / 会学」都在这里本地化；[practiceCount] 为 0 时底部按钮置灰。
 */
@Composable
internal fun bookPageUi(
    book: BookSpec,
    caption: String,
    progress: Float?,
    rows: List<BookRowData>,
    practiceCount: Int,
    tabs: List<BookTabUi> = emptyList(),
    filters: List<BookFilterUi> = emptyList(),
    emptyText: String? = null,
): BookPageUi {
    val s = LocalStrings.current
    val lang = s.lang
    val explain = LocalExplainLang.current
    return remember(book, caption, progress, rows, practiceCount, tabs, filters, lang, explain, emptyText) {
        val title = book.title[lang]
        BookPageUi(
            title = title,
            coverTitle = title,
            coverTone = coverTone(book.tone),
            caption = caption,
            progress = progress,
            tabs = tabs,
            filters = filters,
            rows = rows.map { row ->
                BookRowUi(
                    id = row.id,
                    hanzi = row.hanzi,
                    meta = row.meta ?: listOf(row.pinyin, row.meaning[explain])
                        .filter { it.isNotBlank() }
                        .joinToString(META_SEPARATOR),
                    note = lessonNote(row, s),
                    tag = row.tagKey?.let { s[it] },
                    tagTone = row.tagTone,
                    mastery = row.mastery.toFloat(),
                    weak = row.weak,
                    header = row.header,
                    wide = row.wide,
                    expandLabel = when {
                        row.expanded -> s["studyroom.book.collapse"]
                        row.expandable -> s["studyroom.book.expand"]
                        else -> null
                    },
                    expanded = row.expanded,
                )
            },
            emptyText = emptyText ?: s["studyroom.book.empty"],
            practiceText = s.format("studyroom.book.practice", practiceCount),
            practiceEnabled = practiceCount > 0,
        )
    }
}

/** 所属课的小字：学过的课写「第 n 课学过」，还没学的写「会学」；找不到所属课时不显示。 */
internal fun lessonNote(row: BookRowData, strings: Strings): String? = row.lessonOrder?.let { order ->
    strings.format(
        if (row.lessonLearned) "studyroom.book.lesson_learned" else "studyroom.book.lesson_upcoming",
        order,
    )
}
