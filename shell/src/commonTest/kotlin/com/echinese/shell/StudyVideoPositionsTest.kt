package com.echinese.shell

import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.study.LocalStudyRepository
import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.data.study.VIDEO_POSITION_PREFIX
import com.echinese.core.model.account.LocalOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * MD-2 ④：视频续播位置存本机 kv。
 * 按 LocalOwner 隔离（游客 / 每个登录账号各一份），随「清空学习记录」清掉；
 * P1-13：键前缀不是学习键，写入不触发学习仓库重算。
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
        store.put(VIDEO_POSITION_PREFIX + "video_a", "not-a-number")
        assertNull(StudyVideoPositions(store).get("video_a"))
    }

    @Test
    fun P1_13_视频续播位置不是学习键_写入不触发学习仓库重算() = runTest {
        val api = MockContentApi()
        val store = MemoryStudyStore(owner = { LocalOwner.GUEST })
        val repo = LocalStudyRepository(
            store,
            CachedCourseRepository(api),
            CachedSyllabusRepository(api),
            io = Dispatchers.Unconfined,
        )
        var emissions = 0
        val job = launch(Dispatchers.Unconfined) { repo.hasAttempts().collect { emissions++ } }
        runCurrent()
        val before = emissions
        assertTrue(before >= 1, "订阅时应先发当前值")

        StudyVideoPositions(store).put("video_a", 12_000)
        runCurrent()

        assertEquals(before, emissions, "续播位置写入不应让学习仓库的流重算")
        job.cancel()
    }
}
