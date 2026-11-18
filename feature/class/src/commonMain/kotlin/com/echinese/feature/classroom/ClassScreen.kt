package com.echinese.feature.classroom

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.echinese.core.designsystem.components.basic.SectionTitle
import com.echinese.core.designsystem.components.text.EText
import com.echinese.core.designsystem.components.text.TextStyles
import com.echinese.core.designsystem.i18n.LocalStrings
import com.echinese.core.designsystem.tokens.LocalTokens
import com.echinese.core.model.ext.Navigator
import com.echinese.core.model.route.Route

/**
 * 班级 Tab（原型 #s-class）：页标题、机构行、统一考试卡、作业列表、通知列表。
 * 整页一个 LazyColumn；没有班级时只显示空态和加入入口。
 */
@Composable
internal fun ClassScreen(state: ClassUiState, nav: Navigator) {
    val t = LocalTokens.current
    val strings = LocalStrings.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(t.colors.bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = t.spacing.page,
            end = t.spacing.page,
            top = t.spacing.xs,
            bottom = t.spacing.xxl,
        ),
    ) {
        item(key = "title") {
            EText(
                text = strings["class.title"],
                modifier = Modifier.padding(bottom = t.spacing.md),
                style = TextStyles.PageTitle,
            )
        }

        val classInfo = state.classInfo
        if (classInfo == null) {
            if (state.loaded) {
                item(key = "empty") {
                    ClassEmptyState(onJoin = { nav.go(Route.ScanRoute) })
                }
            }
        } else {
            item(key = "org") { ClassOrgRow(classInfo) }

            state.exams.firstOrNull()?.let { exam ->
                item(key = "exam-${exam.id}") {
                    ClassExamCard(
                        exam = exam,
                        nowMs = state.nowMs,
                        lang = strings.lang,
                        onStart = {
                            examRoute(exam, examAvailability(exam.opensAtMs, exam.closesAtMs, state.nowMs))
                                ?.let(nav::go)
                        },
                    )
                }
            }

            item(key = "assignments-title") {
                SectionTitle(strings["class.section.assignments"])
            }
            if (state.assignments.isEmpty()) {
                item(key = "assignments-empty") {
                    EmptySection(strings["class.assignment.empty"])
                }
            } else {
                items(state.assignments, key = { "assignment-${it.id}" }) { assignment ->
                    ClassAssignmentRow(
                        assignment = assignment,
                        teacherName = classInfo.teacherName,
                        nowMs = state.nowMs,
                        onOpen = nav::go,
                    )
                }
            }

            item(key = "notices-title") {
                SectionTitle(strings["class.section.notices"])
            }
            if (state.notices.isEmpty()) {
                item(key = "notices-empty") {
                    EmptySection(strings["class.notice.empty"])
                }
            } else {
                items(state.notices, key = { "notice-${it.id}" }) { notice ->
                    ClassNoticeCard(notice)
                }
            }
        }
    }
}

@Composable
private fun EmptySection(message: String) {
    val t = LocalTokens.current
    EText(
        text = message,
        modifier = Modifier.fillMaxWidth().padding(bottom = t.spacing.md),
        style = TextStyles.Body,
        color = t.colors.muted,
    )
}
