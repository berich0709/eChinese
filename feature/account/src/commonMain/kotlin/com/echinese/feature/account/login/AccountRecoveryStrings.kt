package com.echinese.feature.account.login

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 登录页账号恢复与辅助闭环文案表（REQ-017）：
 * 1. 凭重置码设新密码；2. 注销冷静期恢复登录；3. 凭邮件 token 撤销注销申请。
 * 前缀 `account.recovery.`；id / en / zh 三语键集合 100% 一致。
 */
object AccountRecoveryStrings : StringTable {
    override val prefix = "account.recovery."

    override val id = mapOf(
        "account.recovery.reset.entry" to "Sudah punya kode reset? Atur kata sandi baru",
        "account.recovery.reset.title" to "Atur ulang kata sandi",
        "account.recovery.reset.hint" to "Masukkan token reset dari email dan kata sandi baru minimal 12 karakter.",
        "account.recovery.reset.token_placeholder" to "Token reset dari email",
        "account.recovery.reset.new_password" to "Kata sandi baru (min. 12 karakter)",
        "account.recovery.reset.confirm_password" to "Ulangi kata sandi baru",
        "account.recovery.reset.submit" to "Simpan kata sandi baru",
        "account.recovery.reset.done" to "Kata sandi berhasil direset. Silakan masuk dengan kata sandi baru.",
        "account.recovery.reset.err.token_required" to "Masukkan token reset dari email.",
        "account.recovery.reset.err.token_invalid" to "Token reset tidak valid atau sudah kedaluwarsa.",
        "account.recovery.reset.err.password_weak" to "Kata sandi baru harus 12–128 karakter.",
        "account.recovery.reset.err.password_mismatch" to "Konfirmasi kata sandi tidak cocok.",
        "account.recovery.pending.title" to "Akun sedang dalam masa tunggu penghapusan",
        "account.recovery.pending.desc" to "Akun ini dijadwalkan dihapus. Batalkan penghapusan dan lanjutkan masuk sekarang?",
        "account.recovery.pending.desc_due" to "Akun ini dijadwalkan dihapus pada {0}. Batalkan penghapusan dan lanjutkan masuk sekarang?",
        "account.recovery.pending.confirm" to "Batalkan penghapusan & masuk",
        "account.recovery.pending.cancel" to "Batal",
        "account.recovery.pending.err.invalid_token" to "Sesi pemulihan sudah kedaluwarsa. Verifikasi ulang nomor HP Anda.",
        "account.recovery.cancel_del.entry" to "Batalkan permintaan penghapusan akun",
        "account.recovery.cancel_del.title" to "Batalkan penghapusan akun",
        "account.recovery.cancel_del.hint" to "Masukkan token pembatalan dari email konfirmasi penghapusan akun.",
        "account.recovery.cancel_del.token_placeholder" to "Token pembatalan dari email",
        "account.recovery.cancel_del.submit" to "Batalkan penghapusan",
        "account.recovery.cancel_del.done" to "Permintaan penghapusan dibatalkan. Anda dapat masuk kembali sekarang.",
        "account.recovery.cancel_del.err.token_short" to "Token pembatalan tidak lengkap (minimal 16 karakter).",
        "account.recovery.cancel_del.err.token_invalid" to "Token pembatalan tidak valid atau sudah digunakan.",
        "account.recovery.cancel_del.err.not_pending" to "Masa tunggu penghapusan telah berakhir atau tidak lagi aktif.",
        "account.recovery.working" to "Memproses…",
    )

