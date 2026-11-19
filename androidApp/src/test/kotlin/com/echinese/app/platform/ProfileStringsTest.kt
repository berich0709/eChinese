package com.echinese.app.platform

import com.echinese.core.designsystem.i18n.problems
import com.echinese.feature.profile.ProfileStrings
import kotlin.test.Test
import kotlin.test.assertTrue

/** P-12 新增了「我的」页的调试面板文案：三种语言键必须一致（feature:profile 的测试目录不在本卡允许范围）。 */
class ProfileStringsTest {
    @Test
    fun `我的页文案三语完整`() {
        assertTrue(ProfileStrings.problems().isEmpty(), ProfileStrings.problems().toString())
    }
}
