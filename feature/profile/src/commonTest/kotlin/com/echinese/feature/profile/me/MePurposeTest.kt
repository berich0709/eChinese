package com.echinese.feature.profile.me

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.study.Purpose
import kotlin.test.Test
import kotlin.test.assertEquals

/** RV-01：「我的」页学习目的行的主目的显示与面板的 3 项上限。 */
class MePurposeTest {
    private val id = Strings(Langs.ID, listOf(MeStrings))

    @Test
    fun 行右侧显示主目的老用户默认考级() {
        assertEquals("Ujian HSK / studi", purposeLabel(emptyList(), id))
        assertEquals("Karier", purposeLabel(listOf(Purpose.WORK), id))
        assertEquals("Karier", purposeLabel(listOf(Purpose.WORK, Purpose.HERITAGE), id))
        assertEquals("Karier", purposeLabel(listOf("server_new", Purpose.WORK), id))
    }

    @Test
    fun 保存前丢掉不认识的目的并去重() {
        assertEquals(
            listOf(Purpose.WORK, Purpose.EXAM),
            normalizePurposes(listOf(Purpose.WORK, "server_new", Purpose.WORK, Purpose.EXAM)),
        )
    }

    @Test
    fun 面板最多选三项第四项只提示() {
        val selected = listOf("a", "b", "c")
        val next = togglePurpose(selected, "d")

        assertEquals(selected, next.selected)
        assertEquals(true, next.limitHit)
        assertEquals(listOf("a", "b"), togglePurpose(selected, "c").selected)
    }
}
