package com.echinese.core.model

/** 可注册的扩展点实现：用字符串 [type] 标识（例如 "single_choice"、"path"、"phone_otp"）。 */
interface Keyed {
    val type: String
}

/**
 * 扩展点注册表。构造时检查 type 重复——两个插件抢同一个 type 会直接报错，而不是悄悄覆盖。
 * 不用反射和 ServiceLoader：iOS 不可用，而且拖慢启动。
 */
class Registry<T : Keyed>(items: List<T>) {
    private val byType: Map<String, T>

    init {
        val duplicated = items.groupBy { it.type }.filterValues { it.size > 1 }.keys
        require(duplicated.isEmpty()) { "重复注册的 type：$duplicated" }
        byType = items.associateBy { it.type }
    }

    operator fun get(type: String): T? = byType[type]
    operator fun contains(type: String): Boolean = type in byType
    val types: Set<String> get() = byType.keys
    val all: Collection<T> get() = byType.values
}
