package com.echinese.feature.profile.notifications

import com.echinese.core.designsystem.i18n.problems
import com.echinese.feature.profile.me.MeV6Strings
import kotlin.test.Test
import kotlin.test.assertTrue

class ProfileV6StringsTest {
    @Test
    fun profileV6StringTablesHaveThreeLanguageParity() {
        assertTrue(MeV6Strings.problems().isEmpty(), MeV6Strings.problems().joinToString())
        assertTrue(NotificationsStrings.problems().isEmpty(), NotificationsStrings.problems().joinToString())
    }
}
