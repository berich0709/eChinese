package com.echinese.shell

import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * 课程内容更新时机（PF-2 ⑦，docs/sop/25 第 2.2 节）：
 * 后台检查新版本只在
 * - 冷启动；
 * - 回到前台且距上次检查 ≥ 30 分钟；
 * - 登录 / 切换账号后。
 *
 * 检查本身在 [scope] 里跑，不等结果；只有真的下载并校验成功（[check] 返回 true）才清掉旧的转换缓存，
 * 让新内容在「下一次进入页面」生效，当前屏幕不跳变。正在上的课不受影响（见 LearnCourseContent 的版本钉）。
 */
internal class ContentUpdateSchedule(
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val check: suspend () -> Boolean,
    private val onUpdated: suspend () -> Unit,
    private val intervalMs: Long = UPDATE_INTERVAL_MS,
) {
    private var lastCheckMs: Long? = null

    /** 冷启动：无条件检查。 */
    fun coldStart() = trigger(force = true)

    /** 回到前台：距上次检查 ≥ 30 分钟才检查。 */
    fun foreground() = trigger(force = false)

    /** 登录 / 切换账号：无条件检查。 */
    fun signedIn() = trigger(force = true)

    private fun trigger(force: Boolean) {
        val now = clock.nowMs()
        val last = lastCheckMs
        if (!force && last != null && now >= last && now - last < intervalMs) return
        lastCheckMs = now
        scope.launch {
            val updated = try {
                check()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            if (!updated) return@launch
            try {
                onUpdated()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 清缓存失败不影响已经下载好的内容：下一次冷启动会按缓存版本重新转换。
            }
        }
    }

    private companion object {
        const val UPDATE_INTERVAL_MS: Long = 30 * 60 * 1000L
    }
}
