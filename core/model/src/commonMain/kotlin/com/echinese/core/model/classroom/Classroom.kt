package com.echinese.core.model.classroom

import com.echinese.core.model.LocalizedText
import com.echinese.core.model.route.Route
import kotlinx.serialization.Serializable

@Serializable
data class Org(val id: String, val name: String)

@Serializable
data class ClassInfo(
    val id: String,
    val orgId: String,
    val orgName: String,
    val name: String,
    val teacherName: String? = null,
    val schedule: String? = null,
)

/** 作业：指向一个课时节点或一套试卷（[target]）。 */
@Serializable
data class Assignment(
    val id: String,
    val classId: String,
    val title: String,
    /** lesson / writing / speaking / paper …… */
    val kind: String,
    val target: Route? = null,
    val dueAtMs: Long? = null,
    val progressDone: Int = 0,
    val progressTotal: Int = 0,
    /** 老师评分与评语（批改后才有）。 */
    val teacherScore: Int? = null,
    val teacherComment: String? = null,
    val done: Boolean = false,
)

/** 统一考试：按时间段开考，必须在线。 */
@Serializable
data class ScheduledExam(
    val id: String,
    val classId: String,
    val paperId: String,
    val title: LocalizedText,
    val opensAtMs: Long,
    val closesAtMs: Long,
)

@Serializable
data class Notice(val id: String, val classId: String, val text: String, val author: String, val atMs: Long)
