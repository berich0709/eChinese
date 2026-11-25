package com.echinese.core.data.config

import com.echinese.core.data.api.AppConfigRepository
import com.echinese.core.data.api.ConfigApi
import com.echinese.core.data.study.StudyStore
import com.echinese.core.model.EJson
import com.echinese.core.model.config.AppConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/**
 * 远端配置仓库（需求池 13 / 14 / 18）：先发本机缓存，再拉远端，成功就写回并再发。
 *
 * - 缓存键 [APP_CONFIG_KEY]，值是 [AppConfig] 的 JSON；损坏的缓存按没有缓存处理；
 * - 没有缓存且远端失败时发 [AppConfig] 默认值（内置 Tab / 语言 / 皮肤），不抛异常；
 * - [refresh] 供以后的服务端配置变更推送使用：只更新缓存与下一次订阅的初值，不清空已经发出的值；
 * - 冷流在两次发送后结束，AppGraph 用 stateIn 把它转成 v1 的 [com.echinese.core.data.api.ConfigRepository]。
 */
class CachedAppConfig(
    private val api: ConfigApi,
    private val store: StudyStore,
) : AppConfigRepository {

    /** 当前已知配置：缓存 → 默认值，远端成功后替换。 */
    private val current = MutableStateFlow(readCache() ?: AppConfig())

    /**
     * 构造时已经同步从 kv 读出的配置（没有缓存时是内置 [AppConfig]），供启动期就要取值的接线使用：
     * 例如首次启动的默认皮肤。不 collect [config] 冷流也能拿到；远端成功后会随 [current] 更新。
     */
    val cached: AppConfig get() = current.value

    override val config: Flow<AppConfig> = flow {
        emit(current.value)
        val fresh = configFetchOrNull { api.appConfig() } ?: return@flow
        persist(fresh)
        emit(current.value)
    }

    override suspend fun refresh() {
        configFetchOrNull { api.appConfig() }?.let(::persist)
    }

    private fun persist(config: AppConfig) {
        store.put(APP_CONFIG_KEY, EJson.encodeToString(AppConfig.serializer(), config))
        current.value = config
    }

    private fun readCache(): AppConfig? = store.get(APP_CONFIG_KEY)?.let { raw ->
        runCatching { EJson.decodeFromString(AppConfig.serializer(), raw) }.getOrNull()
    }

    private companion object {
        /** kv 表里的配置键（与学习记录的 `study.*` / `score:*` 不冲突，清空学习记录时保留）。 */
        const val APP_CONFIG_KEY = "app.config"
    }
}

/**
 * 网络调用容错：取消照常抛出（不吞协程取消），其它异常一律当作「这次没拿到」。
 * 配置与文案都不允许因为一次网络失败让界面崩溃。
 */
internal suspend fun <T> configFetchOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
