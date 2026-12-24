package com.echinese.feature.profile.learnerme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.echinese.core.data.api.Repositories
import com.echinese.core.data.learn.prefetchCourseOfflineMedia
import com.echinese.core.designsystem.components.learner.LearnerBackLink
import com.echinese.core.designsystem.components.learner.LearnerCalloutBar
import com.echinese.core.designsystem.components.learner.LearnerCalloutTone
import com.echinese.core.designsystem.components.learner.LearnerPillCta
import com.echinese.core.designsystem.components.learner.LearnerPillStyle
import com.echinese.core.designsystem.components.learner.LearnerSectionHead
import com.echinese.core.designsystem.components.learner.LearnerSoftCard
import com.echinese.core.designsystem.components.learner.LearnerSoftTag
import com.echinese.core.designsystem.components.learner.LearnerSurfaceCard
import com.echinese.core.designsystem.components.learner.LearnerTagTone
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalExplainLang
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.i18n.str
import com.echinese.core.designsystem.icons.EIcon
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.designsystem.slot.ScreenEntry
import com.echinese.core.designsystem.slot.ScreenShellMode
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.course.CourseSummary
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.NoopMediaCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.reflect.KClass

/**
 * Figma & Web `#/offline` 离线内容包管理二级页（[Route.StorageRoute]）：
 * 插件自声明 `shellMode = Browse`、`ownerTab = "me"`，下载时真实调用 `prefetchCourseOfflineMedia`。
 */
class OfflinePacksEntry(
    private val repos: Repositories,
    private val media: MediaCache = NoopMediaCache,
) : ScreenEntry {
    override val route: KClass<out Route> = Route.StorageRoute::class
    override val fullScreen: Boolean = false
    override val shellMode: ScreenShellMode = ScreenShellMode.Browse
    override val ownerTab: String = "me"
    override val skinTier: Int = 2

    @Composable
    override fun Content(route: Route, nav: Navigator) {
        val settings by repos.settings.settings.collectAsState()
        val scope = rememberCoroutineScope()
        val courses by produceState(initialValue = emptyList<CourseSummary>(), key1 = repos) {
            value = try {
                repos.courses.courses()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
        val c = LocalTokens.current.colors
        val s = LocalStrings.current
        val explainLang = LocalExplainLang.current
        val perLessonMb = if (settings.downloadIncludeVideos) 8 else 2
        val downloadedSet = settings.downloadedCourseIds
        val totalMb = courses.filter { it.id in downloadedSet }
            .sumOf { it.lessonCount.coerceAtLeast(6) * perLessonMb }

        LazyColumn(
            modifier = Modifier.fillMaxSize().background(c.bg),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "back") {
                LearnerBackLink(text = str("nav.back"), onClick = nav::back)
            }
            item(key = "summary") {
                LearnerSoftCard(gap = 10.dp) {
                    LearnerSectionHead(
                        title = s["learner.me.storage_title"],
                        trailing = {
                            EText(
                                text = s.format("learner.me.storage_subtitle", downloadedSet.size, totalMb),
                                style = TextStyles.Small.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = c.brand,
                            )
                        },
                    )
                    LearnerCalloutBar(text = s["learner.me.storage_reassurance"], tone = LearnerCalloutTone.Info)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Checkbox) {
                                scope.launch {
                                    repos.settings.update { cur ->
                                        cur.copy(downloadIncludeVideos = !cur.downloadIncludeVideos)
                                    }
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val boxShape = RoundedCornerShape(4.dp)
                        val checked = settings.downloadIncludeVideos
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(boxShape)
                                .background(if (checked) c.brand else c.card, boxShape)
                                .border(1.dp, if (checked) c.brand else c.line, boxShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checked) EIcon(EIcons.Check, c.onBrand, size = 12.dp)
                        }
                        EText(
                            text = str("learn.catalog.offline_include_videos"),
                            modifier = Modifier.weight(1f),
                            style = TextStyles.Small,
                            color = c.ink2,
                        )
                    }
                    if (downloadedSet.isNotEmpty()) {
                        LearnerPillCta(
                            text = s["learner.me.storage_clear_all"],
                            style = LearnerPillStyle.DangerOutline,
                            onClick = {
                                scope.launch {
                                    repos.settings.update { it.copy(downloadedCourseIds = emptySet()) }
                                    runCatching { media.clear() }
                                }
                            },
                        )
                    }
                }
            }

            items(courses, key = { it.id }) { course ->
                val cached = course.id in downloadedSet
                val estMb = course.lessonCount.coerceAtLeast(6) * perLessonMb
                LearnerSurfaceCard(gap = 8.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                LearnerSoftTag(text = "HSK ${course.level.coerceAtLeast(1)}", tone = LearnerTagTone.Brand)
                                if (cached) {
                                    LearnerSoftTag(text = s["learner.me.storage_ready"], tone = LearnerTagTone.Green)
                                }
                            }
                            EText(
                                text = course.title[explainLang].ifBlank { course.title[s.lang] }.ifBlank { course.id },
                                style = TextStyles.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                color = c.ink,
                            )
                            EText(
                                text = s.format("learn.catalog.offline_est_size", estMb),
                                style = TextStyles.Small.copy(fontSize = 12.sp),
                                color = c.muted,
                            )
                        }
                        LearnerPillCta(
                            text = str(if (cached) "learn.catalog.offline_remove" else "learn.catalog.offline_download"),
                            style = if (cached) LearnerPillStyle.Outline else LearnerPillStyle.Solid,
                            onClick = {
                                scope.launch {
                                    val downloading = !cached
                                    var includeVids = false
                                    var wifiOnly = false
                                    repos.settings.update { cur ->
                                        includeVids = cur.downloadIncludeVideos
                                        wifiOnly = cur.wifiOnlyDownload
                                        val next = if (downloading) {
                                            cur.downloadedCourseIds + course.id
                                        } else {
                                            cur.downloadedCourseIds - course.id
                                        }
                                        cur.copy(downloadedCourseIds = next)
                                    }
                                    if (downloading) {
                                        prefetchCourseOfflineMedia(
                                            repos = repos,
                                            media = media,
                                            courseId = course.id,
                                            includeVideos = includeVids,
                                            wifiOnly = wifiOnly,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
