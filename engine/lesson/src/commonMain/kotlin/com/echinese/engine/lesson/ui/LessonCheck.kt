package com.echinese.engine.lesson.ui

import com.echinese.core.designsystem.i18n.Strings

/**
 * 「检查」按钮的文案（CC-6）：还差 [remaining] 项才能检查时（多选未选满）显示「还要选 N 项」，
 * 其余情况是普通的「检查」。[remaining] 为 null / 0 表示可以检查。
 */
internal fun checkButtonLabel(strings: Strings, remaining: Int? = null): String =
    if (remaining != null && remaining > 0) {
        strings.format("lesson.check_remaining", remaining)
    } else {
        strings["ds.check"]
    }
