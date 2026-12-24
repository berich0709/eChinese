package com.echinese.core.data.exam

import com.echinese.core.data.learn.ComponentInstance
import com.echinese.core.data.learn.GroupDocument
import com.echinese.core.data.learn.LearnAdapterContext
import com.echinese.core.data.learn.LearnSkippedComponent
import com.echinese.core.data.learn.QuestionDocument
import com.echinese.core.data.learn.adaptComponent
import com.echinese.core.data.learn.audioStemData
import com.echinese.core.data.learn.learnVersionInt
import com.echinese.core.data.learn.materialStemBlocks
import com.echinese.core.data.learn.string
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.PaperContent
import com.echinese.core.model.course.PaperGroup
import com.echinese.core.model.course.PaperPart
import com.echinese.core.model.play.Group
import com.echinese.core.model.play.Paper
import com.echinese.core.model.play.PaperScoring
import com.echinese.core.model.play.Section
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.StepGroup
import com.echinese.core.platform.api.MediaAsset
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlin.math.ceil
import kotlin.math.roundToInt

/*
 * 后端考生试卷（paper.json，无答案）→ 客户端可播放试卷（Paper + PaperContent）+ 分部时长 + 媒体映射。
 *
 * - 准备与转换阶段均检查组件类型/版本；任一不支持立即返回 [ExamConversionResult.UnsupportedApp]；
 * - 考生卷剥离了答案字段，转换前经 [withPlaceholderAnswers] 补占位答案以复用现有 LearnComponentAdapters，
 *   转换完成后丢掉本地判分 spec（正式考试由服务端判分）；
 * - 同时记录每道题的 [ExamQuestionMeta]（后端组件类型、判断题选项映射、填空空位顺序等）供答卷上报与回看。
 */

/** 一道正式考题的元数据（用于客户端作答与后端 response 双向转换及回看）。 */
data class ExamQuestionMeta(
    val questionId: String,
    val partId: String,
    val sectionId: String,
    val componentType: String,
    /** choice 的 mode：single / multiple / binary。 */
    val choiceMode: String? = null,
    /** choice binary 对应的 (trueOptionId, falseOptionId)。 */
    val binaryOptionIds: Pair<String, String>? = null,
    /** 旧版 pooled cloze 按出现顺序记录的 blankId 列表；新版 layout=cloze 直接按 id 映射。 */
    val pooledBlankIds: List<String> = emptyList(),
    /** 全卷起始题号（1 起）。 */
    val firstNumber: Int = 1,
)

/** 转换完成的正式考试试卷数据包。 */
data class ExamConvertedPaper(
    val paper: Paper,
    val paperContent: PaperContent,
    /** partId → 秒数（countdown 用 seconds；recording 用 ceil(durationMs/1000) + bufferSeconds）。 */
    val partDurationsSec: Map<String, Int>,
    /** partId → countdown / recording。 */
    val partTimingModes: Map<String, String>,
    /** partId → 整部录音 URL（仅有整段录音的分部有值）。 */
    val partRecordings: Map<String, String>,
    /** assetId → 完整媒体 URL。 */
    val mediaMap: Map<String, String>,
    /** 供预下载的媒体清单。 */
    val mediaAssets: List<MediaAsset>,
    /** questionId → 元数据（双向答卷转换用）。 */
    val questionMeta: Map<String, ExamQuestionMeta>,
)

sealed interface ExamConversionResult {
    data class Success(val converted: ExamConvertedPaper) : ExamConversionResult
    data class UnsupportedApp(val unsupported: List<ExamAttemptComponentDto>) : ExamConversionResult
    data class InvalidPaper(val reason: String) : ExamConversionResult
}

object ExamPaperConverter {

