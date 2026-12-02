package com.echinese.feature.practice.studyroom

import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.components.basic.ChipTone
import com.echinese.core.designsystem.components.shelf.CoverTone
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.study.LessonProgress
import com.echinese.core.model.study.LessonStatus
import com.echinese.core.model.study.Purpose
import com.echinese.core.model.studyroom.BookSpec
import com.echinese.core.model.studyroom.ShelfKind
import com.echinese.core.model.syllabus.KnowledgePoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first

/*
 * 书房（docs/sop/19 第 05 节）的领域逻辑：书架的切分、书架封面的配色、书桌推荐规则、书内页的行。
 *
 * 纯函数 + 两个只读仓库的辅助函数，单测直接覆盖：
 * - 一层书架最多 3 本（原型 .shelf 的 repeat(3,1fr)），更多的书由「全部」在同页展开；
 * - 客户端没有注册 BookType 的书（B-2 / B-3 才做）不显示，空的层不显示；
 * - 书桌只推荐一件事：到期 + 错题 > 0 → 复习；考级目的 → 最弱题型；其余 → 生词本；
 * - 书内页每行：汉字 / 拼音 · 释义 / 第 n 课学过还是会学 / 掌握度（与知识库同一套掌握度）。
 */

/** 一层书架一行最多几本（原型 .shelf 的 repeat(3,1fr)）。 */
internal const val BOOKS_PER_SHELF = 3

/** 薄弱线下沿（与知识库一致）：掌握度低于它算薄弱。 */
internal const val WEAK_LIMIT = 0.5

/** 掌握线（与 KnowledgeState.mastered 一致）。 */
internal const val MASTERED_LIMIT = 0.8

/** 积累层三本书的 id（= StudyRoomConfig.DEFAULT 里的 BookSpec.id）。 */
internal const val MISTAKES_BOOK_ID = "mistakes"
internal const val WORDS_BOOK_ID = "words"
internal const val FAVORITES_BOOK_ID = "favorites"

/** 拼音与释义之间的分隔符（不是界面文案，是内容的排版分隔）。 */
internal const val META_SEPARATOR = " · "

/** 多个读音之间的分隔符（与知识库一致）。 */
internal const val PINYIN_SEPARATOR = " / "

/** 没有目标、也没有课程时的兜底级别。 */
internal const val DEFAULT_LEVEL = 1

/** 一层书架：哪一层 + 这一层要显示的书（已经过滤掉客户端不支持的类型）。 */
internal data class ShelfSection(val kind: ShelfKind, val books: List<BookSpec>)

/**
 * 书架的切分：按 [ShelfKind] 的顺序（积累 → 资料 → 训练）分组，丢掉 [types] 里没有对应 BookType 的书，
 * 空的层不出现。[specs] 一般是 [com.echinese.core.model.studyroom.StudyRoomConfig.booksFor] 的结果。
 */
internal fun shelfSections(specs: List<BookSpec>, types: Set<String>): List<ShelfSection> =
    ShelfKind.entries.mapNotNull { kind ->
        val books = specs.filter { spec -> spec.shelf == kind && spec.type in types }
        if (books.isEmpty()) null else ShelfSection(kind, books)
    }

/** BookSpec.tone → 封面色；不认识的值按墨色（原型 inkc），不崩溃。 */
internal fun coverTone(tone: String): CoverTone = when (tone.lowercase()) {
    "red" -> CoverTone.Red
    "green" -> CoverTone.Green
    "ochre" -> CoverTone.Ochre
    else -> CoverTone.Ink
}

/** 书桌推荐的去处（本卡只实现这三种，不认识的配置不会出现在这里）。 */
internal sealed interface DeskTarget {
    /** 复习题组（[count] = 去重后的题数）；[source] 是到期（due）还是只有错题（wrong）。 */
    data class Review(val count: Int, val source: String = REVIEW_SOURCE_DUE) : DeskTarget

    /** 最弱题型的专项练习；级别 = 目标级别（没有目标时为当前课程级别）。 */
    data class Drills(val level: Int) : DeskTarget

