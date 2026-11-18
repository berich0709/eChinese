package com.echinese.feature.account.login.providers

/** 印尼手机号在界面上固定带 +62 前缀；用户可能粘贴 +62、62 或 0 开头的号码，统一归一成 8 开头的本地号。 */
internal fun normalizeIndonesianPhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.startsWith("62") -> digits.drop(2)
        digits.startsWith("0") -> digits.drop(1)
        else -> digits
    }
}

/**
 * 印尼手机号规则：8 开头、归一后 9–12 位。
 * 例：812345678（9 位）、81234567890（11 位）、081234567890（粘贴 0 开头也接受）。
 */
internal fun isValidIndonesianPhone(raw: String): Boolean {
    val normalized = normalizeIndonesianPhone(raw)
    return normalized.startsWith("8") && normalized.length in 9..12
}
