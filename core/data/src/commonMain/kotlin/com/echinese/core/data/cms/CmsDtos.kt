package com.echinese.core.data.cms

import kotlinx.serialization.Serializable

/*
 * 后端内容运营模块（~/code/learn packages/modules/cms/contracts/src/cms.ts）公开只读 DTO（REQ-021）。
 * 所有可选字段提供安全默认值，旧后端返回缺省或新增字段时宽松解析不崩溃。
 */

/** 展位槽位常量。 */
object CmsSlots {
    const val COURSES_HERO = "courses_hero"
    const val HOME_NOTICE = "home_notice"
    const val HOME_BANNER = "home_banner"
    const val EXAMS_HERO = "exams_hero"
    const val SEARCH_HOT = "search_hot"
}

/** 频道匹配规则：`mode == "all"` 兜底全部课程；`mode == "tags"` 按 `anyOf` 标签匹配。 */
@Serializable
data class CmsChannelMatchRule(
    val mode: String = MODE_ALL,
    val anyOf: List<String> = emptyList(),
) {
    val isAll: Boolean get() = mode == MODE_ALL
    val isTags: Boolean get() = mode == MODE_TAGS

    companion object {
        const val MODE_ALL = "all"
        const val MODE_TAGS = "tags"
    }
}

/** GET /v1/cms/channels 返回的单个课程广场频道编排项。 */
@Serializable
data class CmsChannel(
    val slug: String,
    val label: String,
    val resolvedLocale: String = "",
    val sortOrder: Int = 0,
    val matchRule: CmsChannelMatchRule = CmsChannelMatchRule(),
    val pinnedCourseIds: List<String> = emptyList(),
    val hideWhenEmpty: Boolean = true,
)

/** 展位点击跳转目标（course / channel / exam / page）。 */
@Serializable
data class CmsPlacementAction(
    val type: String = "",
    val courseId: String? = null,
    val channelSlug: String? = null,
    val sectionSlug: String? = null,
    val surface: String? = null,
    val examId: String? = null,
    val slug: String? = null,
    val targetSlug: String? = null,
    val query: String? = null,
    val url: String? = null,
) {
    companion object {
        const val TYPE_COURSE = "course"
        const val TYPE_CHANNEL = "channel"
        const val TYPE_SECTION = "section"
        const val TYPE_EXAM = "exam"
        const val TYPE_PAGE = "page"
        const val TYPE_PLACEMENT = "placement"
        const val TYPE_PATH = "path"
        const val TYPE_SEARCH_QUERY = "search_query"
        const val TYPE_WEB_URL = "web_url"
    }
}

/** GET /v1/cms/placements 返回的单条当前生效运营展位视图。 */
@Serializable
data class CmsPlacement(
    val id: String,
    val slot: String = "",
    val renderMode: String = "template",
    val theme: String = "indigo",
    val badge: String? = null,
    val title: String = "",
    val subtitle: String? = null,
    val ctaLabel: String? = null,
    val imageUrl: String? = null,
    val action: CmsPlacementAction? = null,
    val resolvedLocale: String = "",
    val updatedAt: String = "",
)

/** GET /v1/cms/pages/{slug} 返回的静态或法务文档快照。 */
@Serializable
data class CmsPage(
    val slug: String,
    val legalDocType: String? = null,
    val revisionNo: Int = 1,
    val legalVersion: String? = null,
    val title: String = "",
    val bodyMarkdown: String = "",
    val resolvedLocale: String = "",
    val publishedAt: String = "",
)

@Serializable
internal data class CmsChannelsResponseDto(
    val channels: List<CmsChannel> = emptyList(),
)

@Serializable
internal data class CmsPlacementsResponseDto(
    val slot: String = "",
    val items: List<CmsPlacement> = emptyList(),
)

/** GET /v1/cms/notifications 返回的通知公告项。 */
@Serializable
data class CmsNotification(
    val id: String,
    val category: String = "system",
    val pinOnHome: Boolean = false,
    val title: String = "",
    val body: String = "",
    val ctaLabel: String? = null,
    val action: CmsPlacementAction? = null,
    val resolvedLocale: String = "",
    val publishedAt: String = "",
)

@Serializable
internal data class CmsNotificationsResponseDto(
    val items: List<CmsNotification> = emptyList(),
)

/** POST /v1/cms/feedback 请求体（支持游客与登录用户提交纠错或产品建议）。 */
@Serializable
data class CmsFeedbackRequest(
    val category: String,
    val sourceKind: String = "general",
    val courseId: String? = null,
    val lessonId: String? = null,
    val examId: String? = null,
    val questionId: String? = null,
    val locale: String = "zh-Hans",
    val message: String,
)

@Serializable
data class CmsFeedbackResponse(
    val id: String = "",
    val status: String = "open",
    val createdAt: String = "",
)
