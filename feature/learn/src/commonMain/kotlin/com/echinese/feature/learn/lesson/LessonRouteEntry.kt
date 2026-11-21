package com.echinese.feature.learn.lesson

import androidx.compose.runtime.Composable
import com.echinese.core.data.api.LessonResumeStore
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.api.RepositoriesV2
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.model.v2.PlayIds
import com.echinese.engine.lesson.LessonRuntime
import com.echinese.core.platform.api.AudioPlayer
import kotlin.reflect.KClass

/**
 * 课时页入口（[Route.LessonRoute]）：v2 播放 id 需要 [RepositoriesV2] 才能取预计分数、学会的考点与
 * 课程大纲里的下一课；v1 课时原样走 [LessonEntry]，行为不变。
 *
 * 注册时排在 v1 的 [LessonEntry] 前面（导航按注册顺序取第一个匹配的页面）；这不是页面实现，
 * 只是把「v1 播放 id → 原入口、v2 播放 id → 带 v2 仓库的入口」分派出去。
 */
class LessonRouteEntry(
    private val repos: Repositories,
    private val runtime: LessonRuntime,
    private val resume: LessonResumeStore,
    private val audio: AudioPlayer? = null,
    private val v2: RepositoriesV2? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.LessonRoute::class

    private val v1 = LessonEntry(repos, runtime, resume, audio)
    private val withV2 = if (v2 != null) LessonEntry(repos, runtime, resume, audio, v2) else v1

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.LessonRoute
        val entry = if (v2 != null && PlayIds.parse(r.lessonId) != null) withV2 else v1
        entry.Content(route, nav)
    }
}
