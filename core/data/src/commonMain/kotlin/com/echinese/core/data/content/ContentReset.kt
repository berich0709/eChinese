package com.echinese.core.data.content

import com.echinese.core.data.db.EchineseDb

private const val BUNDLE_VERSION_KEY = "content/bundle_version"

/**
 * 内置内容（演示包）的整包版本和上次启动时不同，就清空内容缓存，下次读取直接拿新内容。
 * 正式环境由服务端按版本号增量更新，用不到它；演示模式在 AppGraph 启动时调用。
 * 学习进度（progress_overlay、learning_event）不受影响。
 */
fun resetContentCacheIfChanged(db: EchineseDb, bundleVersion: Int) {
    val current = bundleVersion.toString()
    if (db.kvQueries.get(BUNDLE_VERSION_KEY).executeAsOneOrNull() == current) return
    db.transaction {
        db.contentBlobQueries.deleteAll()
        db.kvQueries.put(BUNDLE_VERSION_KEY, current)
    }
}
