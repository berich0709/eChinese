package com.echinese.core.data.learn

import com.echinese.core.data.content.PerfLog
import com.echinese.core.platform.api.Analytics

/*
 * FX-5：不认识的组件 / 字段结构不再静默丢弃。
 *
 * - 每节课的转换结果 [LearnLessonConversion.skipped] 汇总被跳过的组件（id / type / 原因）；
 * - 学习页拿到课时内容时调用 [reportSkippedComponents]：
 *   调试包打 EchinesePerf（[PerfLog]）：learn skipped lesson=<id> count=N [type:reason, …]；
 *   埋点 learn_content_skipped：每个被跳过的组件一条，带 type / reason / courseId / lessonId。
 *   生产平台注入的是 NoopAnalytics（埋点明确禁用），接后端埋点后自动生效。
 */

/** 埋点事件名（FX-5）：不认识的组件 / 字段结构被跳过。 */
internal const val LEARN_CONTENT_SKIPPED_EVENT = "learn_content_skipped"

/** 本次课时转换有组件被跳过时记调试日志 + 埋点；没有跳过什么都不做。 */
internal fun reportSkippedComponents(
    perf: PerfLog,
    analytics: Analytics?,
    courseId: String,
    lessonId: String,
    skipped: List<LearnSkippedComponent>,
) {
    if (skipped.isEmpty()) return
    val summary = skipped.joinToString(", ") { "${it.type}:${it.reason.wire}" }
    perf.log("learn skipped lesson=$lessonId count=${skipped.size} [$summary]")
    for (component in skipped) {
        analytics?.track(
            LEARN_CONTENT_SKIPPED_EVENT,
            mapOf(
                "type" to component.type,
                "reason" to component.reason.wire,
                "courseId" to courseId,
                "lessonId" to lessonId,
            ),
        )
    }
}
