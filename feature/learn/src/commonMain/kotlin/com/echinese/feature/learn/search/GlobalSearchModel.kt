package com.echinese.feature.learn.search

import com.echinese.core.data.api.Repositories
import com.echinese.core.data.exam.normalizedLocalizedText
import com.echinese.core.data.learning.CloudDictionaryItemDto
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.LangCode
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.play.MediaRef
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.feature.learn.courses.loadCoursesState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

internal data class DictCardUi(
    val id: String,
    val singleChar: String,
    val word: String,
    val pinyin: String,
    val meaning: String,
    val example: String,
    val audio: MediaRef? = null,
)

internal data class SearchExamItemUi(
    val id: String,
    val levelLabel: String,
    val title: LocalizedText,
    val isOnline: Boolean = false,
)

internal data class GlobalSearchStaticCatalog(
    val courses: List<CourseSummary> = emptyList(),
    val exams: List<SearchExamItemUi> = emptyList(),
    val localWords: List<KnowledgePoint.Word> = emptyList(),
)

internal suspend fun loadGlobalSearchStaticCatalog(
    repos: Repositories,
    signedIn: Boolean,
): GlobalSearchStaticCatalog {
    val coursesState = safeSearchLoad { loadCoursesState(repos, cmsApi = repos.cms) }
    val courses = coursesState?.items?.map {
        CourseSummary(id = it.id, level = it.level, track = it.track, title = it.title, lessonCount = it.totalLessons)
    } ?: safeSearchLoad { repos.courses.courses() }.orEmpty()

    val cloudExams = safeSearchLoad {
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
    val cloudIds = cloudExams.map { it.id }.toSet()
    val localPapers = safeSearchLoad { repos.courses.papers() }
        .orEmpty()
        .filter { it.kind != "quick" && it.id !in cloudIds }
        .map { paper ->
            SearchExamItemUi(
                id = paper.id,
                levelLabel = "HSK ${paper.level.coerceAtLeast(1)}",
                title = paper.title,
                isOnline = false,
            )
        }

    val syllabusWords = (1..3).flatMap { lv ->
        safeSearchLoad { repos.syllabus.points(lv, kind = "word").first() }
            .orEmpty()
            .filterIsInstance<KnowledgePoint.Word>()
    }

    return GlobalSearchStaticCatalog(
        courses = courses,
        exams = cloudExams + localPapers,
        localWords = syllabusWords,
    )
}

internal suspend fun queryDictionaryEntries(
    repos: Repositories,
    query: String,
    explainLang: LangCode,
    strings: Strings,
    localWords: List<KnowledgePoint.Word>,
): List<DictCardUi> {
    val trimmed = query.trim()
    val audioByHanzi = localWords.associate { it.hanzi to it.audio }
    val audioById = localWords.associate { it.id to it.audio }

    val cloudItems = safeSearchLoad {
        repos.cloudLearning?.searchDictionary(
            query = trimmed.ifEmpty { null },
            locale = explainLang,
            limit = 20,
        )?.items
    }
    if (!cloudItems.isNullOrEmpty()) {
        return cloudItems.map { dto ->
            val pointAudio = audioById[dto.entryId]
                ?: audioByHanzi[dto.hanzi]
                ?: (safeSearchLoad { repos.syllabus.point(dto.entryId) } as? KnowledgePoint.Word)?.audio
            dto.toDictCardUi(pointAudio)
        }
    }

    val fallback = buildFallbackDictEntries(strings, explainLang, localWords)
    val needle = trimmed.lowercase()
    return if (needle.isEmpty()) {
        fallback.take(6)
    } else {
        fallback.filter {
            it.word.lowercase().contains(needle) ||
                it.pinyin.lowercase().contains(needle) ||
                it.meaning.lowercase().contains(needle)
        }
    }
}

private fun CloudDictionaryItemDto.toDictCardUi(audio: MediaRef?): DictCardUi {
    val meaningText = listOfNotNull(
        level?.takeIf { it.isNotBlank() },
        partOfSpeech?.takeIf { it.isNotBlank() },
        gloss.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    val exampleText = listOfNotNull(
        exampleHanzi?.takeIf { it.isNotBlank() },
        exampleTranslation?.takeIf { it.isNotBlank() },
    ).joinToString(" — ")
    return DictCardUi(
        id = entryId,
        singleChar = hanzi.firstOrNull()?.toString().orEmpty(),
        word = hanzi,
        pinyin = pinyin,
        meaning = meaningText,
        example = exampleText,
        audio = audio,
    )
}

private fun buildFallbackDictEntries(
    s: Strings,
    explainLang: LangCode,
    localWords: List<KnowledgePoint.Word>,
): List<DictCardUi> {
    val builtIn = (0..3).map { idx ->
        val w = s["learner.search.dict.$idx.word"]
        val matched = localWords.firstOrNull { it.hanzi == w }
        DictCardUi(
            id = matched?.id ?: "dict-$idx",
            singleChar = s["learner.search.dict.$idx.char"],
            word = w,
            pinyin = s["learner.search.dict.$idx.pinyin"],
            meaning = s["learner.search.dict.$idx.meaning"],
            example = s["learner.search.dict.$idx.example"],
            audio = matched?.audio,
        )
    }
    val builtInWords = builtIn.map { it.word }.toSet()
    val extra = localWords.filter { it.hanzi !in builtInWords }.take(24).map { w ->
        val ex = w.examples.firstOrNull()
        val exLine = listOfNotNull(ex?.text, ex?.translation?.get(explainLang))
            .filter { it.isNotBlank() }
            .joinToString(" — ")
        DictCardUi(
            id = w.id,
            singleChar = w.hanzi.firstOrNull()?.toString().orEmpty(),
            word = w.hanzi,
            pinyin = w.pinyin,
            meaning = w.meaning[explainLang].ifBlank { w.meaning[s.lang] },
            example = exLine,
            audio = w.audio,
        )
    }
    return builtIn + extra
}

internal suspend fun <T> safeSearchLoad(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
