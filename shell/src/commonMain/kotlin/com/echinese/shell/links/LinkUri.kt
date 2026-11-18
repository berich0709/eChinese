package com.echinese.shell.links

/**
 * 深度链接拆解结果：路径段（已去空白、已忽略空段）与查询参数。
 *
 * 纯 Kotlin 实现，不依赖平台的 Uri（Android / iOS / JVM 共用）。
 */
internal data class LinkTarget(
    val segments: List<String>,
    val query: Map<String, String>,
) {
    /** 路径首段是 [path]（不区分大小写），且路径段数正好是 [segmentCount]。 */
    fun matches(path: String, segmentCount: Int): Boolean =
        segments.size == segmentCount && segments.first().equals(path, ignoreCase = true)

    /** 查询参数值；缺失或为空白时返回 null。 */
    fun queryValue(key: String): String? =
        query[key]?.trim()?.takeIf { it.isNotEmpty() }
}

/**
 * 两种约定前缀（`echinese://` 与 `https://echinese.app`）共用的解析入口。
 *
 * - 前缀与路径关键字不区分大小写；协议之后的域名必须完全一致；
 * - 路径里的连续 / 多余斜杠按空段忽略；
 * - `#` 之后是片段，不参与解析；`?` 之后按 `&` / `=` 自行拆查询参数；
 * - 空串、缺路径、非法前缀都返回 null，不抛异常。
 */
internal object LinkUri {
    private const val APP_SCHEME = "echinese://"
    private const val WEB_PREFIX = "https://echinese.app"

    fun parse(uri: String): LinkTarget? {
        val text = uri.trim()
        if (text.isEmpty()) return null

        val rawPath = when {
            text.startsWith(APP_SCHEME, ignoreCase = true) ->
                text.substring(APP_SCHEME.length)

            text.startsWith(WEB_PREFIX, ignoreCase = true) -> {
                val tail = text.substring(WEB_PREFIX.length)
                // 域名后必须是路径 / 查询 / 片段的分界，避免把 echinese.app.evil.com 当成我们的域名。
                if (tail.isNotEmpty() && tail[0] != '/' && tail[0] != '?' && tail[0] != '#') return null
                tail
            }

            else -> return null
        }

        val withoutFragment = rawPath.substringBefore('#')
        val path = withoutFragment.substringBefore('?')
        val query = withoutFragment.substringAfter('?', "")
        val segments = path.split('/').map { it.trim() }.filter { it.isNotEmpty() }
        if (segments.isEmpty()) return null
        return LinkTarget(segments, parseQuery(query))
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (part in query.split('&')) {
            if (part.isEmpty()) continue
            val key = part.substringBefore('=').trim()
            if (key.isEmpty()) continue
            result[key] = part.substringAfter('=', "").trim()
        }
        return result
    }
}