    /** 打开一本书（本卡只有生词本会被推荐到）。 */
    data class Book(val bookId: String) : DeskTarget
}

/**
 * 书桌推荐（本地兜底，后端以后下发 `desk.recommend`）：
 * 有到期题 → 「复习 n 题」（due）；只有错题 → 复习错题（wrong）；都没有时考级目的 → 最弱题型专项，
 * 否则打开生词本。与学习页单元末尾的复习节点同一口径：n = 到期与错题去重后的题数。
 */
internal fun deskTarget(dueIds: Set<String>, wrongIds: Set<String>, purpose: String, level: Int): DeskTarget {
    val reviewCount = (dueIds + wrongIds).size
    return when {
        dueIds.isNotEmpty() -> DeskTarget.Review(reviewCount, REVIEW_SOURCE_DUE)
        wrongIds.isNotEmpty() -> DeskTarget.Review(reviewCount, REVIEW_SOURCE_WRONG)
        purpose == Purpose.EXAM -> DeskTarget.Drills(level)
        else -> DeskTarget.Book(WORDS_BOOK_ID)
    }
}

/** 当前学习目的：目标的主目的；没有目标时按考级处理（与知识库 / 课程选择一致）。 */
internal fun studyPurpose(repos: Repositories): String =
    repos.study.goal().value?.let { Purpose.primary(it.purposes) } ?: Purpose.EXAM

/**
 * 当前级别：目标级别；没有目标时用当前课程的级别（settings.currentCourseId 对应的课程），
 * 再取不到时用第一门课的级别，都没有时为 [DEFAULT_LEVEL]（零基础按 1 处理）。
 */
internal suspend fun studyLevel(repos: Repositories): Int {
    repos.study.goal().value?.let { return it.level }
    val courseId = repos.settings.settings.value.currentCourseId
    val courses = loadStudyRoomOrNull { repos.courses.courses() }.orEmpty()
    return courses.firstOrNull { it.id == courseId }?.level ?: courses.firstOrNull()?.level ?: DEFAULT_LEVEL
}

/**
 * 书封面上的说明由 [com.echinese.core.designsystem.slot.BookType.status] 拼好——那是挂起函数，不在组合里，
 * 取不到 LocalStrings，所以按当前界面语言 + 服务端覆盖表重建一份只含书房文案的 [Strings]。
 */
internal suspend fun studyRoomStrings(repos: Repositories): Strings {
    val lang = repos.settings.settings.value.uiLang
    val overrides = try {
        repos.strings.strings(lang).first()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyMap()
    }
    return Strings(lang, listOf(StudyRoomStrings), overrides)
}

/** 考点所属的课：课 id、课序号（原型「第 4 课」）、是否已经学过。 */
internal data class BookLesson(val id: String, val order: Int, val learned: Boolean)

/**
 * 考点 id → 所属课：课程大纲里 [LessonOutline.newPointIds] 含该考点的第一课（按单元、课顺序）。
 * [learned] 为 true 表示这一课已经完成（[LessonStatus.DONE]），界面上写「第 n 课学过」，否则写「会学」。
 * 大纲取不到时返回空表，界面上就不显示所属课。
 */
internal fun bookLessons(outline: CourseOutline?, progress: List<LessonProgress>): Map<String, BookLesson> {
    val done = progress.filter { it.state == LessonStatus.DONE }.map { it.lessonId }.toSet()
    val lessons = outline?.units.orEmpty()
        .sortedBy { it.order }
        .flatMap { unit -> unit.lessons.sortedBy { it.order } }
    val result = LinkedHashMap<String, BookLesson>()
    for (lesson in lessons) {
        val ref = BookLesson(id = lesson.id, order = lesson.order, learned = lesson.id in done)
        lesson.newPointIds.forEach { pointId -> result.putIfAbsent(pointId, ref) }
    }
    return result
}

