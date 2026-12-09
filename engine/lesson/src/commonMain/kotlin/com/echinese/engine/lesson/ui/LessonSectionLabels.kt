package com.echinese.engine.lesson.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 播放页环节标签的补充文案（kind → 环节标题）。
 *
 * 本地演示课的环节 kind 是固定五种，走 [com.echinese.engine.lesson.LessonStrings]；
 * 后端课程的 kind 是后端的环节 id（se_…），宿主从课程大纲拿到环节标题后放进这里，
 * 播放页就用标题作标签，不显示 se_ id。默认空表：没提供时未知环节显示通用「环节」。
 */
val LocalLessonSectionLabels = staticCompositionLocalOf<Map<String, String>> { emptyMap() }
