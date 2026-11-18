package com.echinese.engine.lesson

import com.echinese.core.designsystem.i18n.StringTable

/** 课时播放器的界面文案。 */
object LessonStrings : StringTable {
    override val prefix = "lesson."
    override val id = mapOf(
        "lesson.combo" to "KOMBO ×{0}",
        "lesson.ok" to "Bagus sekali!", "lesson.bad" to "Belum tepat", "lesson.pending" to "Terkirim · skor menyusul",
        "lesson.answer" to "Jawaban benar:", "lesson.xp" to "+{0}",
        "lesson.ask_ai" to "Tanya AI kenapa", "lesson.skip_listening" to "Tidak bisa mendengar sekarang",
        "lesson.skip_speaking" to "Tidak bisa bicara sekarang", "lesson.unsupported_title" to "Perlu pembaruan aplikasi",
        "lesson.unsupported_body" to "Jenis soal ini butuh versi aplikasi yang lebih baru. Lewati dulu, tidak dihitung salah.",
        "lesson.kind.listening" to "Mendengar", "lesson.kind.reading" to "Membaca", "lesson.kind.speaking" to "Berbicara",
        "lesson.kind.writing" to "Menulis", "lesson.kind.word" to "Kosakata baru", "lesson.kind.sentence" to "Kalimat",
        "lesson.kind.image" to "Pilih gambar", "lesson.kind.tone" to "Nada", "lesson.kind.fill" to "Isi kosong",
        "lesson.kind.order" to "Susun kalimat", "lesson.kind.match" to "Pasangkan", "lesson.kind.parts" to "Komponen",
        "lesson.kind.compose" to "Rakit karakter", "lesson.kind.explain" to "Penjelasan", "lesson.close" to "Tutup",
        "lesson.done.title" to "Pelajaran selesai!",
        "lesson.done.xp" to "TOTAL XP", "lesson.done.accuracy" to "AKURASI", "lesson.done.time" to "WAKTU",
        "lesson.done.accuracy_value" to "{0}%",
        "lesson.done.streak" to "{0} hari berturut-turut!",
        "lesson.done.streak_sub" to "Belajar lagi besok untuk bonus XP.",
        "lesson.done.retry" to "Ulangi {0} soal yang salah",
        "lesson.done.retry_sub" to "±1 menit · masuk ulasan jika masih salah",
        "lesson.done.signup" to "Simpan progres — daftar gratis",
    )
    override val en = mapOf(
        "lesson.combo" to "COMBO ×{0}",
        "lesson.ok" to "Excellent!", "lesson.bad" to "Not quite", "lesson.pending" to "Submitted · score coming soon",
        "lesson.answer" to "Correct answer:", "lesson.xp" to "+{0}",
        "lesson.ask_ai" to "Ask AI why", "lesson.skip_listening" to "Can't listen now",
        "lesson.skip_speaking" to "Can't speak now", "lesson.unsupported_title" to "App update needed",
        "lesson.unsupported_body" to "This question type needs a newer app version. Skip it for now — it won't count as wrong.",
        "lesson.kind.listening" to "Listening", "lesson.kind.reading" to "Reading", "lesson.kind.speaking" to "Speaking",
        "lesson.kind.writing" to "Writing", "lesson.kind.word" to "New word", "lesson.kind.sentence" to "Sentence",
        "lesson.kind.image" to "Pick the picture", "lesson.kind.tone" to "Tones", "lesson.kind.fill" to "Fill in the blank",
        "lesson.kind.order" to "Build the sentence", "lesson.kind.match" to "Match", "lesson.kind.parts" to "Components",
        "lesson.kind.compose" to "Build a character", "lesson.kind.explain" to "Explanation", "lesson.close" to "Close",
        "lesson.done.title" to "Lesson complete!",
        "lesson.done.xp" to "TOTAL XP", "lesson.done.accuracy" to "ACCURACY", "lesson.done.time" to "TIME",
        "lesson.done.accuracy_value" to "{0}%",
        "lesson.done.streak" to "{0}-day streak!",
        "lesson.done.streak_sub" to "Learn again tomorrow for bonus XP.",
        "lesson.done.retry" to "Retry {0} wrong answers",
        "lesson.done.retry_sub" to "±1 min · goes to review if still wrong",
        "lesson.done.signup" to "Save progress — sign up free",
    )
    override val zh = mapOf(
        "lesson.combo" to "连对 ×{0}",
        "lesson.ok" to "太棒了！", "lesson.bad" to "还差一点", "lesson.pending" to "已提交，稍后出分",
        "lesson.answer" to "正确答案：", "lesson.xp" to "+{0}",
        "lesson.ask_ai" to "问 AI 为什么", "lesson.skip_listening" to "现在不方便听",
        "lesson.skip_speaking" to "现在不方便说", "lesson.unsupported_title" to "需要更新 App",
        "lesson.unsupported_body" to "这种题型需要新版本 App。可以先跳过，不算错题。",
        "lesson.kind.listening" to "听力", "lesson.kind.reading" to "阅读", "lesson.kind.speaking" to "口语",
        "lesson.kind.writing" to "书写", "lesson.kind.word" to "新词", "lesson.kind.sentence" to "句子",
        "lesson.kind.image" to "看字选图", "lesson.kind.tone" to "声调", "lesson.kind.fill" to "填空",
        "lesson.kind.order" to "组句", "lesson.kind.match" to "配对", "lesson.kind.parts" to "部件",
        "lesson.kind.compose" to "部首组字", "lesson.kind.explain" to "讲解", "lesson.close" to "关闭",
        "lesson.done.title" to "课时完成！",
        "lesson.done.xp" to "总 XP", "lesson.done.accuracy" to "正确率", "lesson.done.time" to "用时",
        "lesson.done.accuracy_value" to "{0}%",
        "lesson.done.streak" to "连续 {0} 天！",
        "lesson.done.streak_sub" to "明天再来学习，可拿额外 XP。",
        "lesson.done.retry" to "重做 {0} 道错题",
        "lesson.done.retry_sub" to "约 1 分钟 · 再错进入复习",
        "lesson.done.signup" to "保存进度 — 免费注册",
    )
}
