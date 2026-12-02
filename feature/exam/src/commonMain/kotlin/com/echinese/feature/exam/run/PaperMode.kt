package com.echinese.feature.exam.run

import com.echinese.core.model.route.Route

/*
 * 模考的两种模式（B-7，竞品借鉴 sop/21 第 02 节「正式模考模式」）：
 * - practice：练习模式，可暂停、交卷前可以看提示；
 * - exam：正式模式，计时不停、不能暂停，退出时提示「已作答的部分会保存，计时不会停」。
 *
 * [Route.PaperRoute.mode] 用这两个值（深链也接受）；不认识的值一律按正式模式处理，避免误把
 * 正式考试降级成可暂停的练习。纯函数，单测直接覆盖。
 */

/** 正式模式（Route.PaperRoute.mode 的默认值）。 */
internal const val PAPER_MODE_EXAM = "exam"

/** 练习模式。 */
internal const val PAPER_MODE_PRACTICE = "practice"

/** 模式选择面板的顺序：练习在前、正式在后（正式模式有退出成本，放在后面）。 */
internal val PAPER_MODES: List<String> = listOf(PAPER_MODE_PRACTICE, PAPER_MODE_EXAM)

/** 规范化 Route.PaperRoute.mode：只认 practice，其余（含 null / 拼错）都按正式模式。 */
internal fun paperModeOf(mode: String?): String =
    if (mode == PAPER_MODE_PRACTICE) PAPER_MODE_PRACTICE else PAPER_MODE_EXAM

/** 按模式打开试卷；mode 会在进入页面前被规范化。 */
internal fun paperRoute(paperId: String, mode: String): Route.PaperRoute =
    Route.PaperRoute(paperId, paperModeOf(mode))

/** 模式标题的文案键。 */
internal fun paperModeTitleKey(mode: String): String =
    if (paperModeOf(mode) == PAPER_MODE_PRACTICE) "exam.practice_mode" else "exam.exam_mode"

/** 模式说明（面板里的一句）的文案键。 */
internal fun paperModeDescKey(mode: String): String =
    if (paperModeOf(mode) == PAPER_MODE_PRACTICE) {
        "exam.mode.practice_desc"
    } else {
        "exam.mode.exam_desc"
    }
