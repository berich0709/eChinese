package com.echinese.core.data.content

import com.echinese.core.model.course.CourseLesson
import com.echinese.core.model.course.CourseOutline

/*
 * 内容读取来源（EchinesePerf 日志）：仓库层 outline / lesson 的日志要写下层这一次实际从哪读到的，
 * 不能把安装包 / 内存 / 本机缓存读到的都记成 network。
 */

/** 日志里的来源名，与下层课程包 / 目录日志保持同一套词。 */
object ContentSources {
    const val MEMORY = "memory"
    const val LOCAL = "local"
    const val BUNDLE = "bundle"
    const val NETWORK = "network"
}

/** 一次内容读取的结果与它实际命中的来源。 */
data class SourcedContent<T>(val value: T, val source: String)

/** 能如实报告一次读取来源的内容接口（后端课程实现）；不实现的按 network 记。 */
interface SourceReportingContentApi {
    suspend fun courseWithSource(courseId: String, knownVersion: Int?): SourcedContent<CourseOutline>?
    suspend fun lessonWithSource(
        lessonId: String,
        knownVersion: Int?,
        capabilities: String?,
    ): SourcedContent<CourseLesson>?
}
