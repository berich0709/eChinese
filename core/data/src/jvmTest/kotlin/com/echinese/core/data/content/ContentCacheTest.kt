package com.echinese.core.data.content

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.db.EchineseDb
import com.echinese.core.data.db.createDatabase
import com.echinese.core.platform.api.Clock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P1-12：按 (kind, id) 读，不再把同类全部 JSON 扫出来；P1-13：读写切到注入的调度器。 */
class ContentCacheTest {

    private val clock = Clock { 1_000L }

    @Test
    fun P1_12_读取一个id只查一行() = runTest {
        val jdbc = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(jdbc)
        val driver = RecordingDriver(jdbc)
        val cache = ContentCache(
            createDatabase(driver),
            clock,
            io = UnconfinedTestDispatcher(testScheduler),
        )
        val serializer = JsonObject.serializer()
        val value = buildJsonObject { put("v", 1) }
        cache.put("kind", "id-1", 1, value, serializer)
        cache.put("kind", "id-2", 1, value, serializer)
        cache.put("kind", "id-1", 2, value, serializer)

        driver.sql.clear()
        assertEquals(value, cache.read("kind", "id-1", serializer))
        val selects = driver.sql.filter { it.trimStart().startsWith("SELECT", ignoreCase = true) }
        assertEquals(1, selects.size, "一次读取只应发出一个 SELECT：$selects")
        assertTrue(selects.single().contains("WHERE kind = ? AND id = ?"), selects.single())
        assertFalse(selects.single().contains("ORDER BY lastAccess DESC"), "不能把同类的行全查出来")

        driver.sql.clear()
        assertEquals(2, cache.latestVersion("kind", "id-1"))
        assertTrue(driver.sql.any { it.contains("WHERE kind = ? AND id = ?") }, "latestVersion 也要按 (kind, id) 查")
        assertTrue(driver.sql.none { it.contains("ORDER BY lastAccess DESC") })

        driver.sql.clear()
        cache.setPinned("kind", "id-1", true)
        assertTrue(driver.sql.any { it.contains("WHERE kind = ? AND id = ?") }, "setPinned 也要按 (kind, id) 查")
        assertTrue(driver.sql.none { it.contains("ORDER BY lastAccess DESC") })
    }

    @Test
    fun P1_13_ContentCache读写切到注入的调度器() = runTest {
        val io = FlagDispatcher(StandardTestDispatcher(testScheduler))
        val jdbc = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(jdbc)
        var touchedOffDispatcher = false
        val driver = RecordingDriver(jdbc) { if (!io.inDispatch) touchedOffDispatcher = true }
        val cache = ContentCache(createDatabase(driver), clock, io = io)
        val serializer = JsonObject.serializer()
        val value = buildJsonObject { put("v", 1) }

        cache.put("kind", "id-1", 1, value, serializer)
        cache.read("kind", "id-1", serializer)
        cache.setPinned("kind", "id-1", true)

        assertTrue(io.dispatches > 0, "ContentCache 读写应切到注入的调度器")
        assertFalse(touchedOffDispatcher, "SQLite 访问必须发生在注入的调度器上")
    }

    @Test
    fun P1_13_VersionedCache读写切到注入的调度器() = runTest {
        val io = FlagDispatcher(StandardTestDispatcher(testScheduler))
        val jdbc = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        EchineseDb.Schema.create(jdbc)
        var touchedOffDispatcher = false
        var checking = false
        val driver = RecordingDriver(jdbc) { if (checking && !io.inDispatch) touchedOffDispatcher = true }
        val db = createDatabase(driver)
        val serializer = JsonObject.serializer()
        val value = buildJsonObject { put("v", 1) }
        val json = com.echinese.core.model.EJson.encodeToString(serializer, value)
        db.contentBlobQueries.put("id-1", "kind", 1L, json, "hash", 0L, 10L)

        val cache = ContentCache(db, clock, io = io)
        val versioned = VersionedCache(
            kind = "kind",
            label = "test",
            serializer = serializer,
            cache = cache,
            memory = MutableStateFlow<Map<String, JsonObject>>(emptyMap()),
            versionOf = { 1 },
            io = io,
        )
        checking = true
        assertEquals(value, versioned.get("id-1") { null })
        checking = false

        assertTrue(io.dispatches > 0, "VersionedCache 读缓存应切到注入的调度器")
        assertFalse(touchedOffDispatcher, "SQLite 访问必须发生在注入的调度器上")
    }

    private class FlagDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
        var dispatches = 0
        var inDispatch = false

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatches++
            delegate.dispatch(context) {
                inDispatch = true
                try {
                    block.run()
                } finally {
                    inDispatch = false
                }
            }
        }
    }

    /** 记录每条 SQL；[onQuery] 用来断言它发生在注入的调度器上。 */
    private class RecordingDriver(
        private val delegate: SqlDriver,
        private val onQuery: () -> Unit = {},
    ) : SqlDriver by delegate {
        val sql = mutableListOf<String>()

        override fun <R> executeQuery(
            identifier: Int?,
            sql: String,
            mapper: (SqlCursor) -> QueryResult<R>,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<R> {
            this.sql += sql
            onQuery()
            return delegate.executeQuery(identifier, sql, mapper, parameters, binders)
        }

        override fun execute(
            identifier: Int?,
            sql: String,
            parameters: Int,
            binders: (SqlPreparedStatement.() -> Unit)?,
        ): QueryResult<Long> {
            this.sql += sql
            onQuery()
            return delegate.execute(identifier, sql, parameters, binders)
        }
    }
}
