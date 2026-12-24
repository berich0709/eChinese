package com.echinese.shell

import com.echinese.core.designsystem.i18n.problems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 校验 Plugins.strings 注册的全部 StringTable：
 * 1. 每张表自身 `problems()` 为空（三语键齐全、无空值、前缀匹配、占位符一致）；
 * 2. 所有表的前缀互不冲突。
 */
class StringTablesCompletenessTest {
    @Test
    fun allRegisteredStringTablesHaveZeroProblemsAndUniquePrefixes() {
        val prefixes = mutableSetOf<String>()
        for (table in Plugins.strings) {
            val issues = table.problems()
            assertTrue(
                issues.isEmpty(),
                "StringTable ${table::class.simpleName} (${table.prefix}) has problems: $issues",
            )
            assertTrue(
                prefixes.add(table.prefix),
                "Duplicate StringTable prefix: ${table.prefix}",
            )
        }
        assertEquals(Plugins.strings.size, prefixes.size)
    }
}
