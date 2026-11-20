package com.echinese.core.designsystem.components.overlay

import androidx.compose.ui.unit.sp
import com.echinese.core.designsystem.components.text.TextStyles

/**
 * 原型 .sheet-t 是 21sp，字号阶梯里没有 21，这里沿用 H2 的字重/字距，只覆盖字号与行高。
 * 仅覆盖层组件使用，业务模块不要复制这个值，直接用 [TextStyles]。
 */
internal val SheetTitleStyle = TextStyles.H2.copy(fontSize = 21.sp, lineHeight = 27.sp)

/** 原型 .exit-sheet p / .toast 的 14sp 正文（字重跟随 TextStyles.Small 的 Medium）。 */
internal val OverlayBodyStyle = TextStyles.Small.copy(fontSize = 14.sp, lineHeight = 20.sp)
