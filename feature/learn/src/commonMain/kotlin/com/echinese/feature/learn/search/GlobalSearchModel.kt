package com.echinese.feature.learn.search

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RichCourseCatalogDiscovery
import com.echinese.core.data.cms.CmsSlots
import com.echinese.core.data.discovery.SearchKnowledgeItemDto
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.learning.CloudDictionaryItemDto
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.feature.learn.courses.loadDiscoveredDetails
import com.echinese.feature.learn.courses.mergeCourseDetailSources
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first

internal data class SearchHotChipUi(
    val label: String,
    val query: String,
)

internal data class DictCardUi(
    val id: String,
    val singleChar: String,
    val word: String,
    val pinyin: String,
    val meaning: String,
    val example: String,
    val audio: MediaRef? = null,
    val sourceCourseId: String? = null,
    val sourceLabel: String? = null,
)

internal data class SearchExamItemUi(
    val id: String,
    val levelLabel: String,
    val title: LocalizedText,
    val coverUrl: String? = null,
    val isOnline: Boolean = false,
)

internal data class LivePublicSearchResultUi(
    val dict: List<DictCardUi> = emptyList(),
    val courses: List<CourseSummary> = emptyList(),
    val exams: List<SearchExamItemUi> = emptyList(),
    val fromPublicSearch: Boolean = false,
)

internal data class GlobalSearchStaticCatalog(
    val courses: List<CourseSummary> = emptyList(),
    val exams: List<SearchExamItemUi> = emptyList(),
    val localWords: List<KnowledgePoint.Word> = emptyList(),
    val hotChips: List<SearchHotChipUi> = emptyList(),
)

private val memoryRecentHistory = mutableListOf<String>()

internal fun readRecentSearches(): List<String> = memoryRecentHistory.toList()

internal fun pushRecentSearch(raw: String): List<String> {
    val clean = raw.trim().take(32)
    if (clean.isEmpty()) return memoryRecentHistory.toList()
    memoryRecentHistory.removeAll { it.equals(clean, ignoreCase = true) }
    memoryRecentHistory.add(0, clean)
    while (memoryRecentHistory.size > 8) memoryRecentHistory.removeAt(memoryRecentHistory.lastIndex)
    return memoryRecentHistory.toList()
}

internal fun clearRecentSearches(): List<String> {
    memoryRecentHistory.clear()
    return emptyList()
}

internal suspend fun loadGlobalSearchStaticCatalog(
    repos: Repositories,
    signedIn: Boolean,
    locale: String = "zh",
): GlobalSearchStaticCatalog = coroutineScope {
    val coursesDef = async {
        val slots = safeSearchLoad { repos.courses.courses() }.orEmpty()
        val rich = repos.catalog as? RichCourseCatalogDiscovery
        val details = safeSearchLoad { rich?.cachedCatalogCourseDetails() }?.takeIf { it.isNotEmpty() }
            ?: loadDiscoveredDetails(repos)
        mergeCourseDetailSources(slots, details).map {
            CourseSummary(
                id = it.id,
                level = it.level,
                track = it.track,
                title = it.title,
                lessonCount = it.lessonCount.coerceAtLeast(1),
                coverUrl = it.coverUrl,
                levelLabel = it.levelLabel,
            )
        }
    }
    val cloudExamsDef = async {
        safeSearchLoad {
            if (signedIn) repos.examApi?.exams() else repos.examApi?.publicExams()
        }.orEmpty().map { exam ->
            val lvl = exam.tags.firstOrNull { it.uppercase().startsWith("HSK") } ?: "ONLINE"
            SearchExamItemUi(
                id = exam.id,
                levelLabel = lvl,
                title = normalizedLocalizedText(exam.localizedTitle, exam.title.ifBlank { exam.id }),
                isOnline = true,
            )
        }
    }
    val papersDef = async { safeSearchLoad { repos.courses.papers() }.orEmpty() }
    val hotDef = async {
        safeSearchLoad {
            repos.cms?.placements(slot = CmsSlots.SEARCH_HOT, locale = locale, limit = 8)
        }.orEmpty().map { p ->
            val targetQ = p.action?.query?.trim()?.takeIf { it.isNotEmpty() } ?: p.title
            SearchHotChipUi(label = p.title, query = targetQ)
        }
    }
    val wordsDef = async {
        (1..3).flatMap { lv ->
            safeSearchLoad { repos.syllabus.points(lv, kind = "word").first() }
                .orEmpty()
                .filterIsInstance<KnowledgePoint.Word>()
        }
    }

    val cloudExams = cloudExamsDef.await()
    val cloudIds = cloudExams.map { it.id }.toSet()
    val localPapers = papersDef.await()
        .filter { it.kind != "quick" && it.id !in cloudIds }
        .map { paper ->
            SearchExamItemUi(
                id = paper.id,
                levelLabel = "HSK ${paper.level.coerceAtLeast(1)}",
                title = paper.title,
                isOnline = false,
            )
        }

    GlobalSearchStaticCatalog(
        courses = coursesDef.await(),
        exams = cloudExams + localPapers,
        localWords = wordsDef.await(),
        hotChips = hotDef.await(),
    )
}

