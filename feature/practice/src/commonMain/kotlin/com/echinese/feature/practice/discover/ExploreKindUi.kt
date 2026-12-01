package com.echinese.feature.practice.discover

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.tokens.Palette
import com.echinese.core.model.explore.ExploreItem
import com.echinese.core.model.explore.ExploreKind

/** 内容类型的文案键（视频 / 阅读 / 文化 / 考试），列表卡片与详情页共用。 */
internal fun exploreKindLabelKey(kind: ExploreKind): String = when (kind) {
    ExploreKind.Video -> "discover.kind.video"
    ExploreKind.Reading -> "discover.kind.reading"
    ExploreKind.Culture -> "discover.kind.culture"
    ExploreKind.ExamNews -> "discover.kind.exam"
}

/** 封面色：视频墨蓝、阅读墨绿、文化赭石、考试朱红（与原型四种封面色一致）。 */
internal fun exploreCoverColor(kind: ExploreKind, colors: Palette) = when (kind) {
    ExploreKind.Video -> colors.coverInk
    ExploreKind.Reading -> colors.coverGreen
    ExploreKind.Culture -> colors.coverOchre
    ExploreKind.ExamNews -> colors.coverRed
}

/** 封面上的「视频 · 6 分钟」；类型名是界面文案，分钟来自内容数据。 */
internal fun exploreCoverLabel(item: ExploreItem, strings: Strings): String {
    val kind = strings[exploreKindLabelKey(item.kind)]
    return if (item.minutes > 0) {
        strings.format("discover.cover.meta", kind, strings.format("discover.minutes", item.minutes))
    } else {
        kind
    }
}
