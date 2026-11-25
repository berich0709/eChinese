package com.echinese.core.data.settings

import com.echinese.core.data.config.CachedAppConfig
import com.echinese.core.data.mock.MockConfigApi
import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.data.study.StudyStore
import com.echinese.core.model.EJson
import com.echinese.core.model.account.UserSettings
import com.echinese.core.model.config.AppConfig
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Z-12（需求池 22）：首次启动的皮肤取服务端 AppConfig.defaultSkin，换地区默认皮肤不发版。
 *
 * AppGraph 构造时 repos 还没赋值，拿不到 config 仓库的 StateFlow；接的是
 * [CachedAppConfig.cached]（构造时已同步从 kv 读出的配置）。这里锁住这条取数链：
 * kv 缓存 → cached → firstRunSettings 的 skinId，以及没有缓存时回退内置默认皮肤。
 */
class FirstLaunchSkinTest {

    @Test
    fun `kv 里缓存了服务端配置时首次启动皮肤取缓存的 defaultSkin`() {
        val store = MemoryStudyStore().apply {
            put(APP_CONFIG_KEY, json(AppConfig(defaultSkin = "batik")))
        }

        // 与 AppGraph 的接法一致：只读构造期缓存，不 collect 冷流（远端 Mock 配置不参与）。
        val settings = firstRunSettingsFromCache(store)

        assertEquals("batik", settings.skinId)
    }

    @Test
    fun `没有缓存时首次启动皮肤用内置默认`() {
        val settings = firstRunSettingsFromCache(MemoryStudyStore())

        assertEquals(AppConfig().defaultSkin, settings.skinId)
    }

    private fun firstRunSettingsFromCache(store: StudyStore): UserSettings {
        val appConfig = CachedAppConfig(MockConfigApi(), store)
        return firstRunSettings(
            languageTag = "id",
            base = UserSettings(currentCourseId = "hsk2"),
            defaultSkin = appConfig.cached.defaultSkin,
        )
    }

    private fun json(config: AppConfig): String = EJson.encodeToString(AppConfig.serializer(), config)

    private companion object {
        /** 与 [CachedAppConfig] 内部的缓存键一致。 */
        const val APP_CONFIG_KEY = "app.config"
    }
}
