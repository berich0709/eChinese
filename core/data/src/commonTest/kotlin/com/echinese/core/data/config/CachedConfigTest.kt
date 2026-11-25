package com.echinese.core.data.config

import com.echinese.core.data.api.ConfigApi
import com.echinese.core.data.mock.MOCK_THAI_LANG
import com.echinese.core.data.mock.MockConfigApi
import com.echinese.core.data.study.MemoryStudyStore
import com.echinese.core.data.study.StudyStore
import com.echinese.core.model.EJson
import com.echinese.core.model.LangCode
import com.echinese.core.model.config.AppConfig
import com.echinese.core.model.config.StringBundle
import com.echinese.core.model.config.SupportContact
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Y-01：服务端文案覆盖表 / AppConfig 的缓存策略，以及演示接口下发的泰语表。 */
class CachedConfigTest {

    @Test
    fun `文案先发缓存再发远端并写回`() = runTest {
        val store = MemoryStudyStore().apply {
            put(UI_STRINGS_TH, json(StringBundle(MOCK_THAI_LANG, 1, mapOf("learn.tab" to "cache"))))
        }
        val api = FakeConfigApi(strings = StringBundle(MOCK_THAI_LANG, 2, mapOf("learn.tab" to "fresh")))

        val values = CachedUiStrings(api, store, this).strings(MOCK_THAI_LANG).toList()

        assertEquals(listOf(mapOf("learn.tab" to "cache"), mapOf("learn.tab" to "fresh")), values)
        assertEquals(1, api.seenKnownVersion, "远端用缓存版本做 knownVersion")
        assertEquals(2, assertNotNull(readBundle(store)).version, "远端成功后写回缓存")
    }

    @Test
    fun `远端失败只发缓存`() = runTest {
        val store = MemoryStudyStore().apply {
            put(UI_STRINGS_TH, json(StringBundle(MOCK_THAI_LANG, 1, mapOf("learn.tab" to "cache"))))
        }
        val api = FakeConfigApi(fail = true)

        val values = CachedUiStrings(api, store, this).strings(MOCK_THAI_LANG).toList()

        assertEquals(listOf(mapOf("learn.tab" to "cache")), values)
        assertEquals(1, assertNotNull(readBundle(store)).version, "失败不覆盖缓存")
    }

    @Test
    fun `没有缓存且远端失败时发空表`() = runTest {
        val api = FakeConfigApi(fail = true)

        val values = CachedUiStrings(api, MemoryStudyStore(), this).strings(MOCK_THAI_LANG).toList()

        assertEquals(listOf(emptyMap()), values)
    }

    @Test
    fun `knownVersion 相同不覆盖缓存`() = runTest {
        val store = MemoryStudyStore().apply {
            put(UI_STRINGS_TH, json(StringBundle(MOCK_THAI_LANG, 3, mapOf("learn.tab" to "cached"))))
        }
        // 版本相同 → 模拟 304，返回 null。
        val api = FakeConfigApi(strings = StringBundle(MOCK_THAI_LANG, 3, mapOf("learn.tab" to "server")))

        val values = CachedUiStrings(api, store, this).strings(MOCK_THAI_LANG).toList()

        assertEquals(3, api.seenKnownVersion)
        assertEquals(listOf("cached"), values.map { it["learn.tab"] }, "304 时只用缓存")
        assertEquals(3, assertNotNull(readBundle(store)).version)
    }

    @Test
    fun `不同语言各自缓存互不影响`() = runTest {
        val store = MemoryStudyStore().apply {
            put(UI_STRINGS_TH, json(StringBundle(MOCK_THAI_LANG, 1, mapOf("learn.tab" to "th-cache"))))
        }
        val api = FakeConfigApi(strings = StringBundle(MOCK_THAI_LANG, 2, mapOf("learn.tab" to "th-fresh")))
        val repo = CachedUiStrings(api, store, this)

        val thai = repo.strings(MOCK_THAI_LANG).toList()
        val english = repo.strings("en").toList()

        assertEquals("th-fresh", thai.last()["learn.tab"])
        assertEquals(listOf(emptyMap()), english, "服务端只下发了 th，en 用内置文案")
    }

    @Test
    fun `配置先发缓存再发远端并写回`() = runTest {
        val store = MemoryStudyStore().apply {
            put(APP_CONFIG, json(AppConfig(region = "ID-A")))
        }
        val api = FakeConfigApi(appConfig = AppConfig(region = "TH", support = SupportContact(whatsapp = "+66")))

        val values = CachedAppConfig(api, store).config.toList()

        assertEquals(listOf("ID-A", "TH"), values.map { it.region })
        assertEquals("+66", assertNotNull(readAppConfig(store)).support.whatsapp)
    }

