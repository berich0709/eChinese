package com.echinese.core.data.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.settings.DbSettingsRepository
import com.echinese.core.data.study.DbStudyStore
import com.echinese.core.data.study.KEY_GOAL
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * W-08 / W-09 / AU-4 / CT-3 迁移：已经安装的 v0.5 数据库（schema 2）升级到当前 schema（6）。
 *
 * 旧容器专用的 download / learning_event / outbox / progress_overlay 表被删，离线许可 license 表随 W-09 删除；
 * 学习记录 attempt、小数据 kv、内容缓存 content_blob 保留，
 * 内容缓存里只服务旧仓库的 v1 kind 被清掉（repos 缓存不受影响）。
 * AU-4 给 attempt 加 owner 列：升级前的作答全部归游客（guest），登录账号读不到。
 * CT-3 新增 learn_event 上报队列表。
 */
class MigrationTest {

    @Test
    fun `升级后学习记录与kv还在_旧表被删`() {
        val driver = legacyDatabase()
        assertEquals(6L, EchineseDb.Schema.version)

        EchineseDb.Schema.migrate(driver, 2, EchineseDb.Schema.version)

        val db = createDatabase(driver)
        // 学习记录：attempt 行原样保留，升级前没有 owner 的作答归游客。
        val attempt = db.attemptQueries.all("guest").executeAsList().single()
        assertEquals("att-1", attempt.id)
        assertEquals("it-1", attempt.itemId)
        assertEquals("guest", attempt.owner)
        assertEquals(1, db.attemptQueries.count("guest").executeAsOne())
        assertTrue(DbStudyStore(db, owner = { "u-a" }).all().isEmpty(), "登录账号读不到升级前的游客作答")
        // 小数据：设置 / 会话等 kv 不被迁移清掉。
        assertEquals("{\"uiLang\":\"zh\"}", db.kvQueries.get("settings").executeAsOne())
        assertEquals("u-demo", db.kvQueries.get("session").executeAsOne())
        // 学习 kv 也不丢：升级前的键不带 owner 前缀，自然归游客。
        assertEquals("{\"level\":3}", DbStudyStore(db).get(KEY_GOAL))
        assertNull(DbStudyStore(db, owner = { "u-a" }).get(KEY_GOAL), "登录账号读不到游客的学习键")
        // 内容缓存：表保留；v1 kind 清掉，repos 缓存还在。
        assertEquals(1, db.contentBlobQueries.byKind("v2_lesson").executeAsList().size)
        assertTrue(db.contentBlobQueries.byKind("lesson").executeAsList().isEmpty())
        // 离线许可表随 W-09 删除（没有正式使用者）。
        assertFalse(tableExists(driver, "license"), "license 应该被迁移删除")
        // 旧容器专用的表不存在；保留的表都存在。
        for (table in listOf("download", "learning_event", "outbox", "progress_overlay")) {
            assertFalse(tableExists(driver, table), "$table 应该被迁移删除")
        }
        for (table in listOf("attempt", "kv", "content_blob", "learn_event")) {
            assertTrue(tableExists(driver, table), "$table 应该保留")
        }
        // 应用启动路径：设置仓库读到迁移前的 kv，学习记录仓库读到迁移前的作答。
        assertEquals("zh", DbSettingsRepository(db).settings.value.uiLang)
        assertEquals("att-1", DbStudyStore(db).all().single().id)
    }

    @Test
    fun `删旧表的迁移可以重复执行`() {
        val driver = legacyDatabase()
        // 2→4 的 DROP / DELETE 幂等；4→5 的 ALTER TABLE 由 SQLDelight 的版本号保证只跑一次；
        // 5→6 建 learn_event 表用 IF NOT EXISTS，重复执行也安全。
        EchineseDb.Schema.migrate(driver, 2, 4)
        EchineseDb.Schema.migrate(driver, 2, 4)
        EchineseDb.Schema.migrate(driver, 4, EchineseDb.Schema.version)

        val db = createDatabase(driver)
        assertEquals(1, db.attemptQueries.count("guest").executeAsOne())
        assertEquals("zh", db.kvQueries.get("uiLang").executeAsOne())
    }
}