internal suspend fun executeUnifiedPublicSearch(
    repos: Repositories,
    query: String,
    levelFilter: String?,
    explainLang: LangCode,
    strings: Strings,
    staticCatalog: GlobalSearchStaticCatalog,
): LivePublicSearchResultUi {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return LivePublicSearchResultUi()

    val pub = safeSearchLoad {
        repos.discovery?.publicSearch(
            query = trimmed,
            locale = strings.lang,
            type = "all",
            level = levelFilter,
            limit = 10,
        )
    }
    if (pub != null) {
        val remoteDict = pub.knowledge.map { it.toDictCardUi(explainLang, strings, staticCatalog.localWords) }
        val dict = if (remoteDict.isNotEmpty()) {
            remoteDict
        } else {
            queryDictionaryEntries(trimmed, explainLang, strings, staticCatalog.localWords)
        }
        val courses = pub.courses.map { c ->
            val lvlInt = c.level?.filter { it.isDigit() }?.toIntOrNull() ?: 1
            CourseSummary(
                id = c.courseId,
                level = lvlInt,
                title = LocalizedText.of("id" to c.title, "en" to c.title, "zh" to c.title),
                lessonCount = c.lessonCount.coerceAtLeast(1),
                coverUrl = c.coverUrl,
                levelLabel = formatSearchLevel(c.level),
            )
        }
        val exams = pub.exams.map { e ->
            val rawLvl = formatSearchLevel(e.level) ?: "HSK"
            SearchExamItemUi(
                id = e.examId,
                levelLabel = rawLvl,
                title = LocalizedText.of("id" to e.title, "en" to e.title, "zh" to e.title),
                coverUrl = e.coverUrl,
                isOnline = true,
            )
        }
        if (pub.knowledge.isEmpty() && courses.isEmpty() && exams.isEmpty()) {
            safeSearchLoad { repos.learningPaths?.reportSearchGap(trimmed, explainLang) }
        }
        return LivePublicSearchResultUi(dict = dict, courses = courses, exams = exams, fromPublicSearch = true)
    }

    val fallbackDict = queryDictionaryEntries(trimmed, explainLang, strings, staticCatalog.localWords)
    val needle = trimmed.lowercase()
    val fallbackCourses = staticCatalog.courses.filter {
        it.title[explainLang].lowercase().contains(needle) ||
            it.title[strings.lang].lowercase().contains(needle) ||
            "hsk ${it.level}".contains(needle)
    }
    val fallbackExams = staticCatalog.exams.filter {
        it.title[explainLang].lowercase().contains(needle) ||
            it.title[strings.lang].lowercase().contains(needle) ||
            it.levelLabel.lowercase().contains(needle)
    }
    return LivePublicSearchResultUi(dict = fallbackDict, courses = fallbackCourses, exams = fallbackExams)
}

private fun SearchKnowledgeItemDto.toDictCardUi(
    explainLang: LangCode,
    strings: Strings,
    localWords: List<KnowledgePoint.Word>,
): DictCardUi {
    val reading = readings.getOrNull(matchedReadingIndex) ?: readings.firstOrNull()
    val sense = reading?.senses?.firstOrNull()
    val trans = resolveSenseGloss(sense?.translations, sense?.localizedGloss, sense?.gloss, explainLang)
    val posText = localizeSearchPos(sense?.pos, strings)
    val meaningLine = listOfNotNull(
        formatSearchLevel(levels.firstOrNull()),
        posText.takeIf { it.isNotBlank() },
        trans.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    val ex = sense?.examples?.firstOrNull()
    val exText = ex?.text?.trim().orEmpty()
    val exTrans = resolveExampleTrans(ex?.translations, ex?.translation, exText, explainLang)
    val exLine = listOfNotNull(exText.takeIf { it.isNotBlank() }, exTrans.takeIf { it.isNotBlank() })
        .joinToString(" — ")
    val audioRef = reading?.audioUrl?.takeIf { it.isNotBlank() }?.let { MediaRef(it) }
        ?: localWords.firstOrNull { it.hanzi == headword }?.audio
    val src = sourceLessons.firstOrNull()
    val srcLabel = src?.let { "${it.courseTitle} · ${it.lessonTitle}".trim(' ', '·') }?.takeIf { it.isNotBlank() }
    return DictCardUi(
        id = entryId,
        singleChar = headword.firstOrNull()?.toString().orEmpty(),
        word = headword,
        pinyin = reading?.pinyin.orEmpty(),
        meaning = meaningLine,
        example = exLine,
        audio = audioRef,
        sourceCourseId = src?.courseId?.takeIf { it.isNotBlank() },
        sourceLabel = srcLabel,
    )
}

private fun resolveSenseGloss(
    translations: Map<String, String>?,
    localizedGloss: String?,
    gloss: String?,
    explainLang: LangCode,
): String {
    val cleanLocal = localizedGloss?.trim().orEmpty()
    val cleanGloss = gloss?.trim().orEmpty()
    if (explainLang == Langs.ZH) {
        val explicitZh = translations?.let { it[Langs.ZH] ?: it["zh-Hans"] ?: it["zh-CN"] }?.trim().orEmpty()
        return cleanLocal.ifBlank { explicitZh }.ifBlank { cleanGloss }
    }
    val exact = translations?.let { normalizedLocalizedText(it).values[explainLang] }?.trim().orEmpty()
    return exact.ifBlank { cleanLocal }.ifBlank { cleanGloss }
}

private fun resolveExampleTrans(
    translations: Map<String, String>?,
    fallback: String?,
    exampleText: String,
    explainLang: LangCode,
): String {
    if (explainLang == Langs.ZH) {
        val explicitZh = translations?.let { it[Langs.ZH] ?: it["zh-Hans"] ?: it["zh-CN"] }?.trim().orEmpty()
        return if (explicitZh.isNotEmpty() && explicitZh != exampleText) explicitZh else ""
    }
    val exact = translations?.let { normalizedLocalizedText(it).values[explainLang] }?.trim().orEmpty()
    return exact.ifBlank { fallback?.trim().orEmpty() }
}

private fun localizeSearchPos(raw: String?, strings: Strings): String {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty()) return ""
    val normalized = when (clean.lowercase()) {
        "adj" -> "adjective"
        "adv" -> "adverb"
        "pron" -> "pronoun"
        "num" -> "numeral"
        "prep" -> "preposition"
        "conj" -> "conjunction"
        "mw" -> "measure"
        else -> clean.lowercase()
    }
    val key = "wordcard.pos.$normalized"
    val mapped = strings[key]
    return if (mapped == key) clean else mapped
}