    override val en = mapOf(
        "account.recovery.reset.entry" to "Have a reset code? Set a new password",
        "account.recovery.reset.title" to "Reset password",
        "account.recovery.reset.hint" to "Enter the reset token from your email and a new password of at least 12 characters.",
        "account.recovery.reset.token_placeholder" to "Reset token from email",
        "account.recovery.reset.new_password" to "New password (min. 12 characters)",
        "account.recovery.reset.confirm_password" to "Confirm new password",
        "account.recovery.reset.submit" to "Update password",
        "account.recovery.reset.done" to "Password reset complete. You can sign in with your new password now.",
        "account.recovery.reset.err.token_required" to "Enter the reset token from your email.",
        "account.recovery.reset.err.token_invalid" to "Reset token is invalid or expired.",
        "account.recovery.reset.err.password_weak" to "New password must be 12–128 characters.",
        "account.recovery.reset.err.password_mismatch" to "New passwords do not match.",
        "account.recovery.pending.title" to "Account pending deletion",
        "account.recovery.pending.desc" to "This account is in the deletion cooling-off period. Cancel deletion and restore sign-in now?",
        "account.recovery.pending.desc_due" to "This account is scheduled for deletion on {0}. Cancel deletion and restore sign-in now?",
        "account.recovery.pending.confirm" to "Cancel deletion & sign in",
        "account.recovery.pending.cancel" to "Cancel",
        "account.recovery.pending.err.invalid_token" to "Recovery token expired. Please verify your phone number again.",
        "account.recovery.cancel_del.entry" to "Cancel account deletion request",
        "account.recovery.cancel_del.title" to "Cancel account deletion",
        "account.recovery.cancel_del.hint" to "Enter the cancellation token from your account deletion email.",
        "account.recovery.cancel_del.token_placeholder" to "Cancellation token from email",
        "account.recovery.cancel_del.submit" to "Cancel deletion",
        "account.recovery.cancel_del.done" to "Deletion request cancelled. You can sign in normally now.",
        "account.recovery.cancel_del.err.token_short" to "Enter a valid cancellation token (at least 16 characters).",
        "account.recovery.cancel_del.err.token_invalid" to "Cancellation token is invalid or already used.",
        "account.recovery.cancel_del.err.not_pending" to "The deletion request is no longer pending.",
        "account.recovery.working" to "Working…",
    )

    override val zh = mapOf(
        "account.recovery.reset.entry" to "已有重置码？输入重置码设新密码",
        "account.recovery.reset.title" to "重置密码",
        "account.recovery.reset.hint" to "输入重置邮件中的 token，并设置至少 12 位新密码。",
        "account.recovery.reset.token_placeholder" to "邮件中的重置码 token",
        "account.recovery.reset.new_password" to "新密码（至少 12 位）",
        "account.recovery.reset.confirm_password" to "确认新密码",
        "account.recovery.reset.submit" to "确认重置密码",
        "account.recovery.reset.done" to "密码已重置，请使用新密码登录。",
        "account.recovery.reset.err.token_required" to "请输入邮件中的重置码。",
        "account.recovery.reset.err.token_invalid" to "重置码无效或已过期，请重新发送重置邮件。",
        "account.recovery.reset.err.password_weak" to "新密码需为 12–128 位。",
        "account.recovery.reset.err.password_mismatch" to "两次输入的新密码不一致。",
        "account.recovery.pending.title" to "账号处于注销冷静期",
        "account.recovery.pending.desc" to "该账号正处于注销冷静期，是否撤销注销并恢复登录？",
        "account.recovery.pending.desc_due" to "该账号计划于 {0} 永久删除，是否撤销注销并立即恢复登录？",
        "account.recovery.pending.confirm" to "撤销注销并恢复登录",
        "account.recovery.pending.cancel" to "取消",
        "account.recovery.pending.err.invalid_token" to "恢复令牌已过期或无效，请重新验证手机号。",
        "account.recovery.cancel_del.entry" to "撤销账号注销申请",
        "account.recovery.cancel_del.title" to "撤销账号注销申请",
        "account.recovery.cancel_del.hint" to "无需登录，输入注销确认邮件中的撤回 token 即可恢复账号。",
        "account.recovery.cancel_del.token_placeholder" to "邮件中的撤回 token",
        "account.recovery.cancel_del.submit" to "撤销注销申请",
        "account.recovery.cancel_del.done" to "已撤销注销申请，账号已恢复，现在可以正常登录。",
        "account.recovery.cancel_del.err.token_short" to "撤回 token 格式不完整（至少 16 个字符）。",
        "account.recovery.cancel_del.err.token_invalid" to "撤回 token 无效或已失效。",
        "account.recovery.cancel_del.err.not_pending" to "该注销申请已超过冷静期或已结束，无法撤销。",
        "account.recovery.working" to "处理中…",
    )
}
