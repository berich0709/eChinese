package com.echinese.feature.practice.studyroom

import com.echinese.core.data.api.MemoryAccount
import com.echinese.core.data.learning.CloudLearningApi
import com.echinese.core.data.learning.CloudMistakeEntryDto
import com.echinese.core.data.learning.CloudMistakeEntrySummaryDto
import com.echinese.core.data.learning.CloudMistakeListDto
import com.echinese.core.data.learning.CloudMistakeSourceKind
import com.echinese.core.data.learning.CloudMistakeStatus
import com.echinese.core.data.learning.NoopCloudLearningApi
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.account.Session
import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline
import com.echinese.core.model.course.CourseUnit
import com.echinese.core.model.course.Item
import com.echinese.core.model.course.LessonOutline
import com.echinese.core.model.course.LessonSection
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.studyroom.StudyRoomConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * B-1 错题本：只收最近答错、还没到「掌握」的考点（按最近更新时间倒序），
 * 行里用考点内容和大纲里的所属课，封面说明与书签来自待重做的题数。
 */
class MistakesBookTest {
    @Test
    fun 只收最近答错且还没掌握的考点_按最近更新时间倒序() {
        val states = mistakeStates(studyRoomStates())
        assertEquals(listOf("W-3", "G-1", "W-2"), states.map { it.pointId })
    }

    @Test
    fun 已经掌握的不进错题本() {
        val states = mapOf(
            "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.9, lastWrongItemId = "Q-1", reps = 3),
            "W-3" to KnowledgeState(pointId = "W-3", mastery = 0.79, lastWrongItemId = "Q-3", reps = 3),
        )
        assertEquals(listOf("W-3"), mistakeStates(states).map { it.pointId })
    }

    @Test
    fun 没有答错记录的考点不进错题本() {
        val states = mapOf("W-2" to KnowledgeState(pointId = "W-2", mastery = 0.2, reps = 2))
        assertTrue(mistakeStates(states).isEmpty())
    }

    @Test
    fun 错题本的行用考点内容和大纲里的课() {
        val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())
        val rows = mistakeRows(studyRoomStates(), studyRoomPoints().associateBy { it.id }, lessons)
        assertEquals(listOf("W-3", "G-1", "W-2"), rows.map { it.id })

        val word = rows.first { it.id == "W-3" }
        assertEquals("辣", word.hanzi)
        assertEquals("là", word.pinyin)
        assertEquals(3, word.lessonOrder)
        assertTrue(word.lessonLearned)

