package com.echinese.core.data.learn

import com.echinese.core.model.learn.LearnCatalogCourse

/** 选课表的一格：「级别/目的」→ 后端 courseId。 */
internal data class Slot(val level: Int, val purpose: String, val courseId: String)

/** 课程目录元数据。[republished]：同一 contentVersion 的内容 hash 变了（重发）；读文档时要跳过缓存。 */
internal data class CatalogMeta(val course: LearnCatalogCourse, val republished: Boolean = false)
