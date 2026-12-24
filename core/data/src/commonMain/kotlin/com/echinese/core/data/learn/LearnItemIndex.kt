package com.echinese.core.data.learn

import com.echinese.core.model.LangCode
import com.echinese.core.model.course.Item

/**
 * 按题 id 索引的后端课转换产物（REQ-009）。
 *
 * 转换时选项 / 词义按界面语言取译文，Item 里烤进的是单一语言的文字；界面语言变了以后，
 * 「按题 id 播放」（错题重做 / 复习 / 考点练习）不能再用旧语言的 Item。
 * 每次读写先比对当前语言：变了就清空索引并重置「已全量建索引」标记，之后按新语言重新转换。
 *
 * 不自带锁：调用方（LearnCourseContent）只在 state 锁里读写。
 */
internal class LearnItemIndex(private val lang: () -> LangCode) {
    private val items = mutableMapOf<String, Item>()
    private var builtFor: LangCode? = null
    private var allIndexed = false

    /** 是否已经把选课表里全部课时转换进索引（当前语言）。 */
    var indexed: Boolean
        get() {
            sync()
            return allIndexed
        }
        set(value) {
            sync()
            allIndexed = value
        }

    operator fun get(id: String): Item? {
        sync()
        return items[id]
    }

    fun putAll(from: Map<String, Item>) {
        sync()
        items.putAll(from)
    }

    private fun sync() {
        val current = lang()
        if (current != builtFor) {
            builtFor = current
            items.clear()
            allIndexed = false
        }
    }
}