    /**
     * 将后端 `paper.json`（考生投影）转换成可播放的 [ExamConvertedPaper]。
     * [declaredComponents] 可传入 prepare 接口返回的组件清单以提前拦截不支持版本。
     */
    fun convert(
        paperJson: JsonObject,
        media: List<ExamAttemptMediaDto> = emptyList(),
        mediaUrl: (assetId: String) -> String,
        uiLang: () -> LangCode = { Langs.ID },
        declaredComponents: List<ExamAttemptComponentDto> = emptyList(),
        fallbackTitle: String = "",
    ): ExamConversionResult {
        val declaredUnsupported = unsupportedExamComponents(declaredComponents)
        if (declaredUnsupported.isNotEmpty()) return ExamConversionResult.UnsupportedApp(declaredUnsupported)

        val doc = runCatching {
            EJson.decodeFromJsonElement(ExamPaperDocument.serializer(), paperJson)
        }.getOrElse { return ExamConversionResult.InvalidPaper("invalid paper JSON") }

        if (doc.kind != "paper") return ExamConversionResult.InvalidPaper("unexpected document kind: ${doc.kind}")
        if (doc.contentSchemaVersion != EXAM_PAPER_SCHEMA_VERSION) {
            return ExamConversionResult.UnsupportedApp(
                listOf(ExamAttemptComponentDto("paper-schema", doc.contentSchemaVersion)),
            )
        }
        if (doc.parts.isEmpty()) return ExamConversionResult.InvalidPaper("paper has no parts")

        val allInstances = collectPaperInstances(doc)
        val unsupported = unsupportedInstances(allInstances)
        if (unsupported.isNotEmpty()) return ExamConversionResult.UnsupportedApp(unsupported)

        val mediaById = media.associateBy { it.assetId }
        val mediaMap = LinkedHashMap<String, String>()
        val mediaAssets = mutableListOf<MediaAsset>()
        media.forEach { m ->
            val url = mediaUrl(m.assetId)
            mediaMap[m.assetId] = url
            mediaAssets += MediaAsset(url, examMediaKind(m.mimetype))
        }
        val resolveMedia: (String) -> String = { id -> mediaMap.getOrPut(id) { mediaUrl(id) } }

        val partDurations = LinkedHashMap<String, Int>()
        val partTimingModes = LinkedHashMap<String, String>()
        val partRecordings = LinkedHashMap<String, String>()
        val questionMeta = LinkedHashMap<String, ExamQuestionMeta>()
        val playSections = mutableListOf<Section>()
        val contentParts = mutableListOf<PaperPart>()
        val sectionMax = LinkedHashMap<String, Int>()
        val versionInt = doc.contentVersion?.let(::learnVersionInt) ?: 1
        var nextNumber = 1
        val lang = uiLang()

        for (part in doc.parts) {
            val duration = partDurationSec(part, mediaById)
            partDurations[part.id] = duration
            partTimingModes[part.id] = part.timing.mode
            val recAudioId = part.recording?.audio?.id?.takeIf { it.isNotBlank() }
            val recUrl = recAudioId?.let(resolveMedia)
            if (recUrl != null) partRecordings[part.id] = recUrl

            val playGroups = mutableListOf<Group>()
            val contentGroups = mutableListOf<PaperGroup>()
            for ((secIndex, sec) in part.sections.withIndex()) {
                val secItems = mutableListOf<Item>()
                val secMaterial = buildList {
                    if (secIndex == 0 && recUrl != null) {
                        add(StemBlock(type = "audio", data = audioStemData(recUrl)))
                    }
                    sec.instruction?.let(::normalizedLocalizedText)
                        ?.takeIf { it.values.isNotEmpty() }
                        ?.let { inst ->
                            add(StemBlock(type = "prompt_text", data = JsonObject(mapOf("text" to EJson.encodeToJsonElement(LocalizedText.serializer(), inst)))))
                        }
                }
                for (itemDoc in sec.items) {
                    when (itemDoc) {
                        is QuestionDocument -> {
                            val converted = convertQuestion(itemDoc, part.id, sec.id, nextNumber, resolveMedia, uiLang, lang)
                            if (converted != null) {
                                secItems += converted.first
                                questionMeta[itemDoc.id] = converted.second
                                nextNumber += countPoints(itemDoc.answer)
                            }
                        }
                        is GroupDocument -> {
                            val sharedBlocks = groupSharedBlocks(itemDoc, part.id, resolveMedia, uiLang)
                            val groupItems = itemDoc.questions.mapNotNull { q ->
                                val pair = convertQuestion(q, part.id, sec.id, nextNumber, resolveMedia, uiLang, lang)
                                if (pair != null) {
                                    questionMeta[q.id] = pair.second
                                    nextNumber += countPoints(q.answer)
                                }
                                pair?.first
                            }
                            groupItems.forEachIndexed { idx, item ->
                                secItems += item.copy(
                                    group = StepGroup(
                                        id = itemDoc.id,
                                        shared = sharedBlocks,
                                        index = idx,
                                        count = groupItems.size,
                                    ),
                                )
                            }
                        }
                        else -> Unit
                    }
                }
                if (secItems.isNotEmpty()) {
                    val audioPlays = if (part.timing.mode == "recording") 1 else null
                    playGroups += Group(
                        id = sec.id,
                        material = secMaterial,
                        audioPlays = audioPlays,
                        items = secItems.map { it.toStep() },
                    )
                    contentGroups += PaperGroup(
                        id = sec.id,
                        audioPlays = audioPlays,
                        items = secItems,
                    )
                }
            }
            val partTitle = normalizedLocalizedText(part.title).takeIf { it.values.isNotEmpty() }
                ?: LocalizedText.of(Langs.ZH to part.id)
            playSections += Section(
                id = part.id,
                title = partTitle,
                durationSec = duration.takeIf { it > 0 },
                groups = playGroups,
            )
            contentParts += PaperPart(
                id = part.id,
                part = if (part.timing.mode == "recording") "listening" else "reading",
                durationSec = duration.takeIf { it > 0 },
                groups = contentGroups,
            )
            sectionMax[part.id] = part.maxScore.roundToInt().coerceAtLeast(0)
        }

        if (questionMeta.isEmpty()) return ExamConversionResult.InvalidPaper("paper has no playable questions")

        val title = normalizedLocalizedText(doc.title).takeIf { it.values.isNotEmpty() }
            ?: if (fallbackTitle.isNotBlank()) LocalizedText.of(Langs.ZH to fallbackTitle) else LocalizedText.of(Langs.ZH to doc.id)
        val totalMax = sectionMax.values.sum().coerceAtLeast(1)
        val timing = if (partDurations.values.any { it > 0 }) "per_section" else "untimed"
        val playPaper = Paper(
            id = doc.id.ifBlank { "online-paper" },
            version = versionInt,
            subjectId = doc.subject,
            kind = "mock",
            title = title,
            timing = timing,
            navigation = "section_locked",
            sections = playSections,
            scoring = PaperScoring(
                sectionMax = sectionMax,
                totalMax = totalMax,
                passLine = doc.passLine?.roundToInt(),
            ),
        )
        val paperContent = PaperContent(
            id = playPaper.id,
            version = versionInt,
            kind = "mock",
            level = 0,
            title = title,
            timing = if (timing == "per_section") "per_part" else "untimed",
            navigation = "part_locked",
            parts = contentParts,
        )
        return ExamConversionResult.Success(
            ExamConvertedPaper(
                paper = playPaper,
                paperContent = paperContent,
                partDurationsSec = partDurations,
                partTimingModes = partTimingModes,
                partRecordings = partRecordings,
                mediaMap = mediaMap,
                mediaAssets = mediaAssets,
                questionMeta = questionMeta,
            ),
        )
    }

