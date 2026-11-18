package com.echinese.core.data.db

import app.cash.sqldelight.db.SqlDriver

/**
 * 本地数据库入口（模块设计 6.1）。驱动由平台壳创建后传入：
 * Android 用 AndroidSqliteDriver(EchineseDb.Schema, context, DB_NAME)，测试用 JVM 的内存 JdbcSqliteDriver。
 * 表结构在 src/commonMain/sqldelight 目录的 .sq 文件里，只做加法（内容以 JSON 列存储，新增题型不需要迁移）。
 */
fun createDatabase(driver: SqlDriver): EchineseDb = EchineseDb(driver)

const val DB_NAME = "echinese.db"
