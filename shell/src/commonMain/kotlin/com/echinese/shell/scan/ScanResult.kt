package com.echinese.shell.scan

/**
 * 平台没有接入扫码能力时 [com.echinese.core.platform.api.Scanner.scan] 的返回值（P0-3）。
 *
 * 它不是链接也不是码：扫码页识别后显示「暂不支持扫码」，不会交给链接解析或兑换流程。
 */
const val SCANNER_UNSUPPORTED: String = "__scanner_unsupported__"

/** `Scanner.scan()` 返回值的分类（P0-3）：用户取消 / 平台暂不支持 / 有效内容。 */
internal sealed interface ScanResult {
    /** 用户取消（null）：留在扫码页等手动输入。 */
    data object Cancelled : ScanResult

    /** 平台壳没有扫码能力：显示「暂不支持扫码」提示。 */
    data object Unsupported : ScanResult

    /** 扫到的字符串：交给 [ScanFlow] 处理。 */
    data class Code(val raw: String) : ScanResult
}

internal fun scanResultOf(raw: String?): ScanResult = when (raw) {
    null -> ScanResult.Cancelled
    SCANNER_UNSUPPORTED -> ScanResult.Unsupported
    else -> ScanResult.Code(raw)
}