/**
 * 书内页的一行（数据）：词 [hanzi] + [pinyin] + [meaning]；字 [hanzi] + 读音；语法 [hanzi] 是句型、[meaning] 是标题。
 * [lessonOrder] 是所属课的序号（找不到课为 null，不显示「第 n 课」那一行小字）。
 * [meta] 非 null 时替代「拼音 · 释义」那一行（考纲的题型行用「听力 · 20 题」这种排版）。
 */
internal data class BookRowData(
    val id: String,
    val hanzi: String,
    val pinyin: String = "",
    val meaning: LocalizedText = LocalizedText.Empty,
    val lessonOrder: Int? = null,
    val lessonLearned: Boolean = false,
    val mastery: Double = 0.0,
    val mastered: Boolean = false,
    val meta: String? = null,
    /** 行尾小标签的文案键（词典里同形的字 / 词、错题本的待复习 / 已复习）；为 null 不显示。 */
    val tagKey: String? = null,
    /** 行尾小标签的语义色；默认灰。 */
    val tagTone: ChipTone = ChipTone.Grey,
    /** 分组标题行（B-7 的错题本按课 / 按题型、考纲按主题）：[hanzi] 是标题，[meta] 是右侧计数。 */
    val header: Boolean = false,
    /** 行尾「展开 / 收起」胶囊；B-7 的错题本行展开后放 AI 插槽。 */
    val expandable: Boolean = false,
    val expanded: Boolean = false,
    /** 宽行（训练书 / 错题本）：主标题占整行，说明文字折在下面，给行尾的标签留出宽度。 */
    val wide: Boolean = false,
) {
    /** 薄弱：还没掌握且低于薄弱线（原型里实心点用朱红）。 */
    val weak: Boolean get() = !mastered && mastery < WEAK_LIMIT
}

/** 一个考点 → 一行；话题 / 题型 / 不认识的考点（[KnowledgePoint.Unknown]）不进书内页。 */
internal fun bookRow(
    point: KnowledgePoint,
    state: KnowledgeState?,
    lessons: Map<String, BookLesson>,
): BookRowData? {
    val lesson = lessons[point.id]
    val mastery = (state?.mastery ?: 0.0).coerceIn(0.0, 1.0)
    val mastered = state?.mastered == true
    return when (point) {
        is KnowledgePoint.Word -> BookRowData(
            id = point.id,
            hanzi = point.hanzi,
            pinyin = point.pinyin,
            meaning = point.meaning,
            lessonOrder = lesson?.order,
            lessonLearned = lesson?.learned == true,
            mastery = mastery,
            mastered = mastered,
        )

        is KnowledgePoint.Char -> BookRowData(
            id = point.id,
            hanzi = point.char,
            pinyin = point.pinyin.filter { it.isNotBlank() }.joinToString(PINYIN_SEPARATOR),
            // Z-2：词典 / 考纲里的「字」一行也要释义（KnowledgePoint.Char.meaning 三语）。
            meaning = point.meaning,
            lessonOrder = lesson?.order,
            lessonLearned = lesson?.learned == true,
            mastery = mastery,
            mastered = mastered,
        )

        is KnowledgePoint.Grammar -> BookRowData(
            id = point.id,
            hanzi = point.pattern.ifBlank { point.id },
            meaning = point.title,
            lessonOrder = lesson?.order,
            lessonLearned = lesson?.learned == true,
            mastery = mastery,
            mastered = mastered,
        )

        else -> null
    }
}

/** 辅助请求失败返回 null（书页按空数据降级），协程取消照常抛出。 */
internal suspend fun <T> loadStudyRoomOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

/**
 * 仓库流出错时降级为一条 [empty]（页面按空数据渲染，不会一直停在加载态），协程取消照常抛出。
 * 与知识库 / 探索页的降级方式一致。
 */
internal fun <T> studyRoomFlowOf(block: () -> Flow<T>, empty: T): Flow<T> = try {
    block().catch { error ->
        if (error is CancellationException) throw error
        emit(empty)
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    flowOf(empty)
}
