package com.echinese.core.platform.api

/**
 * 敏感字符串的本机存储（会话凭证等，REQ-001）：只存小段文本，按键读写。
 *
 * - Android：androidApp 的 AndroidSecureStore（Keystore 里的 AES/GCM 密钥加密后写 SharedPreferences）；
 * - 单测 / 截图 / 桌面预览：[MemorySecureStore]（进程内，重启即清空）。
 *
 * 实现必须自己吞掉加解密失败（例如系统重置了 Keystore）：[get] 返回 null，调用方按「没有凭证」处理。
 * 不要把这里的值写进日志。
 */
interface SecureStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}

/** 进程内的 [SecureStore]：测试、预览与没有平台实现时使用（明文、不落盘）。 */
class MemorySecureStore : SecureStore {
    private val values = mutableMapOf<String, String>()

    override fun get(key: String): String? = values[key]

    override fun put(key: String, value: String) {
        values[key] = value
    }

    override fun remove(key: String) {
        values.remove(key)
    }
}
