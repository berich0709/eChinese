package com.echinese.feature.learn.paths

import com.echinese.core.designsystem.i18n.StringTable

/**
 * 2–4 周分阶段微路径（`#/path/:slug`）与课程广场路径推荐栏三语文案表（前缀 `learner.path.`）。
 */
object LearningPathStrings : StringTable {
    override val prefix = "learner.path."

    override val id = mapOf(
        "learner.path.rail_title" to "Jalur Mikro Bertahap (2–4 Minggu)",
        "learner.path.rail_meta" to "{0} tahap · {1} kursus",
        "learner.path.active_badge" to "Jalur Utama Aktif",
        "learner.path.open_cta" to "Lihat jalur →",
        "learner.path.activate_cta" to "Jadikan Jalur Utama",
        "learner.path.deactivate_cta" to "Jeda Jalur Utama",
        "learner.path.signin_activate" to "Masuk untuk aktifkan jalur",
        "learner.path.progress_label" to "{0} / {1} tahap selesai",
        "learner.path.stage_title" to "Tahap {0}",
        "learner.path.stage_days" to "~{0} hari",
        "learner.path.stage_done" to "✓ Selesai",
        "learner.path.stage_skipped" to "Dilewati",
        "learner.path.skip_suggest" to "Disarankan lewati dari hasil Cek Level",
        "learner.path.skip_action" to "Tandai lewati tahap ini",
        "learner.path.unskip_action" to "Pulihkan tahap ini",
        "learner.path.speaking_chip" to "Bicara AI 2 Menit: {0}",
        "learner.path.exam_chip" to "Tryout Tahap →",
        "learner.path.missing" to "Jalur belajar ini belum tersedia atau sedang offline.",
    )

    override val en = mapOf(
        "learner.path.rail_title" to "Staged Micro-Paths (2–4 Weeks)",
        "learner.path.rail_meta" to "{0} stages · {1} courses",
        "learner.path.active_badge" to "Active Primary Path",
        "learner.path.open_cta" to "View path →",
        "learner.path.activate_cta" to "Set as Primary Path",
        "learner.path.deactivate_cta" to "Pause Primary Path",
        "learner.path.signin_activate" to "Sign in to activate path",
        "learner.path.progress_label" to "{0} / {1} stages completed",
        "learner.path.stage_title" to "Stage {0}",
        "learner.path.stage_days" to "~{0} days",
        "learner.path.stage_done" to "✓ Completed",
        "learner.path.stage_skipped" to "Skipped",
        "learner.path.skip_suggest" to "Placement suggests skipping",
        "learner.path.skip_action" to "Skip this stage",
        "learner.path.unskip_action" to "Restore this stage",
        "learner.path.speaking_chip" to "2-Min AI Speaking: {0}",
        "learner.path.exam_chip" to "Stage Mock Exam →",
        "learner.path.missing" to "This learning path is currently unavailable or offline.",
    )

    override val zh = mapOf(
        "learner.path.rail_title" to "分阶段微路径（2–4 周可达）",
        "learner.path.rail_meta" to "{0} 个阶段 · {1} 门课程",
        "learner.path.active_badge" to "当前主路线",
        "learner.path.open_cta" to "查看路线 →",
        "learner.path.activate_cta" to "设为主路线",
        "learner.path.deactivate_cta" to "暂停主路线",
        "learner.path.signin_activate" to "登录后激活主路线",
        "learner.path.progress_label" to "已完成 {0} / {1} 阶段",
        "learner.path.stage_title" to "阶段 {0}",
        "learner.path.stage_days" to "约 {0} 天",
        "learner.path.stage_done" to "✓ 已完成",
        "learner.path.stage_skipped" to "已跳过",
        "learner.path.skip_suggest" to "摸底已达标 · 建议跳过",
        "learner.path.skip_action" to "标记跳过本阶段",
        "learner.path.unskip_action" to "恢复学习本阶段",
        "learner.path.speaking_chip" to "2 分钟 AI 开口：{0}",
        "learner.path.exam_chip" to "阶段里程碑模考 →",
        "learner.path.missing" to "当前无法加载该微路径，请联网后重试。",
    )
}
