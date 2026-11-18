package com.echinese.feature.commerce

import com.echinese.core.designsystem.i18n.StringTable

/** 付费板块文案（前缀 commerce.）。兑换失败时仓库返回的 messageKey 也在这张表里。 */
object CommerceStrings : StringTable {
    override val prefix = "commerce."
    override val id = mapOf(
        "commerce.unlock.default_title" to "Buka konten premium",
        "commerce.unlock.activate" to "Aktifkan",
        "commerce.unlock.code_placeholder" to "Masukkan kode aktivasi",
        "commerce.unlock.or" to "atau",
        "commerce.unlock.scan_qr" to "Pindai QR dari lembaga",
        "commerce.unlock.contact" to "Hubungi lembaga mitra",
        "commerce.unlock.iap_soon" to "Pembelian dalam aplikasi segera hadir.",
        "commerce.redeem_success" to "Kode berhasil diaktifkan.",
        "commerce.redeem_invalid" to "Kode aktivasi tidak valid.",
        "commerce.redeem_failed" to "Aktivasi gagal. Coba lagi.",
    )
    override val en = mapOf(
        "commerce.unlock.default_title" to "Unlock premium content",
        "commerce.unlock.activate" to "Activate",
        "commerce.unlock.code_placeholder" to "Enter activation code",
        "commerce.unlock.or" to "or",
        "commerce.unlock.scan_qr" to "Scan QR from institution",
        "commerce.unlock.contact" to "Contact partner institution",
        "commerce.unlock.iap_soon" to "In-app purchases are coming soon.",
        "commerce.redeem_success" to "Code activated successfully.",
        "commerce.redeem_invalid" to "That activation code is invalid.",
        "commerce.redeem_failed" to "Activation failed. Please try again.",
    )
    override val zh = mapOf(
        "commerce.unlock.default_title" to "解锁高级内容",
        "commerce.unlock.activate" to "激活",
        "commerce.unlock.code_placeholder" to "输入激活码",
        "commerce.unlock.or" to "或",
        "commerce.unlock.scan_qr" to "扫描机构二维码",
        "commerce.unlock.contact" to "联系合作机构",
        "commerce.unlock.iap_soon" to "应用内购买即将开放。",
        "commerce.redeem_success" to "兑换码激活成功。",
        "commerce.redeem_invalid" to "兑换码无效。",
        "commerce.redeem_failed" to "激活失败，请重试。",
    )
}
