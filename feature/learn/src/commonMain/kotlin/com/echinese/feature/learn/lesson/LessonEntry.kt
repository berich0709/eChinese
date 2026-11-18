package com.echinese.feature.learn.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.content.Lesson
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.engine.lesson.LessonRuntime
import kotlin.reflect.KClass

/**
 * 课时页（[Route.LessonRoute]）：按 lessonId 取课时交给播放器；关闭或完成后回到路径。
 * L-06 在这里补完成页（E-07）、乐观进度与刷新。
 */
class LessonEntry(private val repos: Repositories, private val runtime: LessonRuntime) : ScreenEntry {
    override val route: KClass<out Route> = Route.LessonRoute::class

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.LessonRoute
        val lesson = produceState<Lesson?>(null, r.lessonId) { value = repos.courses.lesson(r.lessonId) }.value
        if (lesson == null) {
            Box(Modifier.fillMaxSize().background(LocalTokens.current.colors.bg))
            return
        }
        runtime.Player(lesson, onClose = { nav.back() }, onFinished = { nav.back() })
    }
}
