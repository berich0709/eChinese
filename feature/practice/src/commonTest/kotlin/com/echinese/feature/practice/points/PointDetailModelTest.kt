package com.echinese.feature.practice.points

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.platform.fake.FakeClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * V-14 词条详情（P19）：词 / 字 / 语法三种内容、逐字拼音与高亮、下次复习的日历日、
 * 收藏与「已熟悉」开关、找不到考点时的降级。
 * 仓库用 [pointsRepositories] 的假数据，时间用 [FakeClock]，时区固定雅加达。
 */
class PointDetailModelTest {
    @Test
    fun 词条详情汇总内容与掌握度() = runTest {
        val state = detail("W-1")

        assertTrue(state.loaded)
        assertFalse(state.missing)
        assertTrue(state.word)
        assertEquals("W-1", state.id)
        assertEquals(3, state.level)
        assertEquals("碗", state.hanzi)
        assertEquals("wǎn", state.pinyin)
        assertEquals("mangkuk", state.meaning[Langs.ID])
        assertEquals(listOf("量词"), state.pos)
        assertEquals(0.35, state.mastery)
        assertEquals(35, state.percent)
        assertEquals(PointStatus.Weak, state.status)
        assertEquals(4, state.reps)
        assertTrue(state.lastWrong)
        assertTrue(state.favorite)
        assertFalse(state.familiar)
        assertEquals(3, state.collocations.size)
        assertEquals(listOf("C-1"), state.chars.map { it.id })
        assertEquals("碗", state.chars.first().label)
        assertNotNull(state.audio)
        assertEquals(1, state.examples.size)
    }

    @Test
    fun 例句逐字拼音并高亮当前词() = runTest {
        val example = detail("W-1").examples.first()

        assertEquals("wǒ yào yī wǎn mǐ fàn", example.pinyin)
        assertEquals("Saya mau semangkuk nasi.", example.translation[Langs.ID])
        val bowl = assertNotNull(example.chars.firstOrNull { it.c == "碗" })
        assertTrue(bowl.highlight)
        assertEquals("wǎn", bowl.pinyin)
        // 句号没有拼音，但仍在逐字行里显示。
        assertTrue(example.chars.any { it.c == "。" })
    }

    @Test
    fun 下次复习按设备时区的日历日算() = runTest {
        assertEquals(2, detail("W-1").dueDays)
        assertEquals(5, detail("W-2").dueDays)
        // 已经到期（昨天）按「今天复习」显示。
        assertEquals(-1, detail("W-5").dueDays)
        // 还没安排复习。
        assertNull(detail("W-3").dueDays)
    }

    @Test
    fun 复习文案只显示有内容的段() = runTest {
        val strings = Strings(Langs.ZH, listOf(PointsStrings))

        assertEquals(
            "上次答错 · 下次复习 2 天后 · 已练 4 次",
            reviewText(detail("W-1"), strings),
        )
        assertEquals("下次复习 5 天后", reviewText(detail("W-2"), strings))
        assertEquals("还没安排复习", reviewText(detail("W-3"), strings))
        assertEquals("今天复习", dueLabel(-1, strings))
        assertEquals("还没安排复习", dueLabel(null, strings))
        assertEquals("薄弱", statusLabel(detail("W-1"), strings))
        assertEquals("已掌握", statusLabel(detail("W-3"), strings))
    }

    @Test
    fun 字详情有拼音读写等级与部件() = runTest {
        val state = detail("C-1")

        assertTrue(state.char)
        assertEquals("碗", state.hanzi)
        assertEquals("wǎn", state.pinyin)
        assertEquals(1, state.readLevel)
        assertEquals(2, state.writeLevel)
        assertEquals(listOf("C-2", "C-3"), state.components.map { it.id })
        assertEquals(listOf("石", "宛"), state.components.map { it.label })
        assertEquals("shí", state.components.first().pinyin)
        // 字没有释义与例句。
        assertEquals("", state.meaning[Langs.ID])
        assertTrue(state.examples.isEmpty())

        val noLevel = detail("C-2")
        assertNull(noLevel.readLevel)
        assertNull(noLevel.writeLevel)
    }

