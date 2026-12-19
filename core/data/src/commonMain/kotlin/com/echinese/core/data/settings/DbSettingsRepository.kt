package com.echinese.core.data.settings

import com.echinese.core.data.api.SettingsRepository
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.model.EJson
import com.echinese.core.model.Langs
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.config.AppConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 设置仓库的本地实现：整份 [UserSettings] 以 JSON 存在 kv 表的 "settings" 键下。
 * 启动时读一次；读不到或 JSON 损坏时退回首次默认值；update 先更新 StateFlow 再写库。
 *
 * 首次默认值按 [languageTag] 生成（Q-09）：界面语言跟随系统语言，讲解语言默认同界面语言，
 * 中文界面用印尼语讲解；皮肤用服务端配置的 [defaultSkin]（需求池 22）。只在本机还没有保存过设置时
 * 生效；[firstRunBase] 提供语言以外的默认值（例如演示包的当前课程）。
 */
class DbSettingsRepository(
    private val db: EchineseDb,
    languageTag: String = Langs.ID,
    firstRunBase: UserSettings = UserSettings(),
    defaultSkin: String = AppConfig().defaultSkin,
) : SettingsRepository {
    private val firstRun: UserSettings = firstRunSettings(languageTag, firstRunBase, defaultSkin = defaultSkin)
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
        val raw = db.kvQueries.get(KEY).executeAsOneOrNull()
        if (raw == null) {
            // 新用户：写迁移标记，之后自己选回旧皮肤不会再被改。
            markSkinMigrated()
            return firstRun
        }
        val loaded = runCatching { EJson.decodeFromString(UserSettings.serializer(), raw) }.getOrDefault(firstRun)
        return migrateOldSkin(loaded)
    }

    /**
     * 老用户本机保存的旧皮肤 jade / sky / batik 一次性改成 porcelain（景德青花，默认皮肤）；
     * 纸墨（paper）用户保留 paper，不强迁。
     * 迁移标记存在 kv 里，只做一次；之后用户自己改回旧皮肤不会再被改。
     */
    private fun migrateOldSkin(settings: UserSettings): UserSettings {
        if (db.kvQueries.get(SKIN_MIGRATION_KEY).executeAsOneOrNull() != null) return settings
        val migrated = if (settings.skinId in OLD_SKINS) settings.copy(skinId = MIGRATED_SKIN) else settings
        if (migrated != settings) {
            db.kvQueries.put(KEY, EJson.encodeToString(UserSettings.serializer(), migrated))
        }
        markSkinMigrated()
        return migrated
    }

    private fun markSkinMigrated() {
        db.kvQueries.put(SKIN_MIGRATION_KEY, "1")
    }

    private companion object {
        const val KEY = "settings"

        /** 旧皮肤迁移标记：有值表示已经迁移过。 */
        const val SKIN_MIGRATION_KEY = "settings.skinPaperMigrated"

        /** 已下线的旧皮肤，统一迁到景德青花（paper 不在列表里，保留原选择）。 */
        val OLD_SKINS = setOf("jade", "sky", "batik")

        /** 新默认皮肤：景德青花。 */
        const val MIGRATED_SKIN = "porcelain"
    }
}
