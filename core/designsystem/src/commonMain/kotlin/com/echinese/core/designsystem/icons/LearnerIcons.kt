package com.echinese.core.designsystem.icons

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector

/** 顶栏搜索按钮点击信号：每次点击递增，课程目录页监听并自动聚焦搜索框。 */
val LocalCourseSearchTrigger = staticCompositionLocalOf { 0 }

/**
 * Web Learner 扩展线性图标（24x24 画布，2px 圆头描边，零位图）。
 * 保持独立文件以免影响 EIcons.All 的既有契约单测。
 */
object LearnerIcons {
    val Home: ImageVector by lazy {
        icon("LearnerHome") {
            linearPath {
                moveTo(3.5f, 10.5f)
                lineTo(12f, 3.5f)
                lineTo(20.5f, 10.5f)
            }
            linearPath {
                moveTo(5.5f, 9.5f)
                lineTo(5.5f, 19.5f)
                arcTo(1f, 1f, 0f, false, false, 6.5f, 20.5f)
                lineTo(17.5f, 20.5f)
                arcTo(1f, 1f, 0f, false, false, 18.5f, 19.5f)
                lineTo(18.5f, 9.5f)
            }
            linearPath {
                moveTo(9.5f, 20.5f)
                lineTo(9.5f, 14f)
                lineTo(14.5f, 14f)
                lineTo(14.5f, 20.5f)
            }
        }
    }

    val BookOpen: ImageVector by lazy {
        icon("LearnerBookOpen") {
            linearPath {
                moveTo(12f, 6.5f)
                arcTo(4.5f, 4.5f, 0f, false, false, 7.5f, 4.5f)
                lineTo(3.5f, 4.5f)
                lineTo(3.5f, 18.5f)
                lineTo(7.5f, 18.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 12f, 20.5f)
                close()
            }
            linearPath {
                moveTo(12f, 6.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 16.5f, 4.5f)
                lineTo(20.5f, 4.5f)
                lineTo(20.5f, 18.5f)
                lineTo(16.5f, 18.5f)
                arcTo(4.5f, 4.5f, 0f, false, false, 12f, 20.5f)
                close()
            }
        }
    }

    val History: ImageVector by lazy {
        icon("LearnerHistory") {
            linearPath {
                moveTo(3.5f, 12f)
                arcTo(8.5f, 8.5f, 0f, true, false, 6f, 6f)
                lineTo(3.5f, 8.5f)
            }
            linearPath {
                moveTo(3.5f, 4f)
                lineTo(3.5f, 8.5f)
                lineTo(8f, 8.5f)
            }
            linearPath {
                moveTo(12f, 7.5f)
                lineTo(12f, 12f)
                lineTo(15f, 14f)
            }
        }
    }

    val Pin: ImageVector by lazy {
        icon("LearnerPin") {
            linearPath {
                moveTo(9f, 4f)
                lineTo(15f, 4f)
                lineTo(14f, 10f)
                lineTo(17f, 13f)
                lineTo(7f, 13f)
                lineTo(10f, 10f)
                close()
            }
            linearPath {
                moveTo(12f, 13f)
                lineTo(12f, 20f)
            }
        }
    }

    val Share: ImageVector by lazy {
        icon("LearnerShare") {
            linearPath {
                moveTo(12f, 3.5f)
                lineTo(12f, 15f)
                moveTo(8f, 7.5f)
                lineTo(12f, 3.5f)
                lineTo(16f, 7.5f)
            }
            linearPath {
                moveTo(5f, 13f)
                lineTo(5f, 19f)
                arcTo(1.5f, 1.5f, 0f, false, false, 6.5f, 20.5f)
                lineTo(17.5f, 20.5f)
                arcTo(1.5f, 1.5f, 0f, false, false, 19f, 19f)
                lineTo(19f, 13f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        icon("LearnerTrash") {
            linearPath {
                moveTo(4f, 7f)
                lineTo(20f, 7f)
                moveTo(9.5f, 7f)
                lineTo(9.5f, 4.5f)
                lineTo(14.5f, 4.5f)
                lineTo(14.5f, 7f)
            }
            linearPath {
                moveTo(6.5f, 7f)
                lineTo(7.5f, 19.5f)
                arcTo(1f, 1f, 0f, false, false, 8.5f, 20.5f)
                lineTo(15.5f, 20.5f)
                arcTo(1f, 1f, 0f, false, false, 16.5f, 19.5f)
                lineTo(17.5f, 7f)
            }
        }
    }

    val ArrowLeft: ImageVector by lazy {
        icon("LearnerArrowLeft") {
            linearPath {
                moveTo(19f, 12f)
                lineTo(5f, 12f)
                moveTo(11f, 6f)
                lineTo(5f, 12f)
                lineTo(11f, 18f)
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        icon("LearnerArrowRight") {
            linearPath {
                moveTo(5f, 12f)
                lineTo(19f, 12f)
                moveTo(13f, 6f)
                lineTo(19f, 12f)
                lineTo(13f, 18f)
            }
        }
    }

    val MoreHorizontal: ImageVector by lazy {
        icon("LearnerMoreHorizontal") {
            linearPath {
                moveTo(5.5f, 12f)
                lineTo(6.5f, 12f)
                moveTo(11.5f, 12f)
                lineTo(12.5f, 12f)
                moveTo(17.5f, 12f)
                lineTo(18.5f, 12f)
            }
        }
    }
}