private fun formatSearchLevel(raw: String?): String? {
    val clean = raw?.trim()?.removePrefix("level:")?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
    if (clean == "L0") return "L0"
    if (clean.startsWith("HSK30-")) return "HSK ${clean.removePrefix("HSK30-")}"
    if (clean.length == 2 && clean[0] == 'L' && clean[1].isDigit()) return "HSK ${clean[1]}"
    return clean
}

internal fun queryDictionaryEntries(
    query: String,
    explainLang: LangCode,
    strings: Strings,
    localWords: List<KnowledgePoint.Word>,
): List<DictCardUi> {
    val trimmed = query.trim()
    val needle = trimmed.lowercase()
    val audioByHanzi = localWords.associate { it.hanzi to it.audio }
    val localHits = if (needle.isNotEmpty()) {
        localWords.filter { w ->
            w.hanzi.lowercase().contains(needle) ||
                w.pinyin.lowercase().contains(needle) ||
                w.meaning[explainLang].lowercase().contains(needle)
        }.take(6).map { w ->
            val ex = w.examples.firstOrNull()
            val exText = ex?.text?.trim().orEmpty()
            val exTr = if (explainLang == Langs.ZH) {
                ex?.translation?.values?.let { it[Langs.ZH] ?: it["zh-Hans"] }?.trim()
                    ?.takeIf { it.isNotEmpty() && it != exText }.orEmpty()
            } else {
                ex?.translation?.get(explainLang)?.trim().orEmpty()
            }
            DictCardUi(
                id = w.id,
                singleChar = w.hanzi.firstOrNull()?.toString().orEmpty(),
                word = w.hanzi,
                pinyin = w.pinyin,
                meaning = w.meaning[explainLang].trim(),
                example = listOfNotNull(exText.takeIf { it.isNotBlank() }, exTr.takeIf { it.isNotBlank() }).joinToString(" — "),
                audio = w.audio,
            )
        }
    } else {
        emptyList()
    }
    if (localHits.isNotEmpty()) return localHits
    val builtIn = (0..3).map { idx ->
        val w = strings["learner.search.dict.$idx.word"]
        DictCardUi(
            id = localWords.firstOrNull { it.hanzi == w }?.id ?: "dict-$idx",
            singleChar = strings["learner.search.dict.$idx.char"],
            word = w,
            pinyin = strings["learner.search.dict.$idx.pinyin"],
            meaning = strings["learner.search.dict.$idx.meaning"],
            example = strings["learner.search.dict.$idx.example"],
            audio = audioByHanzi[w],
        )
    }
    return if (needle.isEmpty()) builtIn else builtIn.filter {
        it.word.lowercase().contains(needle) || it.pinyin.lowercase().contains(needle) || it.meaning.lowercase().contains(needle)
    }
}

private fun CloudDictionaryItemDto.toDictCardUi(audio: MediaRef?): DictCardUi = DictCardUi(
    id = entryId,
    singleChar = hanzi.firstOrNull()?.toString().orEmpty(),
    word = hanzi,
    pinyin = pinyin,
    meaning = listOfNotNull(level, partOfSpeech, gloss).filter { it.isNotBlank() }.joinToString(" · "),
    example = listOfNotNull(exampleHanzi, exampleTranslation).filter { it.isNotBlank() }.joinToString(" — "),
    audio = audio,
)

internal suspend fun <T> safeSearchLoad(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
