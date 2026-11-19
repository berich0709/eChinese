package com.echinese.engine.lesson.ui.exit

import androidx.compose.runtime.Composable
import com.echinese.core.designsystem.components.overlay.ConfirmSheet
import com.echinese.core.designsystem.i18n.LocalStrings

/**
 * 退出课时确认面板（原型 .exit-sheet）：标题、说明、「继续学习」主按钮与「保存并退出」危险按钮。
 * 只负责界面，保存断点和返回由宿主完成；点遮罩等同「继续学习」。
 */
@Composable
fun ExitSheet(
    onStay: () -> Unit,
    onSaveAndExit: () -> Unit,
) {
    val s = LocalStrings.current
    ConfirmSheet(
        title = s["lesson.exit_title"],
        message = s["lesson.exit_message"],
        primaryText = s["lesson.exit_stay"],
        onPrimary = onStay,
        onDismiss = onStay,
        dangerText = s["lesson.exit_save"],
        onDanger = onSaveAndExit,
    )
}
