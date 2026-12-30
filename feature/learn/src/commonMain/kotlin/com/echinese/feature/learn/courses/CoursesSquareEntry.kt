package com.echinese.feature.learn.courses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.cms.CmsApi
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * 选课广场全屏二级页（[Route.CoursesSquareRoute]）：
 * 由首页「换课 →」与通知中心打开，完整复用 Figma v6 课程广场布局并带顶部返回按钮。
 */
class CoursesSquareEntry(
    private val repos: Repositories,
    private val cmsApi: CmsApi? = null,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.CoursesSquareRoute::class
    override val fullScreen: Boolean = true

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val settings by repos.settings.settings.collectAsState()
        val state by produceState(initialValue = CoursesUiState(), repos, cmsApi, settings.currentCourseId, settings.uiLang) {
            loadCachedCoursesState(repos)?.let { value = it }
            value = loadCoursesState(repos, cmsApi = cmsApi, locale = settings.uiLang)
        }
        val scope = rememberCoroutineScope()
        CoursesScreen(
            state = state,
            nav = nav,
            onSelectCourse = { courseId ->
                scope.launch {
                    try {
                        repos.settings.update { it.copy(currentCourseId = courseId) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            },
            onBack = nav::back,
            catalog = repos.catalog,
            cmsApi = cmsApi,
        )
    }
}
