package com.echinese.core.data.mock

import com.echinese.core.data.api.SpeechRepository
import com.echinese.core.model.study.SpeechAssessment
import com.echinese.core.model.study.SpeechChar

/*
 * 跟读评测的演示实现（V-04）。
 *
 * 没有真实录音服务时，按 referenceText 稳定地生成一份结果：
 * - 分数 70–95（同一个文本每次一样）；
 * - 第二个字标 tone 问题，给 expectedTone / heardTone；其余字 ok；
 * - 文本不足两个字时没有第二个字，全部 ok。
 * appeal 只记录（评测服务在演示阶段不做申诉处理）。
 */

class MockSpeechRepository : SpeechRepository {

    data class Appeal(val assessmentId: String, val charIndexes: List<Int>)

    private val recordedAppeals = mutableListOf<Appeal>()

    /** 已记录的申诉（只读快照，供界面 / 测试查看）。 */
    val appeals: List<Appeal> get() = recordedAppeals.toList()

    override suspend fun assess(itemId: String, referenceText: String, audio: ByteArray): SpeechAssessment {
        val hash = stableHash(referenceText)
        val positive = hash and Long.MAX_VALUE
        val score = 70 + (positive % SCORE_RANGE).toInt()
        val chars = referenceText.mapIndexed { index, char ->
            val toneIssue = index == TONE_CHAR_INDEX
            val expected = if (toneIssue) expectedTone(positive, index) else null
            SpeechChar(
                index = index,
                char = char.toString(),
                ok = !toneIssue,
                issue = if (toneIssue) ISSUE_TONE else null,
                expectedTone = expected,
                heardTone = expected?.let { heardTone(it) },
            )
        }
        return SpeechAssessment(
            assessmentId = ASSESSMENT_PREFIX + positive.toString(HEX_RADIX),
            score = score.toDouble(),
            chars = chars,
        )
    }

    override suspend fun appeal(assessmentId: String, charIndexes: List<Int>) {
        recordedAppeals += Appeal(assessmentId = assessmentId, charIndexes = charIndexes.toList())
    }

    private fun expectedTone(hash: Long, index: Int): Int =
        ((hash + index) % TONE_COUNT).toInt() + 1

    /** 故意与正确声调不同，界面才能演示「听到的是 3 声，应为 2 声」。 */
    private fun heardTone(expected: Int): Int = (expected % TONE_COUNT).toInt() + 1

    /** FNV-1a：跨平台稳定（不依赖 String.hashCode 的实现）。 */
    private fun stableHash(text: String): Long {
        var hash = FNV_OFFSET_BASIS
        for (char in text) {
            hash = hash xor char.code.toLong()
            hash *= FNV_PRIME
        }
        return hash
    }

    private companion object {
        const val SCORE_RANGE = 26L
        const val TONE_CHAR_INDEX = 1
        const val TONE_COUNT = 4L
        const val ISSUE_TONE = "tone"
        const val ASSESSMENT_PREFIX = "mock-speech-"
        const val HEX_RADIX = 16
        const val FNV_OFFSET_BASIS = -3750763034362895579L
        const val FNV_PRIME = 1_099_511_628_211L
    }
}
