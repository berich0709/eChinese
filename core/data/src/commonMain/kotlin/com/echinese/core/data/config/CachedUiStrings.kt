package com.echinese.core.data.config

import com.echinese.core.data.api.ConfigApi
import com.echinese.core.data.api.UiStringsRepository
import com.echinese.core.data.study.StudyStore
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.StringBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * 界面文案仓库（需求池 14）：先发本机缓存的服务端覆盖表，再拉远端；远端成功就写回并再发。
 *
 * - 缓存键 `ui.strings.<lang>`，值是 [StringBundle] 的 JSON；同一语言只向接口要一次（按语言记住流，
 *   Compose 反复重组时不会重复请求）；
 * - 带缓存版本做 knownVersion：服务端返回 null（304）时继续用缓存，不写、不重发；
 * - 远端失败：有缓存只发缓存；没有缓存发空表——此时界面用内置三语按 id → en 回退，不会崩；
 * - 流在「缓存 + 远端」最多两次发送后结束，订阅方（App 的 collectAsState）拿到的是稳定终值。
 *
 * [scope] 预留给以后的后台定时刷新（例如配置推送到达时重拉）；当前实现由订阅触发一次拉取，
 * 这样单测可以直接 `toList()` 收完，不需要等一个永不结束的热流。
 */
class CachedUiStrings(
    private val api: ConfigApi,
    private val store: StudyStore,
    @Suppress("UNUSED_PARAMETER") scope: CoroutineScope,
) : UiStringsRepository {

    /** 每种语言一条稳定的冷流：同一个语言多次调用返回同一对象，避免重组时重新拉取。 */
    private val flows = mutableMapOf<LangCode, Flow<Map<String, String>>>()

    override fun strings(lang: LangCode): Flow<Map<String, String>> =
        flows.getOrPut(lang) { load(lang) }

    private fun load(lang: LangCode): Flow<Map<String, String>> = flow {
        val cached = readCache(lang)
        if (cached != null) emit(cached.entries)

        val fresh = configFetchOrNull { api.uiStrings(lang, cached?.version) }
        when {
            fresh != null -> {
                writeCache(lang, fresh)
                emit(fresh.entries)
            }
            // 远端失败或 304 且没有缓存：发空表，界面只用内置三语。
            cached == null -> emit(emptyMap())
        }
    }

    private fun readCache(lang: LangCode): StringBundle? =
        store.get(key(lang))?.let { raw ->
            runCatching { EJson.decodeFromString(StringBundle.serializer(), raw) }.getOrNull()
        }

    private fun writeCache(lang: LangCode, bundle: StringBundle) {
        store.put(key(lang), EJson.encodeToString(StringBundle.serializer(), bundle))
    }

    private fun key(lang: LangCode): String = "$KEY_PREFIX$lang"

    private companion object {
        /** kv 表里的文案键前缀；不在 `study.*` / `score:*` 内，清空学习记录时保留。 */
        const val KEY_PREFIX = "ui.strings."
    }
}
