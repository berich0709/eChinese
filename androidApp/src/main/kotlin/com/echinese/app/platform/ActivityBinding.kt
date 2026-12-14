package com.echinese.app.platform

import java.util.concurrent.CopyOnWriteArrayList

/**
 * P0-1：进程内唯一的「当前 Activity」绑定。
 *
 * AppGraph 与只依赖 applicationContext 的平台服务都由 [com.echinese.app.EchineseApp] 持有，
 * 生命周期是整个进程；需要 Activity 的能力（录音权限、社交登录、分享、通知权限 launcher 等）
 * 通过这里取当前 Activity。Activity 在 onCreate 里 [bind]（必须在 STARTED 之前，权限 launcher
 * 在绑定回调里注册），onDestroy 里 [unbind]；解绑后不再保留已销毁的 Activity。
 *
 * bind / unbind 在主线程调用，[current] 可从任意线程读取。
 */
class ActivityBinding<T : Any> {
    @Volatile
    private var value: T? = null

    private val bindListeners = CopyOnWriteArrayList<(T) -> Unit>()
    private val unbindListeners = CopyOnWriteArrayList<(T) -> Unit>()

    /** 当前绑定的 Activity；没有绑定（切后台前 / Activity 已销毁）时为 null。 */
    val current: T? get() = value

    /** 新 Activity 绑定前注册 launcher 等一次性准备；必须在 Activity STARTED 之前完成。 */
    fun onBind(listener: (T) -> Unit) {
        bindListeners += listener
    }

    /** Activity 销毁 / 被新实例替换时释放它持有的资源（录音、权限回调等）。 */
    fun onUnbind(listener: (T) -> Unit) {
        unbindListeners += listener
    }

    fun bind(activity: T) {
        val previous = value
        value = activity
        // 旧 Activity 若还没解绑（极端情况下的重叠），先释放它的资源，再给新 Activity 注册。
        if (previous != null && previous !== activity) unbindListeners.forEach { it(previous) }
        bindListeners.forEach { it(activity) }
    }

    /** 只解绑当前绑定的实例；旧 Activity 的延迟回调不会清掉新 Activity。 */
    fun unbind(activity: T) {
        if (value !== activity) return
        value = null
        unbindListeners.forEach { it(activity) }
    }
}
