package com.echinese.feature.learn.study

import androidx.compose.ui.graphics.vector.ImageVector
import com.echinese.core.designsystem.icons.EIcons
import com.echinese.core.model.course.SectionKind

/**
 * 环节图标（课文 / 生词 / 语法 / 练习 / 小测）：学习首页的课行与课页共用，低端机也只是一次矢量绘制。
 * 不认识的环节类型回退到书本图标，不崩溃。
 */
internal fun sectionIcon(kind: String?): ImageVector = when (kind) {
    SectionKind.DIALOGUE -> EIcons.Book
    SectionKind.WORDS -> EIcons.Cards
    SectionKind.GRAMMAR -> EIcons.Grid
    SectionKind.PRACTICE -> EIcons.Pen
    SectionKind.QUIZ -> EIcons.Flag
    else -> EIcons.Book
}