    /** 从回看卷（review.json）提取每道题的题干摘要、正确答案文本、解析与录音原文。 */
    fun extractReviewDetails(
        reviewJson: JsonObject,
        lang: LangCode,
    ): Map<String, ExamReviewQuestionDetail> = extractExamReviewDetails(reviewJson, lang)

    private fun partDurationSec(part: ExamPaperPartDoc, mediaById: Map<String, ExamAttemptMediaDto>): Int {
        if (part.timing.mode == "countdown") return part.timing.seconds.coerceAtLeast(0)
        val audioId = part.recording?.audio?.id ?: return part.timing.bufferSeconds.coerceAtLeast(0)
        val durationMs = mediaById[audioId]?.durationMs ?: 0L
        return ceil(durationMs / 1000.0).toInt().coerceAtLeast(0) + part.timing.bufferSeconds.coerceAtLeast(0)
    }

    private fun collectPaperInstances(doc: ExamPaperDocument): List<ComponentInstance> = buildList {
        for (part in doc.parts) {
            for (sec in part.sections) {
                for (item in sec.items) {
                    when (item) {
                        is QuestionDocument -> addQuestionInstances(item)
                        is GroupDocument -> {
                            addAll(item.shared)
                            item.questions.forEach { addQuestionInstances(it) }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun MutableList<ComponentInstance>.addQuestionInstances(q: QuestionDocument) {
        q.stem?.content?.let(::add)
        addAll(q.materials)
        add(q.answer)
    }

    private fun groupSharedBlocks(
        group: GroupDocument,
        partId: String,
        mediaUrl: (String) -> String,
        uiLang: () -> LangCode,
    ): List<StemBlock> {
        val ctx = LearnAdapterContext(partId, group.id, 1, mediaUrl, uiLang)
        val skipped = mutableListOf<LearnSkippedComponent>()
        return group.shared.flatMap { materialStemBlocks(it, ctx, skipped) }
    }

    private fun convertQuestion(
        question: QuestionDocument,
        partId: String,
        sectionId: String,
        firstNumber: Int,
        mediaUrl: (String) -> String,
        uiLang: () -> LangCode,
        lang: LangCode,
    ): Pair<Item, ExamQuestionMeta>? {
        val ctx = LearnAdapterContext(
            lessonId = partId,
            itemId = question.id,
            version = question.answer.version,
            mediaUrl = mediaUrl,
            uiLang = uiLang,
        )
        val skipped = mutableListOf<LearnSkippedComponent>()
        val stemBlocks = buildList {
            question.stem?.content?.let { addAll(materialStemBlocks(it, ctx, skipped)) }
            question.materials.forEach { addAll(materialStemBlocks(it, ctx, skipped)) }
        }
        val filled = withPlaceholderAnswers(question.answer)
        val adapted = adaptComponent(filled, ctx, skipped) ?: return null
        // 正式考试由服务端判分：丢掉占位答案生成的 scoring spec，避免客户端展示假答案或误判。
        val item = adapted.copy(
            stem = stemBlocks,
            scoring = null,
            instruction = examInstructionOf(question.stem) ?: adapted.instruction,
            explanation = null,
            hints = emptyList(),
        )
        val payload = question.answer.payload
        val choiceMode = if (question.answer.type == "choice") payload.string("mode") else null
        val binaryIds = if (choiceMode == "binary") binaryOptionIds(payload, lang) else null
        val pooledBlanks = if (question.answer.type == "cloze" && !isClozeBankLayout(payload)) {
            extractPooledBlankIds(payload)
        } else {
            emptyList()
        }
        val meta = ExamQuestionMeta(
            questionId = question.id,
            partId = partId,
            sectionId = sectionId,
            componentType = question.answer.type,
            choiceMode = choiceMode,
            binaryOptionIds = binaryIds,
            pooledBlankIds = pooledBlanks,
            firstNumber = firstNumber,
        )
        return item to meta
    }

    private fun isClozeBankLayout(payload: JsonObject): Boolean {
        if (payload.containsKey("bank")) return true
        val blanks = payload["blanks"] as? JsonArray ?: return false
        return blanks.any { el ->
            val obj = el as? JsonObject ?: return@any false
            obj.string("mode") == "bank" || (obj["example"] as? JsonPrimitive)?.booleanOrNull == true
        }
    }

    private fun extractPooledBlankIds(payload: JsonObject): List<String> =
        (payload["blanks"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.string("id") }

    private fun countPoints(answer: ComponentInstance): Int {
        val payload = answer.payload
        return when (answer.type) {
            "match" -> ((payload["rows"] as? JsonArray)?.count {
                (it as? JsonObject)?.get("example")?.let { ex -> (ex as? JsonPrimitive)?.booleanOrNull } != true
            } ?: (payload["left"] as? JsonArray)?.size ?: 1).coerceAtLeast(1)
            "cloze" -> ((payload["blanks"] as? JsonArray)?.count {
                (it as? JsonObject)?.get("example")?.let { ex -> (ex as? JsonPrimitive)?.booleanOrNull } != true
            } ?: 1).coerceAtLeast(1)
            else -> 1
        }
    }
}
