package com.echinese.feature.practice

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertTrue

class PracticeStringsTest {
    @Test
    fun 文案三语一致() {
        assertTrue(PracticeStrings.problems().isEmpty(), PracticeStrings.problems().toString())
    }
}
