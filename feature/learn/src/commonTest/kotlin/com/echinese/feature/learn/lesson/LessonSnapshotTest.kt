package com.echinese.feature.learn.lesson

import kotlin.test.Test
import kotlin.test.assertEquals

/** M-24：完成时快照的进度与课时进度条同一口径（含续播断点与重做「首轮 + N」）。 */
class LessonSnapshotTest {
    @Test
    fun 最后一题已检查时进度到顶() {
        assertEquals(1f, snapshotProgress(index = 2, total = 3, checked = true, progressBefore = 0))
    }

    @Test
    fun 续播课时要加上断点前的步数() {
        // 整课 5 步，断点在第 2 步（已做 2 步），剩余课时的第 1 步从 2/5 开始。
        assertEquals(0.4f, snapshotProgress(index = 0, total = 3, checked = false, progressBefore = 2))
        assertEquals(0.6f, snapshotProgress(index = 0, total = 3, checked = true, progressBefore = 2))
    }

    @Test
    fun 重做冻结帧的分母是首轮步数加重做题数() {
        // 首轮 5 步、重做 2 步：重做第一题检查后 6/7（不按 1/2 算），最后一步检查后 7/7。
        assertEquals(6f / 7f, snapshotProgress(index = 0, total = 2, checked = true, progressBefore = 5))
        assertEquals(1f, snapshotProgress(index = 1, total = 2, checked = true, progressBefore = 5))
        // 作答中：5/7，与课时进度条一致。
        assertEquals(5f / 7f, snapshotProgress(index = 0, total = 2, checked = false, progressBefore = 5))
    }

    @Test
    fun 空课时按完成处理且不除零() {
        assertEquals(1f, snapshotProgress(index = 0, total = 0, checked = true, progressBefore = 0))
    }

    @Test
    fun 坏下标收敛到合法区间() {
        assertEquals(1f, snapshotProgress(index = 9, total = 3, checked = true, progressBefore = 0))
        assertEquals(0f, snapshotProgress(index = 0, total = 3, checked = false, progressBefore = 0))
    }
}
