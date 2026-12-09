package com.echinese.core.data.learn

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