    @Test
    fun `配置远端失败时只用缓存`() = runTest {
        val store = MemoryStudyStore().apply {
            put(APP_CONFIG, json(AppConfig(region = "ID-A")))
        }

        val values = CachedAppConfig(FakeConfigApi(fail = true), store).config.toList()

        assertEquals(listOf("ID-A"), values.map { it.region })
    }

    @Test
    fun `配置没有缓存且远端失败时用默认值`() = runTest {
        val values = CachedAppConfig(FakeConfigApi(fail = true), MemoryStudyStore()).config.toList()

        assertEquals(listOf(AppConfig()), values)
    }

    @Test
    fun `cached 在构造时同步返回 kv 里的配置`() {
        // Z-12：启动期接线（首次启动默认皮肤）不 collect 冷流，直接读构造时已同步读出的缓存。
        val store = MemoryStudyStore().apply {
            put(APP_CONFIG, json(AppConfig(defaultSkin = "batik")))
        }

        assertEquals("batik", CachedAppConfig(FakeConfigApi(), store).cached.defaultSkin)
    }

    @Test
    fun `cached 没有缓存时返回内置默认配置`() {
        assertEquals(AppConfig(), CachedAppConfig(FakeConfigApi(), MemoryStudyStore()).cached)
    }

    @Test
    fun `refresh 会拉远端并更新缓存`() = runTest {
        val store = MemoryStudyStore()
        val api = FakeConfigApi(appConfig = AppConfig(region = "TH", support = SupportContact(whatsapp = "+66")))
        val repo = CachedAppConfig(api, store)

        repo.refresh()

        assertEquals("TH", repo.config.first().region)
        assertEquals("TH", assertNotNull(readAppConfig(store)).region)
        assertEquals(1, api.calls)
    }

    @Test
    fun `Mock 配置带客服渠道与三种内置语言`() = runTest {
        val config = MockConfigApi().appConfig()

        assertEquals("+6281234567890", config.support.whatsapp)
        assertEquals(listOf("id", "en", "zh"), config.uiLangs)
        assertEquals(listOf("id", "en", "zh"), config.explainLangs)
        assertEquals("Bahasa Indonesia", config.langNames["id"])
    }

    @Test
    fun `Mock 只下发泰语覆盖表并支持版本 304`() = runTest {
        val api = MockConfigApi()
        val thai = assertNotNull(api.uiStrings(MOCK_THAI_LANG))
        assertEquals(MOCK_THAI_LANG, thai.lang)
        assertEquals(1, thai.version)
        assertTrue(thai.entries.size >= 30, "示例表至少 30 键：${thai.entries.size}")
        for (key in listOf("learn.tab", "practice.tab", "exam.prep.tab", "profile.me.tab", "profile.lang.title")) {
            assertTrue(thai.entries.containsKey(key), "泰语表缺少 $key")
        }
        assertNull(api.uiStrings("id"))
        assertNull(api.uiStrings("zh"))

        api.version = 2
        assertEquals(2, assertNotNull(api.uiStrings(MOCK_THAI_LANG, knownVersion = 1)).version)
        assertNull(api.uiStrings(MOCK_THAI_LANG, knownVersion = 2))
    }

    @Test
    fun `Mock 可以模拟断网`() = runTest {
        val api = MockConfigApi()
        api.failNext = 1
        assertIs<IllegalStateException>(runCatching { api.appConfig() }.exceptionOrNull())
        assertEquals("+6281234567890", api.appConfig().support.whatsapp)
    }

    private fun json(bundle: StringBundle): String = EJson.encodeToString(StringBundle.serializer(), bundle)

    private fun json(config: AppConfig): String = EJson.encodeToString(AppConfig.serializer(), config)

    private fun readBundle(store: StudyStore): StringBundle? =
        store.get(UI_STRINGS_TH)?.let { EJson.decodeFromString(StringBundle.serializer(), it) }

    private fun readAppConfig(store: StudyStore): AppConfig? =
        store.get(APP_CONFIG)?.let { EJson.decodeFromString(AppConfig.serializer(), it) }

    private companion object {
        const val UI_STRINGS_TH = "ui.strings.th"
        const val APP_CONFIG = "app.config"
    }
}

/** 可控制返回 / 失败的配置接口；记录 knownVersion 与调用次数。 */
private class FakeConfigApi(
    var appConfig: AppConfig = AppConfig(),
    var strings: StringBundle? = null,
    var fail: Boolean = false,
) : ConfigApi {
    var seenKnownVersion: Int? = null
    var calls: Int = 0
        private set

    override suspend fun appConfig(): AppConfig {
        calls++
        if (fail) error("offline")
        return appConfig
    }

    override suspend fun uiStrings(lang: LangCode, knownVersion: Int?): StringBundle? {
        calls++
        seenKnownVersion = knownVersion
        if (fail) error("offline")
        val bundle = strings ?: return null
        if (bundle.lang != lang) return null
        return if (bundle.version == knownVersion) null else bundle
    }
}
