package com.echinese.core.data.study

import com.echinese.core.model.study.Goal
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.updateAndGet

/** 本机学习数据的内存缓存（目标 / 已熟悉 / 收藏 / 环节记录）与它的版本号。 */
internal data class StudyCacheSnapshot(
    val version: Long = 0L,
    val goal: Goal? = null,
    val familiar: Set<String> = emptySet(),
    val favorites: Set<String> = emptySet(),
    val sectionLog: List<SectionCompletion> = emptyList(),
)

/**
 * ⑤：store 通知（同步回调，可能来自任意线程）与 setGoal 等挂起写入共用这一份缓存。
 *
 * 写入方和 reload 都在动手前领一个单调递增的版本号，写回时只有版本比当前缓存新才生效：
 * 「reload 读旧值 → setGoal 写新值并更新缓存 → reload 写回旧值」里的最后一次写回版本更旧，直接丢弃。
 */
internal class StudyCache(initial: StudyCacheSnapshot) {
    private val state = MutableStateFlow(initial)
    private val clock = MutableStateFlow(initial.version)

    val goalFlow: StateFlow<Goal?> = MappedStateFlow(state) { it.goal }
    val favoritesFlow: StateFlow<Set<String>> = MappedStateFlow(state) { it.favorites }

    val goal: Goal? get() = state.value.goal
    val familiar: Set<String> get() = state.value.familiar
    val favorites: Set<String> get() = state.value.favorites
    val sectionLog: List<SectionCompletion> get() = state.value.sectionLog

    fun nextVersion(): Long = clock.updateAndGet { it + 1 }

    /** reload 整份写回：只有 [version] 比当前缓存新才生效。 */
    fun replace(version: Long, snapshot: StudyCacheSnapshot) {
        while (true) {
            val current = state.value
            if (version <= current.version) return
            if (state.compareAndSet(current, snapshot.copy(version = version))) return
        }
    }

    /** 写入方只改自己的字段：基于当前快照打补丁，版本不比当前旧才生效。 */
    fun update(version: Long, transform: (StudyCacheSnapshot) -> StudyCacheSnapshot) {
        while (true) {
            val current = state.value
            if (version <= current.version) return
            val next = transform(current).copy(version = version)
            if (state.compareAndSet(current, next)) return
        }
    }
}

/** 把一份 StateFlow 映射成只读 StateFlow（不引入新依赖）。 */
internal class MappedStateFlow<T, R>(
    private val source: StateFlow<T>,
    private val map: (T) -> R,
) : StateFlow<R> {
    override val value: R get() = map(source.value)
    override val replayCache: List<R> get() = listOf(value)

    override suspend fun collect(collector: FlowCollector<R>): Nothing {
        source.map(map).distinctUntilChanged().collect(collector)
        error("StateFlow never completes")
    }
}
