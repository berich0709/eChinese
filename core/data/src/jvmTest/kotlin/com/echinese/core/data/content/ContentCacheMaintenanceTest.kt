package com.echinese.core.data.content

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import com.echinese.core.data.learn.KIND_LEARN_CATALOG
import com.echinese.core.data.learn.KIND_LEARN_ENTRY
import com.echinese.core.data.learn.KIND_LEARN_KNOWLEDGE
import com.echinese.core.data.learn.KIND_LEARN_MANIFEST
import com.echinese.core.data.learn.learnPackCacheId
import com.echinese.core.data.learn.learnVersionInt
import com.echinese.core.model.EJson
import com.echinese.core.model.learn.LearnCatalogCourse
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** P1-12：启动淘汰旧课程包版本（当前目录版本 + pinned 保留）、超过上限按最旧淘汰。 */
class ContentCacheMaintenanceTest {

    @Test
    fun P1_12_同一packId只保留当前目录版本与pinned版本() = runTest {
        val db = database()
        val q = db.contentBlobQueries
        val oldVersion = learnVersionInt("0.1.0").toLong()
        val currentVersion = learnVersionInt("0.2.0").toLong()
        val catalog = LearnCatalogCourse(
            courseId = "course-1",
            packId = "pack-1",
            subject = "zh",
            contentVersion = "0.2.0",
        )
        q.put(
            "course-1",
            KIND_LEARN_CATALOG,
            1L,
            EJson.encodeToString(LearnCatalogCourse.serializer(), catalog),
            "catalog-hash",
            0L,
            10L,
        )

        val oldManifest = learnPackCacheId(KIND_LEARN_MANIFEST, "pack-1", "0.1.0")
        val currentManifest = learnPackCacheId(KIND_LEARN_MANIFEST, "pack-1", "0.2.0")
        val pinnedOldEntry = learnPackCacheId(KIND_LEARN_ENTRY, "pack-1", "0.1.0")
        val currentEntry = learnPackCacheId(KIND_LEARN_ENTRY, "pack-1", "0.2.0")
        val oldKnowledge = learnPackCacheId(KIND_LEARN_KNOWLEDGE, "pack-1", "0.1.0")
        q.put(oldManifest, KIND_LEARN_MANIFEST, oldVersion, "{}", "h1", 0L, 100L)
        q.put(currentManifest, KIND_LEARN_MANIFEST, currentVersion, "{}", "h2", 0L, 200L)
        q.put(pinnedOldEntry, KIND_LEARN_ENTRY, oldVersion, "{}", "h3", 1L, 50L)
        q.put(currentEntry, KIND_LEARN_ENTRY, currentVersion, "{}", "h4", 0L, 300L)
        q.put(oldKnowledge, KIND_LEARN_KNOWLEDGE, oldVersion, "{}", "h5", 0L, 150L)

        ContentCacheMaintenance(db, io = UnconfinedTestDispatcher(testScheduler)).prune()

        assertNull(q.get(oldManifest, oldVersion).executeAsOneOrNull(), "旧课程包版本应被删除")
        assertNotNull(q.get(currentManifest, currentVersion).executeAsOneOrNull(), "当前目录版本保留")
        assertNotNull(q.get(currentEntry, currentVersion).executeAsOneOrNull(), "当前目录版本保留")
        assertNotNull(q.get(pinnedOldEntry, oldVersion).executeAsOneOrNull(), "pinned 的旧版本保留")
        assertNull(q.get(oldKnowledge, oldVersion).executeAsOneOrNull(), "旧的未固定知识快照删除")
        assertNotNull(q.get("course-1", 1L).executeAsOneOrNull(), "目录元数据保留")
    }

    @Test
    fun P1_12_超过行数上限按最旧淘汰且不淘汰pinned与目录() = runTest {
        val db = database()
        val q = db.contentBlobQueries
        val catalog = LearnCatalogCourse(courseId = "course-1", packId = "pack-1", subject = "zh", contentVersion = "0.1.0")
        q.put(
            "course-1",
            KIND_LEARN_CATALOG,
            1L,
            EJson.encodeToString(LearnCatalogCourse.serializer(), catalog),
            "h-catalog",
            0L,
            1L,
        )
        q.put("pinned", "v2_lesson", 1L, "{}", "h", 1L, 10L)
        q.put("a", "v2_lesson", 1L, "{}", "h", 0L, 20L)
        q.put("b", "v2_lesson", 1L, "{}", "h", 0L, 30L)
        q.put("c", "v2_lesson", 1L, "{}", "h", 0L, 40L)
        q.put("d", "v2_lesson", 1L, "{}", "h", 0L, 50L)

        ContentCacheMaintenance(db, io = UnconfinedTestDispatcher(testScheduler), maxRows = 3L).prune()

        assertNotNull(q.get("pinned", 1L).executeAsOneOrNull(), "pinned 不参与淘汰")
        assertNull(q.get("a", 1L).executeAsOneOrNull(), "最旧的未固定内容先淘汰")
        assertNull(q.get("b", 1L).executeAsOneOrNull(), "到达行数上限后停止")
        assertNotNull(q.get("c", 1L).executeAsOneOrNull())
        assertNotNull(q.get("d", 1L).executeAsOneOrNull())
        assertNotNull(q.get("course-1", 1L).executeAsOneOrNull(), "目录元数据不参与容量淘汰")
    }

    @Test
    fun P1_12_超过字节上限按最旧淘汰且目录元数据不计入() = runTest {
        val db = database()
        val q = db.contentBlobQueries
        val json = "x".repeat(100)
        // 目录元数据再大也不计入容量、不被淘汰。
        q.put("catalog", KIND_LEARN_CATALOG, 1L, "x".repeat(500), "h", 0L, 1L)
        q.put("big-1", "v2_lesson", 1L, json, "h", 0L, 10L)
        q.put("big-2", "v2_lesson", 1L, json, "h", 0L, 20L)
        q.put("big-3", "v2_lesson", 1L, json, "h", 0L, 30L)

        ContentCacheMaintenance(
            db,
            io = UnconfinedTestDispatcher(testScheduler),
            maxRows = 100L,
            maxBytes = 250L,
        ).prune()

        assertNull(q.get("big-1", 1L).executeAsOneOrNull(), "超过字节上限时先删最旧")
        assertNotNull(q.get("big-2", 1L).executeAsOneOrNull())
        assertNotNull(q.get("big-3", 1L).executeAsOneOrNull())
        assertNotNull(q.get("catalog", 1L).executeAsOneOrNull())
    }

    private fun database(): EchineseDb {
        val jdbc = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(jdbc)
        return createDatabase(jdbc)
    }
}
