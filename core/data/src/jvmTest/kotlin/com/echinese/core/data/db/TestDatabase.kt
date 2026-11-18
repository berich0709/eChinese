package com.echinese.core.data.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver

/** 每个测试一个独立的内存数据库，测试结束关闭驱动。 */
internal inline fun <T> withDatabase(block: (EchineseDb) -> T): T {
    val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
    EchineseDb.Schema.create(driver)
    return try {
        block(createDatabase(driver))
    } finally {
        driver.close()
    }
}
