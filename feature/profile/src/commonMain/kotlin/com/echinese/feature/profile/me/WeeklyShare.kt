package com.echinese.feature.profile.me

import com.echinese.core.platform.api.ShareService

/*
 * 周报分享的编排：图片优先，平台没有图片分享能力时退回文字，文字也失败再复制链接。
 * 与 Compose 解耦，单测可以直接验证「shareImage 返回 false 时调用 shareText」。
 */

/** 周报卡渲染出来的 ARGB 像素，交给平台层转成 PNG 临时文件。 */
internal data class ShareImageData(val width: Int, val height: Int, val argb: IntArray)

/** 一次分享的结果：图片 / 文字 / 复制了链接 / 都不可用。 */
internal enum class WeeklyShareOutcome { Image, Text, LinkCopied, Unavailable }

/**
 * 分享周报：先试 [ShareService.shareImage]；返回 false 时退回 [ShareService.shareText]；
 * 两者都不可用且周报有链接时，用 [copyLink] 复制链接并告诉界面。
 */
internal fun shareWeeklyReport(
    image: ShareImageData?,
    text: String,
    shareUrl: String?,
    share: ShareService,
    copyLink: (String) -> Unit,
): WeeklyShareOutcome {
    val imageShared = image != null && runCatching {
        share.shareImage(image.width, image.height, image.argb, text)
    }.getOrDefault(false)
    if (imageShared) return WeeklyShareOutcome.Image
    if (runCatching { share.shareText(text) }.getOrDefault(false)) return WeeklyShareOutcome.Text
    val url = shareUrl?.trim().orEmpty()
    if (url.isNotEmpty()) {
        copyLink(url)
        return WeeklyShareOutcome.LinkCopied
    }
    return WeeklyShareOutcome.Unavailable
}
