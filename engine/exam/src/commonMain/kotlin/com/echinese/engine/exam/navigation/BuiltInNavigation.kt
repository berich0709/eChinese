package com.echinese.engine.exam.navigation

import com.echinese.core.model.ext.NavigationPolicy

/** 内置翻页策略。新增一种翻页方式：新建实现，再在这里加一项（只允许新增行）。 */
fun builtInNavigation(): List<NavigationPolicy> = listOf(
    FreeNavigation,
    ForwardOnlyNavigation,
    SectionLockedNavigation,
)
