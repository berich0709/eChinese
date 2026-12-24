package com.echinese.core.data.learning

import kotlinx.serialization.Serializable

/*
 * 三合一词典查询（GET /v1/learning/dictionary）与 2 分钟 AI 情景开口
 * （GET /v1/learning/speaking/scenarios, POST /v1/learning/ai/speaking-turn）契约 DTO。
 *
 * 所有可选与列表字段均带安全默认值，配合 EJson(ignoreUnknownKeys = true) 宽松解码。
 */

@Serializable
data class CloudDictionaryResponseDto(
    val items: List<CloudDictionaryItemDto> = emptyList(),
)

@Serializable
data class CloudDictionaryItemDto(
    val entryId: String,
    val hanzi: String,
    val pinyin: String = "",
    val category: String = "word",
    val level: String? = null,
    val partOfSpeech: String? = null,
    val gloss: String = "",
    val exampleHanzi: String? = null,
    val examplePinyin: String? = null,
    val exampleTranslation: String? = null,
)

@Serializable
data class CloudSpeakingScenariosResponseDto(
    val items: List<CloudSpeakingScenarioDto> = emptyList(),
)

@Serializable
data class CloudSpeakingScenarioDto(
    val id: String,
    val category: String = "daily",
    val level: String = "HSK 1",
    val tag: String = "",
    val title: String = "",
    val subtitle: String = "",
    val targetWords: List<String> = emptyList(),
    val turns: List<CloudSpeakingTurnDto> = emptyList(),
)

@Serializable
data class CloudSpeakingTurnDto(
    val aiPinyin: String = "",
    val aiHanzi: String = "",
    val aiTranslation: String = "",
    val quickReplies: List<String> = emptyList(),
    val hint: String = "",
)

@Serializable
data class CloudSpeakingTurnRequestDto(
    val scenarioId: String,
    val turnIndex: Int,
    val userText: String,
    val locale: String,
)

@Serializable
data class CloudSpeakingTurnResponseDto(
    val scenarioId: String = "",
    val turnIndex: Int = 0,
    val hitTargetWords: List<String> = emptyList(),
    val coachFeedback: String = "",
    val nextTurn: CloudSpeakingTurnDto? = null,
    val finished: Boolean = false,
)
