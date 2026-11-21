package com.echinese.core.data.study

import com.echinese.core.data.mock.v2.MockSpeechRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** V-04：Mock 跟读评测的稳定性、逐字反馈与申诉记录。 */
class MockSpeechRepositoryTest {

    @Test
    fun 同一个文本结果稳定_分数在70到95之间() = runTest {
        val repo = MockSpeechRepository()

        val first = repo.assess("it-1", "你好吗", byteArrayOf(1, 2, 3))
        val second = repo.assess("it-1", "你好吗", byteArrayOf(1, 2, 3))

        assertEquals(first, second)
        assertTrue(first.score in 70.0..95.0)
        assertEquals(3, first.chars.size)
        assertNotNull(first.assessmentId)
    }

    @Test
    fun 第二个字标声调问题并给期望与实际声调() = runTest {
        val rest = MockSpeechRepository().assess("it-1", "你好吗", byteArrayOf())

        val first = rest.chars[0]
        assertTrue(first.ok)
        assertNull(first.issue)
        assertNull(first.expectedTone)
        assertEquals("你", first.char)

        val second = rest.chars[1]
        assertFalse(second.ok)
        assertEquals("tone", second.issue)
        assertNotNull(second.expectedTone)
        assertNotNull(second.heardTone)
        assertNotEquals(second.expectedTone, second.heardTone)
        assertTrue(second.expectedTone in 1..4)
        assertTrue(second.heardTone in 1..4)

        assertTrue(rest.chars[2].ok)
    }

    @Test
    fun 不足两个字时没有声调问题() = runTest {
        val result = MockSpeechRepository().assess("it-1", "好", byteArrayOf())

        assertEquals(1, result.chars.size)
        assertTrue(result.chars.single().ok)
        assertNull(result.chars.single().issue)
    }

    @Test
    fun 申诉只记录() = runTest {
        val repo = MockSpeechRepository()
        val assessment = repo.assess("it-1", "你好", byteArrayOf())

        repo.appeal(assessment.assessmentId.orEmpty(), listOf(1))

        assertEquals(
            listOf(MockSpeechRepository.Appeal(assessment.assessmentId.orEmpty(), listOf(1))),
            repo.appeals,
        )
        assertTrue(repo.appeals.isNotEmpty())
    }
}
