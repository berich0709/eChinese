package com.echinese.feature.classroom

import com.echinese.core.data.api.Repositories
import com.echinese.core.model.classroom.Assignment
import com.echinese.core.model.classroom.ClassInfo
import com.echinese.core.model.classroom.Notice
import com.echinese.core.model.classroom.ScheduledExam
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** 班级 Tab 的不可变界面状态。[loaded] 为 false 时还在读第一个班，不显示空态。 */
internal data class ClassUiState(
    val classInfo: ClassInfo? = null,
    val exams: List<ScheduledExam> = emptyList(),
    val assignments: List<Assignment> = emptyList(),
    val notices: List<Notice> = emptyList(),
    /** 生成这份状态时的时钟快照，用于统一考试倒计时和作业截止提示。 */
    val nowMs: Long = 0L,
    val loaded: Boolean = false,
)

/**
 * 取第一个班，再把它的统一考试、作业、通知拼成 [ClassUiState]。
 * 没有班级时给出 [ClassUiState.loaded] = true 的空态；当前时间只从注入的 [Clock] 取。
 */
internal class ClassModel(
    private val repos: Repositories,
    private val clock: Clock,
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: Flow<ClassUiState> = repos.classes.classes().flatMapLatest { classes ->
        val classInfo = classes.firstOrNull()
        if (classInfo == null) {
            flowOf(ClassUiState(nowMs = clock.nowMs(), loaded = true))
        } else {
            combine(
                repos.classes.scheduledExams(classInfo.id),
                repos.classes.assignments(classInfo.id),
                repos.classes.notices(classInfo.id),
            ) { exams, assignments, notices ->
                ClassUiState(
                    classInfo = classInfo,
                    exams = exams.sortedBy { it.opensAtMs },
                    assignments = assignments,
                    notices = notices.sortedByDescending { it.atMs },
                    nowMs = clock.nowMs(),
                    loaded = true,
                )
            }
        }
    }
}
