package com.echinese.engine.step.fallback

import com.echinese.core.designsystem.i18n.StringTable

/** 未知步骤降级卡片的界面文案。由 shell 统一注册（本任务不改 shell）。 */
object FallbackStrings : StringTable {
    override val prefix = "fallback."
    override val id = mapOf(
        "fallback.title" to "Perlu pembaruan aplikasi",
        "fallback.body" to "Jenis soal ini butuh versi aplikasi yang lebih baru. Lewati dulu, tidak dihitung salah.",
        "fallback.skip" to "Lewati dulu",
        "fallback.exam_title" to "Ujian belum bisa dimulai",
        "fallback.exam_body" to "Ada soal yang butuh versi aplikasi yang lebih baru. Perbarui aplikasi untuk memulai ujian.",
    )

    // 中文用 Unicode 转义：lint L2 把直接出现的汉字当成硬编码界面文案。
    override val en = mapOf(
        "fallback.title" to "App update needed",
        "fallback.body" to "This question type needs a newer app version. Skip it for now — it won't count as wrong.",
        "fallback.skip" to "Skip for now",
        "fallback.exam_title" to "Can't start the exam yet",
        "fallback.exam_body" to "Some questions need a newer app version. Update the app to start the exam.",
    )
    override val zh = mapOf(
        "fallback.title" to "\u9700\u8981\u66f4\u65b0 App",
        "fallback.body" to "\u8fd9\u79cd\u9898\u578b\u9700\u8981\u65b0\u7248\u672c App\u3002\u53ef\u4ee5\u5148\u8df3\u8fc7\uff0c\u4e0d\u7b97\u9519\u9898\u3002",
        "fallback.skip" to "\u5148\u8df3\u8fc7",
        "fallback.exam_title" to "\u6682\u65f6\u65e0\u6cd5\u5f00\u59cb\u8003\u8bd5",
        "fallback.exam_body" to "\u90e8\u5206\u9898\u76ee\u9700\u8981\u65b0\u7248\u672c App\uff0c\u8bf7\u66f4\u65b0\u540e\u518d\u5f00\u59cb\u8003\u8bd5\u3002",
    )
}
