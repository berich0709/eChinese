package com.echinese.core.data.learn

/**
 * 后端课程转换器版本（不是课程包 contentVersion）。
 *
 * 改了组件适配器（LearnComponentAdapter 系列）或结构转换（toCourseOutline / convertLesson）就加一：
 * v2_outline / v2_lesson 的缓存键带上它（见 content/ContentRepositories.kt 的 convertedCacheKey），
 * App 升级后转换逻辑变了、课程 contentVersion 没变，旧转换产物也不会继续被使用。
 */
// XLG-FX-7：转换产物多了选项排版（layout / columns），真机上旧缓存（r4）导致新排版不生效，升一版让旧缓存失效。
// XLG-CS-6：课程大纲 / 课时多了 goals（学习目的路线与当前课气泡用），升一版让旧缓存失效。
// XLG-CS-3：选择题去掉按内容选的 layout / columns（单选 / 多选统一列表），转换产物变了，升一版让旧缓存失效。
// REQ-010 & showTargets：后端题映射真实考点并在课程开启 showTargets 时附带判分后展示考点列表，升一版让旧缓存失效。
internal const val LEARN_CONVERSION_REV = 9

/*
 * 后端内容版本是 semver（如 0.1.0）；core:model 的 version 是 Int。
 * 转成 major * 1_000_000 + minor * 1_000 + patch（各段压到 0..999，避免越界 / 进位串版）。
 */
internal fun learnVersionInt(contentVersion: String): Int {
    val parts = contentVersion.trim().split('.')
    val major = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 999) ?: 0
    val minor = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 999) ?: 0
    val patch = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 999) ?: 0
    return major * 1_000_000 + minor * 1_000 + patch
}

/** 后端课程内容错误（文档不合法、版本缺失、网络失败等）；学习页由现有仓库显示错误态。 */
class LearnContentException(message: String, cause: Throwable? = null) : Exception(message, cause)
