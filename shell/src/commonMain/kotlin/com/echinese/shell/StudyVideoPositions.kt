package com.echinese.shell

import com.echinese.core.data.study.StudyStore
import com.echinese.core.designsystem.slot.VideoPositions

/**
 * 视频续播位置（MD-2 ④）：存在本机学习 kv 里，key 以 `study.` 开头，
 * 因此和作答 / 课进度一样按 LocalOwner（游客 / 每个登录账号各一份）隔离，
 * 并随「清空学习记录」一起清掉。值是毫秒位置；看完（≥95%）由播放器写成 0。
 */
class StudyVideoPositions(private val store: StudyStore) : VideoPositions {
    override fun get(id: String): Long? =
        store.get(key(id))?.toLongOrNull()?.takeIf { it >= 0L }

    override fun put(id: String, positionMs: Long) {
        store.put(key(id), positionMs.coerceAtLeast(0L).toString())
    }

    private fun key(id: String): String = "study.video_position/$id"
}
