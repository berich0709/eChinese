package com.echinese.core.data.settings

import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.account.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 设置仓库的本地实现：整份 [UserSettings] 以 JSON 存在 kv 表的 "settings" 键下。
 * 启动时读一次；读不到或 JSON 损坏时退回 [defaults]；update 先更新 StateFlow 再写库。
 */
class DbSettingsRepository(
    private val db: EchineseDb,
    private val defaults: UserSettings = UserSettings(),
) : SettingsRepository {
    private val _settings = MutableStateFlow(load())

    override val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    /** 串行化读改写：连续两次快速修改（例如先换语言再换主题）不会互相覆盖。 */
    private val lock = Mutex()

    override suspend fun update(transform: (UserSettings) -> UserSettings) {
        lock.withLock {
            val updated = transform(_settings.value)
            _settings.value = updated
            db.kvQueries.put(KEY, EJson.encodeToString(UserSettings.serializer(), updated))
        }
    }

    private fun load(): UserSettings {
        val raw = db.kvQueries.get(KEY).executeAsOneOrNull() ?: return defaults
        return runCatching { EJson.decodeFromString(UserSettings.serializer(), raw) }.getOrDefault(defaults)
    }

    private companion object {
        const val KEY = "settings"
    }
}
