package com.echinese.shell

import com.echinese.core.data.dataIoDispatcher
import com.echinese.core.data.study.StudyStore
import com.echinese.core.data.study.VIDEO_POSITION_PREFIX
import com.echinese.core.designsystem.components.video.SuspendVideoPositions
import com.echinese.core.designsystem.slot.VideoPositions
import com.echinese.core.model.account.LocalOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 视频续播位置（MD-2 ④）：存在本机 kv 里，key 以 `video.position/` 开头（P1-13：不是学习键，
 * 写入不通知学习仓库，也就不会触发学习数据全量重读）。仍按 LocalOwner（游客 / 每个登录账号各一份）
 * 隔离，并随「清空学习记录」一起清掉。值是毫秒位置；看完（≥95%）由播放器写成 0。
 *
 * 生产路径注入 [scope] 与 [io]：读走 [getSuspending]（VideoPlayer 在协程里调用），写进队列由
 * 单个后台协程落库；单测 / 预览不传 scope 时保持同步读写（内存存储，不碰 SQLite）。
 */
class StudyVideoPositions(
    private val store: StudyStore,
    private val scope: CoroutineScope? = null,
    private val io: CoroutineDispatcher = dataIoDispatcher(),
    private val owner: () -> String = { LocalOwner.GUEST },
) : VideoPositions, SuspendVideoPositions {

    private class Write(val key: String, val value: String, val owner: String)

    private val writes = Channel<Write>(Channel.UNLIMITED)
    /** 本次进程里刚写入的值：读优先用它，避免队列还没落库时读到旧值。 */
    private val recent = MutableStateFlow<Map<String, Long>>(emptyMap())

    init {
        if (scope != null) {
            scope.launch(io) {
                for (write in writes) {
                    // 排队期间换了账号就丢弃，不能把上一个账号的进度写到新账号名下。
                    if (owner() == write.owner) store.put(write.key, write.value)
                }
            }
        }
    }

    override fun get(id: String): Long? = recent.value[id] ?: read(store.get(key(id)))

    override suspend fun getSuspending(id: String): Long? =
        recent.value[id] ?: withContext(io) { read(store.get(key(id))) }

    override fun put(id: String, positionMs: Long) {
        val value = positionMs.coerceAtLeast(0L)
        if (scope == null) {
            store.put(key(id), value.toString())
            return
        }
        recent.update { it + (id to value) }
        writes.trySend(Write(key(id), value.toString(), owner()))
    }

    private fun read(raw: String?): Long? = raw?.toLongOrNull()?.takeIf { it >= 0L }

    private fun key(id: String): String = VIDEO_POSITION_PREFIX + id
}
