package com.echinese.feature.learn.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learn.prefetchCourseOfflineMedia
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.model.course.PlayIds
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.NoopMediaCache
import com.echinese.feature.learn.courses.CourseVersionsSheet
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Web Learner 课程详情页（`#/courses/:courseId`，[Route.CourseRoute]）：
 * 插件自声明 `shellMode = Browse`、`ownerTab = "courses"`，
 * 支持查看版本历史、置顶上云与真实离线媒体预取（`prefetchCourseOfflineMedia`）。
 */
class CatalogEntry(
    private val repos: Repositories,
    private val media: MediaCache = NoopMediaCache,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.CourseRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val ownerTab: String = "courses"
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val r = route as Route.CourseRoute
        val model = remember(repos, r.courseId) { CatalogModel(repos, r.courseId) }
        val state by model.state.collectAsState(CatalogUiState())
        val settings by repos.settings.settings.collectAsState()
        val scope = rememberCoroutineScope()
        val s = LocalStrings.current
        var showVersions by remember(r.courseId) { mutableStateOf(false) }

        Box(Modifier.fillMaxSize()) {
            CatalogScreen(
                state = state,
                pinned = settings.pinnedCourseId == r.courseId,
                explainFollowUi = settings.explainFollowUi,
                explainLang = settings.explainLang,
                offlineDownloaded = r.courseId in settings.downloadedCourseIds,
                includeVideos = settings.downloadIncludeVideos,
                onBack = { nav.back() },
                onLesson = { lessonId ->
                    nav.go(Route.LessonRoute(r.courseId, PlayIds.NODE, PlayIds.lesson(lessonId)))
                },
                onGuide = { unitId -> nav.go(Route.UnitRoute(r.courseId, unitId)) },
                onTogglePin = {
                    scope.launch {
                        repos.settings.update { cur ->
                            val nextPinned = if (cur.pinnedCourseId == r.courseId) null else r.courseId
                            cur.copy(pinnedCourseId = nextPinned, currentCourseId = r.courseId)
                        }
                    }
                },
                onSelectExplain = { followUi, code ->
                    scope.launch {
                        repos.settings.update { cur ->
                            if (followUi) {
                                cur.copy(explainFollowUi = true, explainLang = cur.uiLang)
                            } else {
                                cur.copy(explainFollowUi = false, explainLang = code ?: cur.explainLang)
                            }
                        }
                    }
                },
                onToggleOffline = {
                    scope.launch {
                        var downloading = false
                        var includeVids = false
                        var wifiOnly = false
                        repos.settings.update { cur ->
                            downloading = r.courseId !in cur.downloadedCourseIds
                            includeVids = cur.downloadIncludeVideos
                            wifiOnly = cur.wifiOnlyDownload
                            val nextSet = if (downloading) {
                                cur.downloadedCourseIds + r.courseId
                            } else {
                                cur.downloadedCourseIds - r.courseId
                            }
                            cur.copy(downloadedCourseIds = nextSet)
                        }
                        if (downloading) {
                            prefetchCourseOfflineMedia(
                                repos = repos,
                                media = media,
                                courseId = r.courseId,
                                includeVideos = includeVids,
                                wifiOnly = wifiOnly,
                            )
                        }
                    }
                },
                onToggleVideos = {
                    scope.launch {
                        repos.settings.update { cur ->
                            cur.copy(downloadIncludeVideos = !cur.downloadIncludeVideos)
                        }
                    }
                },
                onShowVersions = if (repos.catalog != null && state.latestVersion != null) {
                    { showVersions = true }
                } else {
                    null
                },
            )
            if (showVersions) {
                CourseVersionsSheet(
                    title = catalogTitle(state, s),
                    courseId = r.courseId,
                    packId = null,
                    catalog = repos.catalog,
                    onDismiss = { showVersions = false },
                )
            }
        }
    }
}