        val grammar = rows.first { it.id == "G-1" }
        assertEquals("因为……所以……", grammar.hanzi)
        assertEquals(5, grammar.lessonOrder)
        assertFalse(grammar.lessonLearned)
    }

    @Test
    fun 考点内容取不到时跳过这一行() {
        val lessons = bookLessons(studyRoomOutline(), studyRoomProgress())
        val rows = mistakeRows(studyRoomStates(), emptyMap(), lessons)
        assertTrue(rows.isEmpty())
    }

    @Test
    fun 封面说明是待重做的题数_有待办时挂书签() = runBlocking {
        val repos = studyRoomRepositories()
        val status = MistakesBook(repos).status(mistakesSpec())
        assertEquals("3 soal perlu diulang", status.caption)
        assertTrue(status.bookmark)
        assertEquals(null, status.progress)
    }

    @Test
    fun 没有错题时封面说明为0且不挂书签() = runBlocking {
        val repos = studyRoomRepositories(states = emptyMap())
        val status = MistakesBook(repos).status(mistakesSpec())
        assertEquals("0 soal perlu diulang", status.caption)
        assertFalse(status.bookmark)
    }

    @Test
    fun 状态读取失败时按零道处理不崩溃() = runBlocking {
        val repos = studyRoomRepositories(statesError = IllegalStateException("boom"))
        val status = MistakesBook(repos).status(mistakesSpec())
        assertEquals("0 soal perlu diulang", status.caption)
    }

    @Test
    fun 状态读取失败时页面按空数据渲染() = runBlocking {
        val repos = studyRoomRepositories(statesError = IllegalStateException("boom"))
        val state = MistakesBookModel(repos).state.first()
        assertTrue(state.loaded)
        assertTrue(state.rows.isEmpty())
        assertEquals(0, state.total)
    }

    @Test
    fun `REQ-010 无考点后端错题按题干摘要或课名兜底展示且各处计数一致`() = runBlocking {
        val stemItem = Item(
            id = "q_stem",
            type = "single_choice",
            primaryPointId = "ls_h1l1",
            stem = listOf(
                StemBlock(
                    type = "hanzi_text",
                    data = Json.parseToJsonElement("""{"chars":[{"c":"你"},{"c":"好"},{"c":"吗"}]}""") as JsonObject,
                ),
            ),
        )
        val noStemItem = Item(
            id = "q_nostem",
            type = "true_false",
            primaryPointId = "ls_h1l2",
            instruction = LocalizedText.of(Langs.ID to "Pilih benar atau salah"),
        )
        val outline = CourseOutline(
            id = "hsk1",
            level = 1,
            units = listOf(
                CourseUnit(
                    id = "u1",
                    order = 1,
                    lessons = listOf(
                        LessonOutline(id = "ls_h1l1", order = 1, title = LocalizedText.of(Langs.ID to "Sapaan")),
                        LessonOutline(id = "ls_h1l2", order = 2, title = LocalizedText.of(Langs.ID to "Angka")),
                    ),
                ),
            ),
        )
        val lessons = mapOf(
            "ls_h1l1" to CourseLesson(id = "ls_h1l1", sections = listOf(LessonSection(kind = "s1", items = listOf(stemItem)))),
            "ls_h1l2" to CourseLesson(id = "ls_h1l2", sections = listOf(LessonSection(kind = "s2", items = listOf(noStemItem)))),
        )
        val states = mapOf(
            // 两条无考点后端错题（考纲查不到 ls_h1l1 / ls_h1l2）
            "ls_h1l1" to KnowledgeState(pointId = "ls_h1l1", mastery = 0.2, reps = 1, lastWrongItemId = "q_stem", updatedAt = 200L),
            "ls_h1l2" to KnowledgeState(pointId = "ls_h1l2", mastery = 0.2, reps = 1, lastWrongItemId = "q_nostem", updatedAt = 100L),
        )
        val repos = studyRoomRepositories(
            points = emptyList(),
            states = states,
            outline = outline,
            lessons = lessons,
        )

        val page = MistakesBookModel(repos).state.first { it.loaded }
        val status = MistakesBook(repos).status(mistakesSpec())

        // 封面待重做数、页头 total/pending、分组行之和、非 header 列表行数完全一致。
        assertEquals(2, page.total)
        assertEquals(2, page.pending)
        assertEquals("2 soal perlu diulang", status.caption)
        assertTrue(status.bookmark)
        val dataRows = page.rows.filterNot { it.header }
        assertEquals(2, dataRows.size)
        assertEquals(setOf("ls_h1l1", "ls_h1l2"), page.fallbackIds)

        val row1 = dataRows.first { it.id == "ls_h1l1" }
        assertEquals("你好吗", row1.hanzi)
        assertEquals("Sapaan", row1.meta)
        assertEquals(1, row1.lessonOrder)

        val row2 = dataRows.first { it.id == "ls_h1l2" }
        assertEquals("Pilih benar atau salah", row2.hanzi)
        assertEquals("Angka", row2.meta)
        assertEquals(2, row2.lessonOrder)
    }

    @Test
    fun `REQ-010 同题同时挂真实考点与课时id时去重只保留真实考点`() = runBlocking {
        val states = mapOf(
            "W-1" to KnowledgeState(pointId = "W-1", mastery = 0.2, reps = 1, lastWrongItemId = "Q-shared", updatedAt = 200L),
            "ls_h1l1" to KnowledgeState(pointId = "ls_h1l1", mastery = 0.2, reps = 1, lastWrongItemId = "Q-shared", updatedAt = 200L),
        )
        val repos = studyRoomRepositories(states = states)
        val page = MistakesBookModel(repos).state.first { it.loaded }
        val status = MistakesBook(repos).status(mistakesSpec())

        assertEquals(1, page.total)
        assertEquals(1, page.pending)
        assertEquals("1 soal perlu diulang", status.caption)
        assertEquals(listOf("W-1"), page.rows.filterNot { it.header }.map { it.id })
        assertTrue(page.fallbackIds.isEmpty())
    }

    @Test
    fun `REQ-022 已登录三源云端错题支持来源筛选与标记已掌握和归档`() = runBlocking {
        val entries = mutableListOf(
            CloudMistakeEntryDto(
                id = "mst_lesson000001",
                sourceKind = CloudMistakeSourceKind.LESSON,
                status = CloudMistakeStatus.ACTIVE,
                wrongCount = 2,
                entrySummaries = listOf(
                    CloudMistakeEntrySummaryDto(
                        entryId = "ent_1",
                        title = "因为",
                        subtitle = "yīnwèi",
                        category = "word",
                        translations = mapOf("id" to "karena", "en" to "because"),
                    ),
                ),
            ),
            CloudMistakeEntryDto(
                id = "mst_exam00000002",
                sourceKind = CloudMistakeSourceKind.EXAM,
                status = CloudMistakeStatus.ACTIVE,
                wrongCount = 1,
                entrySummaries = listOf(
                    CloudMistakeEntrySummaryDto(entryId = "ent_2", title = "虽然", subtitle = "suīrán"),
                ),
            ),
            CloudMistakeEntryDto(
                id = "mst_place0000003",
                sourceKind = CloudMistakeSourceKind.PLACEMENT,
                status = CloudMistakeStatus.ACTIVE,
                wrongCount = 1,
                entrySummaries = listOf(
                    CloudMistakeEntrySummaryDto(entryId = "ent_3", title = "或者", subtitle = "huòzhě"),
                ),
            ),
        )
        val patches = mutableListOf<Pair<String, String>>()
        val fakeCloud = object : CloudLearningApi by NoopCloudLearningApi {
            override suspend fun mistakes(
                subject: String?,
                sourceKind: String?,
                status: String?,
                courseId: String?,
                locale: String?,
                cursor: String?,
                limit: Int,
            ): CloudMistakeListDto = CloudMistakeListDto(items = entries.toList())

            override suspend fun updateMistakeStatus(mistakeId: String, status: String): CloudMistakeEntryDto? {
                patches += mistakeId to status
                val idx = entries.indexOfFirst { it.id == mistakeId }
                if (idx < 0) return null
                val updated = entries[idx].copy(status = status)
                entries[idx] = updated
                return updated
            }
        }
        val repos = studyRoomRepositories().copy(
            account = MemoryAccount(Session(userId = "u-1", guest = false, accessToken = "tok")),
        )

        val status = MistakesBook(repos, fakeCloud).status(mistakesSpec())
        assertEquals("3 soal perlu diulang", status.caption)
        assertTrue(status.bookmark)

        val model = MistakesBookModel(repos, fakeCloud)
        val initial = model.state.first { it.loaded }
        assertTrue(initial.cloudMode)
        assertEquals(3, initial.total)
        assertEquals(3, initial.pending)
        assertEquals(3, initial.cloudMistakes.size)

        // 按来源筛选：模考
        model.selectCloudSource(CloudMistakeSourceKind.EXAM)
        val examOnly = model.state.first { it.cloudSourceFilter == CloudMistakeSourceKind.EXAM }
        assertEquals(listOf("mst_exam00000002"), examOnly.cloudMistakes.map { it.id })
        model.selectCloudSource(null)

        // 标记已掌握 → pending 减 1，总条数不变
        assertTrue(model.updateCloudStatus("mst_lesson000001", CloudMistakeStatus.MASTERED))
        val afterMastered = model.state.first { it.pending == 2 }
        assertEquals(3, afterMastered.total)
        assertEquals(CloudMistakeStatus.MASTERED, afterMastered.cloudMistakes.first { it.id == "mst_lesson000001" }.status)

        // 归档 → 从活动列表移除，total 与 pending 均减 1
        assertTrue(model.updateCloudStatus("mst_place0000003", CloudMistakeStatus.ARCHIVED))
        val afterArchived = model.state.first { it.total == 2 }
        assertEquals(1, afterArchived.pending)
        assertFalse(afterArchived.cloudMistakes.any { it.id == "mst_place0000003" })
        assertEquals(
            listOf("mst_lesson000001" to CloudMistakeStatus.MASTERED, "mst_place0000003" to CloudMistakeStatus.ARCHIVED),
            patches,
        )
        assertEquals(emptyList(), StudyRoomStrings.problems())
    }

    @Test
    fun `REQ-022 云端404或游客时完全回退本地错题本`() = runBlocking {
        val signedRepos = studyRoomRepositories().copy(
            account = MemoryAccount(Session(userId = "u-1", guest = false, accessToken = "tok")),
        )
        val page = MistakesBookModel(signedRepos, NoopCloudLearningApi).state.first { it.loaded }
        assertFalse(page.cloudMode)
        assertEquals(3, page.total)
        assertEquals(3, page.pending)

        val guestRepos = studyRoomRepositories().copy(
            account = MemoryAccount(Session(userId = "u-guest", guest = true)),
        )
        var called = false
        val probeApi = object : CloudLearningApi by NoopCloudLearningApi {
            override suspend fun mistakes(
                subject: String?,
                sourceKind: String?,
                status: String?,
                courseId: String?,
                locale: String?,
                cursor: String?,
                limit: Int,
            ): CloudMistakeListDto {
                called = true
                return CloudMistakeListDto()
            }
        }
        val guestPage = MistakesBookModel(guestRepos, probeApi).state.first { it.loaded }
        assertFalse(called)
        assertFalse(guestPage.cloudMode)
        assertEquals(3, guestPage.total)
    }

    private fun mistakesSpec() = StudyRoomConfig.DEFAULT.books.first { it.id == MISTAKES_BOOK_ID }
}