/** 新建一个 v0.5 结构的数据库并写入一条学习记录 / kv / 内容缓存 / 许可。 */
private fun legacyDatabase(): JdbcSqliteDriver {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
    fun exec(sql: String) { driver.execute(null, sql, 0) }
    exec(
        """
        CREATE TABLE attempt (
            id TEXT NOT NULL PRIMARY KEY,
            atMs INTEGER NOT NULL,
            itemId TEXT NOT NULL,
            pointIds TEXT NOT NULL,
            source TEXT NOT NULL,
            correct INTEGER,
            json TEXT NOT NULL,
            synced INTEGER NOT NULL DEFAULT 0
        )
        """.trimIndent(),
    )
    exec(
        """
        CREATE TABLE content_blob (
            id TEXT NOT NULL,
            kind TEXT NOT NULL,
            version INTEGER NOT NULL,
            json TEXT NOT NULL,
            hash TEXT NOT NULL,
            pinned INTEGER NOT NULL DEFAULT 0,
            lastAccess INTEGER NOT NULL,
            PRIMARY KEY (id, version)
        )
        """.trimIndent(),
    )
    exec(
        """
        CREATE TABLE download (
            courseId TEXT NOT NULL PRIMARY KEY,
            state TEXT NOT NULL,
            bytesDone INTEGER NOT NULL DEFAULT 0,
            bytesTotal INTEGER NOT NULL DEFAULT 0,
            priority INTEGER NOT NULL DEFAULT 0,
            pinned INTEGER NOT NULL DEFAULT 0,
            updatedAt INTEGER NOT NULL,
            version INTEGER NOT NULL DEFAULT 1,
            titleKey TEXT NOT NULL DEFAULT ''
        )
        """.trimIndent(),
    )
    exec("CREATE TABLE kv (key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
    exec(
        """
        CREATE TABLE learning_event (
            id TEXT NOT NULL PRIMARY KEY,
            ts INTEGER NOT NULL,
            kind TEXT NOT NULL,
            itemId TEXT,
            itemVersion INTEGER,
            contextJson TEXT NOT NULL,
            responseJson TEXT,
            resultJson TEXT,
            synced INTEGER NOT NULL DEFAULT 0
        )
        """.trimIndent(),
    )
    exec(
        """
        CREATE TABLE license (
            scope TEXT NOT NULL PRIMARY KEY,
            payload TEXT NOT NULL,
            signature TEXT NOT NULL,
            expiresAt INTEGER NOT NULL
        )
        """.trimIndent(),
    )
    exec(
        """
        CREATE TABLE outbox (
            id TEXT NOT NULL PRIMARY KEY,
            kind TEXT NOT NULL,
            payloadJson TEXT NOT NULL,
            fileRef TEXT,
            attempts INTEGER NOT NULL DEFAULT 0,
            nextAt INTEGER NOT NULL
        )
        """.trimIndent(),
    )
    exec(
        """
        CREATE TABLE progress_overlay (
            nodeId TEXT NOT NULL PRIMARY KEY,
            state TEXT NOT NULL,
            source TEXT NOT NULL,
            ts INTEGER NOT NULL
        )
        """.trimIndent(),
    )

    exec(
        """
        INSERT INTO attempt(id, atMs, itemId, pointIds, source, correct, json, synced)
        VALUES ('att-1', 1000, 'it-1', 'W-1', 'lesson', 1, '{}', 0)
        """.trimIndent(),
    )
    exec("INSERT INTO kv(key, value) VALUES ('uiLang', 'zh')")
    exec("INSERT INTO kv(key, value) VALUES ('study.goal', '{\"level\":3}')")
    exec("INSERT INTO kv(key, value) VALUES ('settings', '{\"uiLang\":\"zh\"}')")
    exec("INSERT INTO kv(key, value) VALUES ('session', 'u-demo')")
    exec("INSERT INTO content_blob(id, kind, version, json, hash, pinned, lastAccess) VALUES ('L-3-04', 'lesson', 1, '{}', 'h', 0, 1)")
    exec("INSERT INTO content_blob(id, kind, version, json, hash, pinned, lastAccess) VALUES ('L-3-04', 'v2_lesson', 2, '{}', 'h', 0, 1)")
    exec("INSERT INTO license(scope, payload, signature, expiresAt) VALUES ('dev-all', 'p', 's', 9)")
    exec("INSERT INTO download(courseId, state, updatedAt) VALUES ('hsk2', 'Done', 1)")
    exec("INSERT INTO learning_event(id, ts, kind, contextJson) VALUES ('ev-1', 1, 'answer', '{}')")
    exec("INSERT INTO outbox(id, kind, payloadJson, nextAt) VALUES ('ob-1', 'redeem', '{}', 1)")
    exec("INSERT INTO progress_overlay(nodeId, state, source, ts) VALUES ('u1l1', '{}', 'optimistic', 1)")
    exec("PRAGMA user_version = 2")
    return driver
}

/** 迁移只改表结构；直接查 sqlite_master 确认表的存亡（生成的查询会被一起删掉）。 */
private fun tableExists(driver: SqlDriver, name: String): Boolean = driver.executeQuery(
    null,
    "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?",
    { cursor -> QueryResult.Value(cursor.next().value) },
    1,
) { bindString(0, name) }.value
