package com.echinese.core.data.settings

import com.echinese.core.data.db.withDatabase
import com.echinese.core.model.EJson
import com.echinese.core.model.account.UserSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** 设置持久化：默认值、读写、重启后仍在、损坏 JSON 回退、旧 JSON 缺字段向前兼容。 */
class DbSettingsRepositoryTest {
    @Test fun 默认设置的界面与讲解语言都是印尼语() = withDatabase { db ->
        val repo = DbSettingsRepository(db)
        assertEquals("id", repo.settings.value.uiLang)
        assertEquals("id", repo.settings.value.explainLang)
        // 首次启动的皮肤取 AppConfig 默认皮肤（景德青花），其余字段为 UserSettings 默认值。
        assertEquals(UserSettings(skinId = "porcelain"), repo.settings.value)
    }

    @Test fun 没有记录时语言跟随系统其余默认值来自传入值() = withDatabase { db ->
        val base = UserSettings(uiLang = "en", explainLang = "en", currentCourseId = "hsk1")
        val repo = DbSettingsRepository(db, languageTag = "zh", firstRunBase = base)
        assertEquals("zh", repo.settings.value.uiLang)
        assertEquals("id", repo.settings.value.explainLang)
        assertEquals("hsk1", repo.settings.value.currentCourseId)
    }

    @Test fun 首次启动中文系统用中文界面印尼语讲解() = withDatabase { db ->
        val repo = DbSettingsRepository(db, languageTag = "zh")
        assertEquals("zh", repo.settings.value.uiLang)
        assertEquals("id", repo.settings.value.explainLang)
    }

    @Test fun 首次启动英文系统界面与讲解都是英文() = withDatabase { db ->
        val repo = DbSettingsRepository(db, languageTag = "en")
        assertEquals("en", repo.settings.value.uiLang)
        assertEquals("en", repo.settings.value.explainLang)
    }

    @Test fun 首次启动不支持的语言用印尼语() = withDatabase { db ->
        for (tag in listOf("id", "in", "fr", "ja", "")) {
            val repo = DbSettingsRepository(db, languageTag = tag)
            assertEquals("id", repo.settings.value.uiLang, tag)
            assertEquals("id", repo.settings.value.explainLang, tag)
        }
    }

    @Test fun 已保存的设置不被系统语言覆盖() = withDatabase { db ->
        val saved = UserSettings(uiLang = "en", explainLang = "en", currentCourseId = "hsk3")
        db.kvQueries.put("settings", EJson.encodeToString(UserSettings.serializer(), saved))

        val repo = DbSettingsRepository(db, languageTag = "zh")
        assertEquals(saved, repo.settings.value)
    }

    @Test fun 更新只改指定字段并写入数据库() = runTest {
        withDatabase { db ->
            val repo = DbSettingsRepository(db)
            repo.update {
                it.copy(
                    uiLang = "zh",
                    explainLang = "en",
                    skinId = "ink",
                    pinyinDisplay = "all",
                    dataSaver = true,
                    reminderMinuteOfDay = 7 * 60,
                    currentCourseId = "hsk3",
                )
            }
            val expected = UserSettings(
                uiLang = "zh",
                explainLang = "en",
                skinId = "ink",
                pinyinDisplay = "all",
                dataSaver = true,
                reminderMinuteOfDay = 7 * 60,
                currentCourseId = "hsk3",
            )
            assertEquals(expected, repo.settings.value)

            val raw = assertNotNull(db.kvQueries.get("settings").executeAsOneOrNull())
            assertEquals(expected, EJson.decodeFromString(UserSettings.serializer(), raw))

            // transform 基于最新状态：只改一个字段，其余保持不变。
            repo.update { it.copy(dataSaver = false) }
            assertEquals(expected.copy(dataSaver = false), repo.settings.value)
        }
    }

    @Test fun 重启后从同一个数据库读回设置() = runTest {
        withDatabase { db ->
            DbSettingsRepository(db).update { it.copy(uiLang = "zh", explainLang = "en", currentCourseId = "hsk2") }

            val reopened = DbSettingsRepository(db)
            assertEquals("zh", reopened.settings.value.uiLang)
            assertEquals("en", reopened.settings.value.explainLang)
            assertEquals("hsk2", reopened.settings.value.currentCourseId)
        }
    }

    @Test fun 损坏的JSON回退到默认设置() = withDatabase { db ->
        db.kvQueries.put("settings", "{not-json")
        assertEquals(UserSettings(skinId = "porcelain"), DbSettingsRepository(db).settings.value)
    }

    @Test fun 老用户旧皮肤一次性迁到景德青花且之后不再改() = runTest {
        withDatabase { db ->
            val old = UserSettings(uiLang = "id", skinId = "jade", currentCourseId = "hsk3")
            db.kvQueries.put("settings", EJson.encodeToString(UserSettings.serializer(), old))

            val migrated = DbSettingsRepository(db)
            assertEquals("porcelain", migrated.settings.value.skinId)
            assertEquals("hsk3", migrated.settings.value.currentCourseId)
            val raw = assertNotNull(db.kvQueries.get("settings").executeAsOneOrNull())
            assertEquals("porcelain", EJson.decodeFromString(UserSettings.serializer(), raw).skinId)

            // 用户自己改回旧皮肤：标记已存在，重启不再迁移。
            migrated.update { it.copy(skinId = "jade") }
            assertEquals("jade", DbSettingsRepository(db).settings.value.skinId)
        }
    }

    @Test fun 老用户保存的纸墨皮肤保留不强迁() = runTest {
        withDatabase { db ->
            val old = UserSettings(uiLang = "id", skinId = "paper", currentCourseId = "hsk3")
            db.kvQueries.put("settings", EJson.encodeToString(UserSettings.serializer(), old))

            val repo = DbSettingsRepository(db)
            assertEquals("paper", repo.settings.value.skinId)
            assertEquals("hsk3", repo.settings.value.currentCourseId)
        }
    }

    @Test fun 新用户选择旧皮肤后不会被迁移() = runTest {
        withDatabase { db ->
            val repo = DbSettingsRepository(db)
            assertEquals("porcelain", repo.settings.value.skinId)
            repo.update { it.copy(skinId = "sky") }

            assertEquals("sky", DbSettingsRepository(db).settings.value.skinId)
        }
    }

    @Test fun 旧JSON缺字段时取默认值并忽略未知键() = withDatabase { db ->
        db.kvQueries.put("settings", """{"uiLang":"zh","futureFlag":true}""")

        val settings = DbSettingsRepository(db).settings.value
        assertEquals("zh", settings.uiLang)
        assertEquals("id", settings.explainLang)
        // 缺 skinId 时取 UserSettings 默认的纸墨；纸墨用户保留，不强迁到景德青花。
        assertEquals("paper", settings.skinId)
        assertEquals("new_words", settings.pinyinDisplay)
        assertFalse(settings.dataSaver)
        assertEquals(20 * 60, settings.reminderMinuteOfDay)
    }
}
