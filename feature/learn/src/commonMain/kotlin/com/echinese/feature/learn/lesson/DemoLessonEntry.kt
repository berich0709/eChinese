package com.echinese.feature.learn.lesson

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.motion.LocalMotion
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.LocalizedText
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.learning.EventContext
import com.echinese.core.model.play.Lesson
import com.echinese.core.model.play.ScoringSpec
import com.echinese.core.model.play.StemBlock
import com.echinese.core.model.play.Step
import com.echinese.core.model.route.Route
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.engine.lesson.LessonState
import com.echinese.engine.lesson.ui.done.LessonDoneScreen
import com.echinese.engine.step.api.StepMode
import com.echinese.feature.learn.study.LearnerHomeStrings
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.reflect.KClass

/**
 * Web Learner `#/demo`：3 分钟免登录互动演示课（本地离线可用，不写账号同步）。
 */
class DemoLessonEntry(
    private val repos: Repositories,
    private val runtime: LessonRuntime,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.DemoLessonRoute::class
    override val fullScreen: Boolean = true
    override val skinTier: Int = 3

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val strings = LocalStrings.current
        val motion = LocalMotion.current
        val lesson by produceState<Lesson?>(null, repos) {
            value = loadOrFallbackDemoLesson(repos)
        }
        var finishedState by remember { mutableStateOf<LessonState?>(null) }

        LessonLoadingReveal(
            loaded = lesson != null,
            skeleton = { LessonLoadingSkeleton() },
        ) {
            val activeLesson = lesson ?: return@LessonLoadingReveal
            val done = finishedState
            if (done != null) {
                LessonDoneScreen(
                    state = done,
                    streakDays = 0,
                    isGuest = false,
                    motion = motion,
                    onRetryWrong = null,
                    onContinue = { nav.back() },
                    onSignUp = {
                        nav.back()
                        nav.go(Route.LoginRoute())
                    },
                    subtitle = activeLesson.title[strings.lang],
                    onNext = null,
                    learnedPoints = emptyList(),
                    lessonOrder = 1,
                    lessonTitle = activeLesson.title[strings.lang],
                    nextLesson = null,
                    answerSheet = null,
                )
            } else {
                Box(Modifier.fillMaxSize()) {
                    runtime.Player(
                        lesson = activeLesson,
                        onClose = { nav.back() },
                        onFinished = { result -> finishedState = result },
                        mode = StepMode.Review,
                        context = EventContext("demo", activeLesson.id),
                        key = "demo:${activeLesson.id}",
                    )
                }
            }
        }
    }
}

private suspend fun loadOrFallbackDemoLesson(repos: Repositories): Lesson {
    val firstCourse = runCatching { repos.courses.courses().firstOrNull() }.getOrNull()
    if (firstCourse != null) {
        val firstLessonId = runCatching {
            repos.courses.outline(firstCourse.id).units.firstOrNull()?.lessons?.firstOrNull()?.id
        }.getOrNull()
        if (!firstLessonId.isNullOrBlank()) {
            val loaded = runCatching { repos.play.lesson(PlayIds.lesson(firstLessonId)) }.getOrNull()
            if (loaded != null && loaded.steps.isNotEmpty()) {
                return loaded.copy(steps = loaded.steps.take(5))
            }
        }
    }
    return bundledPinyinGreetingDemo()
}

private fun demoLocalized(key: String): LocalizedText = LocalizedText.of(
    "id" to (LearnerHomeStrings.id[key] ?: key),
    "en" to (LearnerHomeStrings.en[key] ?: key),
    "zh" to (LearnerHomeStrings.zh[key] ?: key),
)

private fun bundledPinyinGreetingDemo(): Lesson {
    val hanzi = LearnerHomeStrings.zh["learner.home.demo_step_hanzi"].orEmpty()
    val wordStep = Step(
        id = "demo-step-1",
        type = "word_card",
        stem = emptyList(),
        payload = buildJsonObject {
            put("hanzi", hanzi)
            put("pinyin", "ni3 hao3")
            put(
                "meaning",
                buildJsonObject {
                    put("id", LearnerHomeStrings.id["learner.home.demo_step_meaning"].orEmpty())
                    put("en", LearnerHomeStrings.en["learner.home.demo_step_meaning"].orEmpty())
                    put("zh", LearnerHomeStrings.zh["learner.home.demo_step_meaning"].orEmpty())
                },
            )
        },
    )
    val choiceStep = Step(
        id = "demo-step-2",
        type = "single_choice",
        instruction = demoLocalized("learner.home.demo_step_inst"),
        stem = listOf(
            StemBlock(
                type = "text",
                data = buildJsonObject { put("text", hanzi) },
            ),
        ),
        payload = buildJsonObject {
            put(
                "options",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("id", "a")
                            put(
                                "label",
                                buildJsonObject {
                                    put("id", LearnerHomeStrings.id["learner.home.demo_step_meaning"].orEmpty())
                                    put("en", LearnerHomeStrings.en["learner.home.demo_step_meaning"].orEmpty())
                                    put("zh", LearnerHomeStrings.zh["learner.home.demo_step_meaning"].orEmpty())
                                },
                            )
                        },
                    )
                    add(
                        buildJsonObject {
                            put("id", "b")
                            put(
                                "label",
                                buildJsonObject {
                                    put("id", LearnerHomeStrings.id["learner.home.demo_step_wrong"].orEmpty())
                                    put("en", LearnerHomeStrings.en["learner.home.demo_step_wrong"].orEmpty())
                                    put("zh", LearnerHomeStrings.zh["learner.home.demo_step_wrong"].orEmpty())
                                },
                            )
                        },
                    )
                },
            )
        },
        scoring = ScoringSpec(
            rule = "exact",
            spec = buildJsonObject { put("answer", JsonPrimitive("a")) },
        ),
    )
    return Lesson(
        id = "demo-pinyin-greetings",
        title = demoLocalized("learner.home.demo_lesson_title"),
        steps = listOf(wordStep, choiceStep),
    )
}
