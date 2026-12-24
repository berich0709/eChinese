package com.echinese.feature.learn.courses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.echinese.core.data.api.CourseCatalogDiscovery
import com.echinese.core.designsystem.components.basic.BadgeTone
import com.echinese.core.designsystem.components.basic.ECard
import com.echinese.core.designsystem.components.basic.StatusBadge
import com.echinese.core.designsystem.components.button.GhostButton
import com.echinese.core.designsystem.components.overlay.BottomSheet
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import kotlinx.coroutines.CancellationException

/** 版本历史弹窗展示条目（融合课程版本历史与内容包发布记录）。 */
internal data class CourseVersionHistoryItem(
    val contentVersion: String,
    val publishedAt: String? = null,
    val contentHash: String? = null,
    val isActive: Boolean = false,
)

/**
 * 加载课程发布版本历史（REQ-020）：
 * 优先请求 `GET /v1/catalog/courses/{courseId}/versions`，若结果为空且提供 [packId]
 * 则回退查询 `GET /v1/delivery/packs/{packId}/releases`；离线 / 异常优雅返回空列表。
 */
internal suspend fun loadCourseVersionHistory(
    catalog: CourseCatalogDiscovery?,
    courseId: String,
    packId: String? = null,
): List<CourseVersionHistoryItem> {
    if (catalog == null) return emptyList()
    val versions = try {
        catalog.courseVersions(courseId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
    if (versions.isNotEmpty()) {
        return versions.map { v ->
            CourseVersionHistoryItem(
                contentVersion = v.contentVersion,
                publishedAt = v.publishedAt,
                contentHash = v.contentHash,
                isActive = v.isActive,
            )
        }
    }
    val pid = packId?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
    val releases = try {
        catalog.packReleases(pid)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
    return releases.mapIndexed { index, r ->
        CourseVersionHistoryItem(
            contentVersion = r.contentVersion,
            publishedAt = r.publishedAt,
            contentHash = r.contentHash,
            isActive = index == 0,
        )
    }
}

/** 从 ISO-8601 时间戳提取人类可读日期（如 `2026-12-20T08:00:00Z` -> `2026-12-20`）。 */
internal fun formatPublishedDate(iso: String?): String {
    val raw = iso?.trim().orEmpty()
    if (raw.isEmpty()) return ""
    val tIndex = raw.indexOf('T')
    return if (tIndex >= 10) raw.substring(0, tIndex) else raw.take(16)
}

/** 缩略内容 hash（如 `sha256:abcdef1234...` -> `abcdef12`）。 */
internal fun shortContentHash(hash: String?): String {
    val raw = hash?.trim().orEmpty()
    if (raw.isEmpty()) return ""
    val body = raw.substringAfter("sha256:", raw)
    return body.take(8)
}

/** 课程发布版本历史底部面板（点击课程广场或课程详情页版本徽章弹出）。 */
@Composable
internal fun CourseVersionsSheet(
    title: String,
    courseId: String,
    packId: String?,
    catalog: CourseCatalogDiscovery?,
    onDismiss: () -> Unit,
) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val state by produceState<VersionsSheetState>(
        initialValue = VersionsSheetState.Loading,
        catalog,
        courseId,
        packId,
    ) {
        value = VersionsSheetState.Loaded(loadCourseVersionHistory(catalog, courseId, packId))
    }

    BottomSheet(onDismiss = onDismiss) {
        EText(
            text = s["learn.courses.versions.title"],
            style = TextStyles.H2,
            color = t.colors.ink,
            maxLines = 1,
        )
        if (title.isNotBlank()) {
            Spacer(Modifier.height(t.spacing.xs))
            EText(
                text = title,
                style = TextStyles.Small,
                color = t.colors.muted,
                maxLines = 2,
            )
        }
        Spacer(Modifier.height(t.spacing.lg))
        when (val current = state) {
            VersionsSheetState.Loading -> EText(
                text = s["learn.courses.versions.loading"],
                style = TextStyles.Body,
                color = t.colors.muted,
            )
            is VersionsSheetState.Loaded -> {
                if (current.items.isEmpty()) {
                    EText(
                        text = s["learn.courses.versions.empty"],
                        style = TextStyles.Body,
                        color = t.colors.muted,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                        current.items.forEach { item ->
                            VersionHistoryRow(item)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(t.spacing.xl))
        GhostButton(
            text = s["learn.courses.versions.close"],
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun VersionHistoryRow(item: CourseVersionHistoryItem) {
    val t = LocalTokens.current
    val s = LocalStrings.current
    val date = formatPublishedDate(item.publishedAt)
    val shortHash = shortContentHash(item.contentHash)
    ECard(
        modifier = Modifier.fillMaxWidth(),
        padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EText(
                    text = "v${item.contentVersion}",
                    style = TextStyles.Title,
                    color = t.colors.ink,
                    maxLines = 1,
                )
                if (item.isActive) {
                    StatusBadge(text = s["learn.courses.versions.active"], tone = BadgeTone.Brand)
                }
            }
            val meta = buildString {
                if (date.isNotEmpty()) append(s.format("learn.courses.versions.published", date))
                if (shortHash.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(shortHash)
                }
            }
            if (meta.isNotEmpty()) {
                EText(
                    text = meta,
                    style = TextStyles.Micro,
                    color = t.colors.muted,
                    maxLines = 1,
                )
            }
        }
    }
}

private sealed interface VersionsSheetState {
    data object Loading : VersionsSheetState
    data class Loaded(val items: List<CourseVersionHistoryItem>) : VersionsSheetState
}
