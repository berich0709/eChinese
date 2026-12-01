package com.echinese.shell.nav

import com.echinese.core.model.EJson
import com.echinese.core.model.route.Route
import kotlinx.serialization.Serializable

/*
 * 导航快照的保存 / 恢复（Z-1）。
 *
 * Android 在 Activity 重建（旋转、进程被系统回收后回到任务）时把字符串放进 savedInstanceState：
 * 保存 currentTab 与每个 Tab 的返回栈，恢复后按返回先回到该页所属 Tab 的根页，而不是直接退出 App。
 * 解析失败（旧版本数据结构变化 / 损坏）时保持默认导航，不崩溃。
 */

/** 可序列化的导航快照；Route 是 @Serializable 的 sealed interface。 */
@Serializable
internal data class SavedNavState(
    val currentTab: String,
    val stacks: Map<String, List<Route>> = emptyMap(),
)

/** 把当前导航保存成 JSON（平台壳写 savedInstanceState）。 */
fun NavState.saveToJson(): String = EJson.encodeToString(
    SavedNavState.serializer(),
    SavedNavState(currentTab = currentTab, stacks = stacks),
)

/** 从 JSON 恢复导航；[raw] 为空或解析失败时返回 false，保持当前状态。 */
fun NavState.restoreFromJson(raw: String?): Boolean {
    if (raw.isNullOrBlank()) return false
    return runCatching {
        val saved = EJson.decodeFromString(SavedNavState.serializer(), raw)
        restore(NavSnapshot(currentTab = saved.currentTab, stacks = saved.stacks))
        true
    }.getOrDefault(false)
}
