package com.echinese.feature.learn

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertTrue

/** 学习板块文案（tab 与课时完成页）三语一致。路径与节点页已删，LearnStrings 仍被学习 Tab 与完成页使用。 */
class LearnStringsTest {
    @Test
    fun 文案三语一致() {
        assertTrue(LearnStrings.problems().isEmpty(), LearnStrings.problems().toString())
    }
}