    @Test
    fun 字详情带笔顺_没有数据时为空() = runTest {
        val state = detail("C-6")

        assertTrue(state.char)
        assertEquals("口", state.hanzi)
        assertEquals(3, state.strokes.size)
        assertEquals(listOf("竖", "横折", "横"), state.strokes.map { it.name })
        assertEquals("M28 22V82", state.strokes.first().path)
        assertTrue(state.strokes.all { stroke -> stroke.median.size >= 2 })
        // 没有笔顺数据的字保持为空，字详情不显示笔顺卡。
        assertTrue(detail("C-1").strokes.isEmpty())
    }

    @Test
    fun 语法详情有句型讲解对比常错与例句() = runTest {
        val state = detail("G-1")

        assertTrue(state.grammar)
        assertEquals("因为……所以……", state.pattern)
        assertEquals("Sebab dan akibat", state.title[Langs.ID])
        assertTrue(state.explain[Langs.ID].isNotBlank())
        assertTrue(state.contrast[Langs.ID].isNotBlank())
        assertEquals(1, state.pitfalls.size)
        assertEquals("因为我没去，所以下雨了。", state.pitfalls.first().wrong)
        assertEquals("因为下雨，所以我没去。", state.pitfalls.first().right)
        assertTrue(state.pitfalls.first().note[Langs.ID].isNotBlank())
        assertEquals(1, state.examples.size)
        assertTrue(state.examples.first().pinyin.isNotBlank())
        // 语法点没有大字与词性。
        assertEquals("", state.hanzi)
        assertTrue(state.pos.isEmpty())
    }

    @Test
    fun 找不到考点时显示缺失() = runTest {
        val state = detail("W-404")

        assertTrue(state.loaded)
        assertTrue(state.missing)
        assertEquals("W-404", state.id)
        assertEquals("", state.hanzi)
    }

    @Test
    fun 收藏与已熟悉开关写入仓库并刷新状态() = runTest {
        val repos = pointsRepositories(
            words = pointsWords(),
            chars = pointsChars(),
            states = pointsStates(),
        )
        val model = PointDetailModel(repos, "W-2", clock())

        assertFalse(model.state.first().favorite)
        assertFalse(model.state.first().familiar)

        model.setFavorite(true)
        model.setFamiliar(true)

        val state = model.state.first()
        assertTrue(state.favorite)
        assertTrue(state.familiar)
        // 「已熟悉」= 已掌握（不再安排复习）。
        assertEquals(PointStatus.Mastered, state.status)
        assertEquals("已熟悉", statusLabel(state, Strings(Langs.ZH, listOf(PointsStrings))))

        model.setFavorite(false)
        model.setFamiliar(false)
        val back = model.state.first()
        assertFalse(back.favorite)
        assertFalse(back.familiar)
        assertEquals(PointStatus.Learning, back.status)
    }

    @Test
    fun 没有掌握记录的考点按未学显示() = runTest {
        val repos = pointsRepositories(
            words = pointsWords(),
            chars = pointsChars(),
            grammar = pointsGrammar(),
            states = pointsStates() - "W-5",
        )
        val state = PointDetailModel(repos, "W-5", clock()).state.first()

        assertEquals(0.0, state.mastery)
        assertEquals(PointStatus.New, state.status)
        assertFalse(state.mastered)
        assertNull(state.dueDays)
        assertEquals(0, state.reps)
        assertFalse(state.lastWrong)
    }

    private suspend fun detail(pointId: String): PointDetailUiState =
        PointDetailModel(fullPointsRepositories(), pointId, clock()).state.first()

    private fun clock() = FakeClock(POINTS_NOW)
}
