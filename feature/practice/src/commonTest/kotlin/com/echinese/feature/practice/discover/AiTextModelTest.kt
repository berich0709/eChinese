package com.echinese.feature.practice.discover

import com.echinese.core.data.ai.MockReadingTexts
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import com.echinese.core.model.ai.AiText
import com.echinese.core.model.study.KnowledgeState
import com.echinese.core.model.syllabus.KnowledgePoint
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.fake.FakeAudioPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** C-2：学过的词、离线精选课文、读后题判分、换一篇与朗读状态。 */
class AiTextModelTest {

    @Test
    fun 探索文案表三语键一致() {
        assertTrue(DiscoverStrings.problems().isEmpty(), DiscoverStrings.problems().joinToString())
    }

    @Test
    fun 学过的词只取reps大于0的word考点() = runTest {
        val study = FakeAiTextStudy(
            goalState = MutableStateFlow(aiTextGoal()),
            states = mapOf(
                "W-1" to KnowledgeState("W-1", reps = 2),
                "W-2" to KnowledgeState("W-2", reps = 0),
                "C-1" to KnowledgeState("C-1", reps = 3),
                "G-1" to KnowledgeState("G-1", reps = 4),
            ),
        )
        val syllabus = FakeAiTextSyllabus(
            listOf(KnowledgePoint.Word(id = "W-1", level = 3, hanzi = "菜单", pinyin = "càidān")),
        )
        val ai = FakeReadingAiService(listOf(MockReadingTexts.forLevel(3, Langs.ID)))
        val model = model(ai, study, syllabus)

        model.load()

        val call = ai.readingCalls.single()
        assertEquals(listOf("菜单"), call.knownWords)
        assertEquals("HSK 3", call.context.hskLevel)
        assertEquals("hsk3", call.context.courseId)
        assertEquals(Langs.ID, call.context.lang)
        assertTrue(model.state.value.loaded)
        assertEquals("reading-hsk3-meal", model.state.value.text?.id)
    }

    @Test
    fun 课文生成失败时显示联网与精选课文入口() = runTest {
        val ai = FakeReadingAiService(listOf(null))
        val model = model(ai)

        model.load()

        var state = model.state.value
        assertTrue(state.loaded)
        assertTrue(state.needsNetwork)
        assertNull(state.text)
        assertEquals("reading-hsk1-day", state.featured?.id)

        model.useFeatured()

        state = model.state.value
        assertFalse(state.needsNetwork)
        assertTrue(state.fromFeatured)
        assertEquals("reading-hsk1-day", state.text?.id)
    }

    @Test
    fun 读后题按选项判分并累计答对数() = runTest {
        val text = text()
        val model = model(FakeReadingAiService(listOf(text)))
        model.load()
        model.startQuiz()

        var state = model.state.value
        assertEquals(AiTextStage.Quiz, state.stage)
        assertEquals(0, state.quiz?.index)
        assertNull(state.quiz?.selected)

        model.selectAnswer(text.questions[0].answerIndex)

        state = model.state.value
        assertTrue(state.quiz?.revealed == true)
        assertEquals(1, state.quiz?.correctCount)
        assertEquals(text.questions[0].answerIndex, state.quiz?.selected)

        model.nextQuestion()
        assertEquals(1, model.state.value.quiz?.index)
        assertNull(model.state.value.quiz?.selected)

        model.selectAnswer(text.questions[1].answerIndex + 1)

        state = model.state.value
        assertTrue(state.quiz?.revealed == true)
        assertEquals(1, state.quiz?.correctCount)

        while (model.state.value.stage == AiTextStage.Quiz && model.state.value.quiz?.index != text.questions.lastIndex) {
            model.nextQuestion()
            val quiz = model.state.value.quiz ?: break
            model.selectAnswer(text.questions[quiz.index].answerIndex)
        }
        model.nextQuestion()
        assertEquals(AiTextStage.Result, model.state.value.stage)
    }

    @Test
    fun 整份读后题得分与答案文字() {
        val text = text()

        assertEquals(
            text.questions.size,
            aiTextScore(text.questions, text.questions.map { it.answerIndex }),
        )
        assertEquals(0, aiTextScore(text.questions, List(text.questions.size) { null }))
        assertEquals(text.questions[0].options[0], aiTextAnswerText(text.questions[0]))
        assertFalse(gradeAiTextQuestion(text.questions[0], null))
        assertTrue(gradeAiTextQuestion(text.questions[0], text.questions[0].answerIndex))
    }

    @Test
    fun 换一篇会请求下一篇并回到课文开头() = runTest {
        val first = text()
        val second = first.copy(id = "second", title = "第二篇")
        val ai = FakeReadingAiService(listOf(first, second))
        val model = model(ai)
        model.load()
        model.toggleSentence(0)
        model.startQuiz()
        assertEquals(AiTextStage.Quiz, model.state.value.stage)

        model.swap()

        val state = model.state.value
        assertEquals("second", state.text?.id)
        assertEquals(AiTextStage.Reading, state.stage)
        assertNull(state.quiz)
        assertNull(state.expandedSentence)
        assertFalse(state.fromFeatured)
        assertEquals(2, ai.readingCalls.size)
    }

    @Test
    fun 朗读全文用tts并可停止() = runTest {
        val text = text()
        val audio = FakeAudioPlayer()
        val model = model(FakeReadingAiService(listOf(text)), audio = audio)
        model.load()

        model.playAll()

        assertTrue(model.state.value.playingAll)
        assertEquals("tts:" + text.sentences.joinToString(separator = "") { it.zh }, audio.played.single().first)

        model.playAll()

        assertFalse(model.state.value.playingAll)
        assertEquals(1, audio.played.size)
    }

    @Test
    fun tts失败后隐藏朗读并清除跟读() = runTest {
        val text = text()
        val audio = FakeAudioPlayer()
        val model = model(FakeReadingAiService(listOf(text)), audio = audio)
        model.load()
        model.toggleFollow()
        assertTrue(model.state.value.followRead)

        val job = backgroundScope.launch { model.observeAudio() }
        runCurrent()
        audio.state.value = AudioState.Failed("tts:你好", "tts_init_failed")
        runCurrent()

        assertFalse(model.state.value.ttsAvailable)
        assertFalse(model.state.value.followRead)
        assertFalse(model.state.value.playingAll)
        job.cancel()
    }

    private fun text(): AiText = MockReadingTexts.forLevel(3, Langs.ID)

    private fun model(
        ai: FakeReadingAiService,
        study: FakeAiTextStudy = FakeAiTextStudy(MutableStateFlow(aiTextGoal()), emptyMap()),
        syllabus: FakeAiTextSyllabus = FakeAiTextSyllabus(emptyList()),
        audio: FakeAudioPlayer = FakeAudioPlayer(),
    ): AiTextModel = AiTextModel(
        ai = ai,
        study = study,
        syllabus = syllabus,
        goal = MutableStateFlow(aiTextGoal()),
        settings = MutableStateFlow(aiTextUserSettings()),
        audio = audio,
    )
}
