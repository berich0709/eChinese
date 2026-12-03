package com.echinese.shell

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.echinese.core.data.content.CachedCourseRepository
import com.echinese.core.data.content.CachedSyllabusRepository
import com.echinese.core.data.content.MockContentApi
import com.echinese.core.data.db.createDatabase
import com.echinese.core.data.study.DbStudyStore
import com.echinese.core.data.study.DemoSeed
import com.echinese.core.platform.api.PlatformServices

/**
 * Z-3：AppGraph 不再构造演示数据工具（`repos.demo` 恒为 null）。
 * 整机截图测试需要一份有真实感的学习记录时，先在同一个空库上写入 3 周记录，再用它建 AppGraph：
 * 学习仓库在初始化时就能读到目标 / 收藏 / 环节记录，后续作答、快照也来自同一份库。
 */
internal suspend fun seedDemoStudyHistory(driver: JdbcSqliteDriver, platform: PlatformServices) {
    val db = createDatabase(driver)
    val content = MockContentApi()
    DemoSeed(
        store = DbStudyStore(db),
        courses = CachedCourseRepository(content, db),
        syllabus = CachedSyllabusRepository(content, db),
        clock = platform.clock,
    ).loadDemoHistory()
}
