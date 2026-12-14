package com.echinese.app.platform

import com.echinese.core.platform.api.Scanner
import com.echinese.shell.scan.SCANNER_UNSUPPORTED

/**
 * P0-3：当前壳还没有接入系统扫码（Google 码扫描服务）时的正式实现。
 *
 * 不返回任何演示链接或码，只返回 [SCANNER_UNSUPPORTED]；扫码页据此显示「暂不支持扫码」三语提示，
 * 手动输入仍然可用。接入真实扫码后只替换这个类，接口与页面不变。
 */
internal class DisabledScanner : Scanner {
    override suspend fun scan(): String? = SCANNER_UNSUPPORTED
}
