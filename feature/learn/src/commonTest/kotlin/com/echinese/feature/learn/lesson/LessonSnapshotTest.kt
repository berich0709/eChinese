package com.echinese.feature.learn.lesson

import kotlin.test.Test
import kotlin.test.assertEquals

/** M-24：完成时快照的进度与课时进度条同一口径（含续播断点）。 */
class LessonSnapshotTest {
    @Test
    fun 最后一题已检查时进度到顶() {
        assertEquals(1f, snapshotProgress(index = 2, total = 3, checked = true, resumeFrom = 0))
    }

    @Test
    fun 续播课时要加上断点前的步数() {
        // 整课 5 步，断点在第 2 步（已做 2 步），剩余课时的第 1 步从 2/5 开始。
        assertEquals(0.4f, snapshotProgress(index = 0, total = 3, checked = false, resumeFrom = 2))
        assertEquals(0.6f, snapshotProgress(index = 0, total = 3, checked = true, resumeFrom = 2))
    }

    @Test
    fun 空课时按完成处理且不除零() {
        assertEquals(1f, snapshotProgress(index = 0, total = 0, checked = true, resumeFrom = 0))
    }

    @Test
    fun 坏下标收敛到合法区间() {
        assertEquals(1f, snapshotProgress(index = 9, total = 3, checked = true, resumeFrom = 0))
        assertEquals(0f, snapshotProgress(index = 0, total = 3, checked = false, resumeFrom = 0))
    }
}
