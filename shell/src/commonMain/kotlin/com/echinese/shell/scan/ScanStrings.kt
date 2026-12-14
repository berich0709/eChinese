package com.echinese.shell.scan

import com.echinese.core.designsystem.i18n.StringTable

/** 扫码页文案（前缀 scan.）。三份语言的键必须一致。 */
object ScanStrings : StringTable {
    override val prefix = "scan."
    override val id = mapOf(
        "scan.close" to "Tutup",
        "scan.hint" to "Arahkan ke kode QR kelas, tugas, atau kode aktivasi",
        "scan.unsupported" to "Pemindaian kode QR tidak didukung",
        "scan.manual_title" to "Masukkan kode manual",
        "scan.code_placeholder" to "JAYA-HSK4-2711",
        "scan.join" to "Gabung",
        "scan.processing" to "Memproses...",
        "scan.invalid" to "Kode tidak valid.",
        "scan.toast.redeemed" to "Kode berhasil diaktifkan.",
    )
    override val en = mapOf(
        "scan.close" to "Close",
        "scan.hint" to "Point at the QR code for a class, assignment, or activation code",
        "scan.unsupported" to "QR scanning isn't supported on this device",
        "scan.manual_title" to "Enter a code manually",
        "scan.code_placeholder" to "JAYA-HSK4-2711",
        "scan.join" to "Join",
        "scan.processing" to "Processing...",
        "scan.invalid" to "That code is invalid.",
        "scan.toast.redeemed" to "Code activated.",
    )
    override val zh = mapOf(
        "scan.close" to "关闭",
        "scan.hint" to "对准班级、作业或激活码的二维码",
        "scan.unsupported" to "暂不支持扫码",
        "scan.manual_title" to "手动输入",
        "scan.code_placeholder" to "JAYA-HSK4-2711",
        "scan.join" to "加入",
        "scan.processing" to "处理中...",
        "scan.invalid" to "无效的码",
        "scan.toast.redeemed" to "兑换成功",
    )
}
