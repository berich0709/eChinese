package com.echinese.shell

import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.model.account.LocalOwner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * MD-2 ④：视频续播位置存本机 kv。
 * 按 LocalOwner 隔离（游客 / 每个登录账号各一份），随「清空学习记录」清掉。
 */
class StudyVideoPositionsTest {

    @Test
    fun 按视频id读写位置() {
        val store = MemoryStudyStore(owner = { LocalOwner.GUEST })
        val positions = StudyVideoPositions(store)

        assertNull(positions.get("video_a"))
        positions.put("video_a", 12_345)
        assertEquals(12_345L, positions.get("video_a"))
        positions.put("video_a", 0)
        assertEquals(0L, positions.get("video_a"))
        assertNull(positions.get("video_b"))
    }

    @Test
    fun 游客与登录账号各自保存互不覆盖() {
        var owner = LocalOwner.GUEST
        val store = MemoryStudyStore(owner = { owner })
        val positions = StudyVideoPositions(store)

        positions.put("video_a", 10_000)
        owner = "u_1001"
        assertNull(positions.get("video_a"))
        positions.put("video_a", 55_000)
        owner = LocalOwner.GUEST
        assertEquals(10_000L, positions.get("video_a"))
        owner = "u_1001"
        assertEquals(55_000L, positions.get("video_a"))
    }

    @Test
    fun 清空学习记录时续播位置一起清掉() {
        val store = MemoryStudyStore(owner = { LocalOwner.GUEST })
        val positions = StudyVideoPositions(store)
        positions.put("video_a", 42_000)

        store.clear()

        assertNull(positions.get("video_a"))
    }

    @Test
    fun 坏数据按没有续播位置处理_不崩溃() {
        val store = MemoryStudyStore(owner = { LocalOwner.GUEST })
        store.put("study.video_position/video_a", "not-a-number")
        assertNull(StudyVideoPositions(store).get("video_a"))
    }
}
