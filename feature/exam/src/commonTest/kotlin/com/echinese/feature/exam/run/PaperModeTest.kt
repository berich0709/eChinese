package com.echinese.feature.exam.run

import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.model.Langs
import com.echinese.core.model.route.Route
import com.echinese.feature.exam.ExamStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * B-7 模考模式选择：
 * - Route.PaperRoute.mode 只有 exam / practice 两个合法值，拼错或 null 一律按正式模式（安全兜底）；
 * - 模式选择面板的顺序是练习在前、正式在后；
 * - 正式模式退出文案明确「已作答的部分会保存，计时不会停」。
 */
class PaperModeTest {
    @Test
    fun 模式值只有练习与正式_不认识的值按正式模式() {
        assertEquals("practice", paperModeOf("practice"))
        assertEquals("exam", paperModeOf("exam"))
        assertEquals("exam", paperModeOf(null))
        assertEquals("exam", paperModeOf(""))
        assertEquals("exam", paperModeOf("Practice"))
        assertEquals("exam", paperModeOf("formal"))
    }

    @Test
    fun 打开试卷时规范化路由的mode() {
        assertEquals(Route.PaperRoute("p1", "practice"), paperRoute("p1", "practice"))
        assertEquals(Route.PaperRoute("p1", "exam"), paperRoute("p1", "exam"))
        assertEquals(Route.PaperRoute("p1", "exam"), paperRoute("p1", "unknown"))
    }

    @Test
    fun 模式选择面板顺序_练习在前正式在后() {
        assertEquals(listOf("practice", "exam"), PAPER_MODES)
    }

    @Test
    fun 模式的标题与说明键() {
        assertEquals("exam.practice_mode", paperModeTitleKey("practice"))
        assertEquals("exam.exam_mode", paperModeTitleKey("exam"))
        assertEquals("exam.mode.practice_desc", paperModeDescKey("practice"))
        assertEquals("exam.mode.exam_desc", paperModeDescKey("exam"))
        assertEquals("exam.mode.exam_desc", paperModeDescKey("unknown"))
    }

    @Test
    fun 正式模式退出提示作答会保存且计时不停() {
        val strings = Strings(Langs.ID, listOf(ExamStrings))
        val formal = exitConfirmation(practice = false)
        assertEquals("exam.confirm.exit_message", formal.messageKey)
        assertEquals(ConfirmKind.Exit, formal.kind)
        assertTrue(strings[formal.messageKey].contains("disimpan"))
        assertTrue(strings[formal.messageKey].contains("Waktu tetap berjalan"))

        val zh = Strings(Langs.ZH, listOf(ExamStrings))
        assertEquals("已作答的部分会保存，计时不会停。", zh[formal.messageKey])

        assertEquals("exam.confirm.exit_practice", exitConfirmation(practice = true).messageKey)
    }

    @Test
    fun 正式模式不出现暂停_练习模式有暂停文案() {
        val strings = Strings(Langs.ID, listOf(ExamStrings))
        assertEquals("Jeda", strings["exam.run.pause"])
        assertEquals("Lanjut", strings["exam.run.resume"])
        assertEquals("Mode resmi", strings["exam.exam_mode"])
        assertEquals("Mode latihan", strings["exam.practice_mode"])
    }
}
