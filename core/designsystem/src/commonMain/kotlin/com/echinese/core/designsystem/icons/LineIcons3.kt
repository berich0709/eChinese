package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector

internal val IconHeadph: ImageVector by lazy {
    icon("Headph") {
        linearPath() {
            moveTo(4f, 16f)
            lineTo(4f, 12f)
            arcTo(8f, 8f, 0f, false, true, 20f, 12f)
            lineTo(20f, 16f)
        }
        linearPath() {
            moveTo(4.8f, 14f)
            lineTo(5.7f, 14f)
            arcTo(1.8f, 1.8f, 0f, false, true, 7.5f, 15.8f)
            lineTo(7.5f, 18.7f)
            arcTo(1.8f, 1.8f, 0f, false, true, 5.7f, 20.5f)
            lineTo(4.8f, 20.5f)
            arcTo(1.8f, 1.8f, 0f, false, true, 3f, 18.7f)
            lineTo(3f, 15.8f)
            arcTo(1.8f, 1.8f, 0f, false, true, 4.8f, 14f)
            close()
        }
        linearPath() {
            moveTo(18.3f, 14f)
            lineTo(19.2f, 14f)
            arcTo(1.8f, 1.8f, 0f, false, true, 21f, 15.8f)
            lineTo(21f, 18.7f)
            arcTo(1.8f, 1.8f, 0f, false, true, 19.2f, 20.5f)
            lineTo(18.3f, 20.5f)
            arcTo(1.8f, 1.8f, 0f, false, true, 16.5f, 18.7f)
            lineTo(16.5f, 15.8f)
            arcTo(1.8f, 1.8f, 0f, false, true, 18.3f, 14f)
            close()
        }
    }
}

internal val IconPen: ImageVector by lazy {
    icon("Pen") {
        linearPath() {
            moveTo(4f, 20f)
            lineTo(8.5f, 19f)
            lineTo(19f, 8.5f)
            lineTo(15.5f, 5f)
            lineTo(5f, 15.5f)
            close()
        }
        linearPath() {
            moveTo(13.5f, 7f)
            lineTo(17f, 10.5f)
        }
    }
}

internal val IconTone: ImageVector by lazy {
    icon("Tone") {
        linearPath() {
            moveTo(3f, 12f)
            curveTo(5f, 6f, 7f, 6f, 9f, 12f)
            curveTo(11f, 18f, 13f, 18f, 15f, 12f)
            curveTo(17f, 6f, 19f, 6f, 21f, 12f)
        }
    }
}

internal val IconFlag: ImageVector by lazy {
    icon("Flag") {
        linearPath() {
            moveTo(5f, 21f)
            lineTo(5f, 4f)
            moveTo(5f, 4f)
            lineTo(16f, 4f)
            lineTo(14f, 8f)
            lineTo(16f, 12f)
            lineTo(5f, 12f)
        }
    }
}

internal val IconWifi: ImageVector by lazy {
    icon("Wifi") {
        linearPath() {
            moveTo(2.5f, 9f)
            arcTo(14f, 14f, 0f, false, true, 21.5f, 9f)
            moveTo(5.5f, 12.5f)
            arcTo(9.5f, 9.5f, 0f, false, true, 18.5f, 12.5f)
            moveTo(8.5f, 16f)
            arcTo(5f, 5f, 0f, false, true, 15.5f, 16f)
        }
        linearPath(fill = Ink) {
            moveTo(13f, 19.5f)
            arcTo(1f, 1f, 0f, false, true, 12f, 20.5f)
            arcTo(1f, 1f, 0f, false, true, 11f, 19.5f)
            arcTo(1f, 1f, 0f, false, true, 12f, 18.5f)
            arcTo(1f, 1f, 0f, false, true, 13f, 19.5f)
            close()
        }
    }
}

internal val IconPause: ImageVector by lazy {
    icon("Pause") {
        linearPath() {
            moveTo(9f, 6f)
            lineTo(9f, 18f)
            moveTo(15f, 6f)
            lineTo(15f, 18f)
        }
    }
}

internal val IconPlay: ImageVector by lazy {
    icon("Play") {
        linearPath() {
            moveTo(8f, 5f)
            lineTo(19f, 12f)
            lineTo(8f, 19f)
            close()
        }
    }
}

internal val IconFullscreen: ImageVector by lazy {
    icon("Fullscreen") {
        linearPath() {
            moveTo(4f, 9f)
            lineTo(4f, 4f)
            lineTo(9f, 4f)
            moveTo(15f, 4f)
            lineTo(20f, 4f)
            lineTo(20f, 9f)
            moveTo(20f, 15f)
            lineTo(20f, 20f)
            lineTo(15f, 20f)
            moveTo(9f, 20f)
            lineTo(4f, 20f)
            lineTo(4f, 15f)
        }
    }
}

internal val IconFullscreenExit: ImageVector by lazy {
    icon("FullscreenExit") {
        linearPath() {
            moveTo(9f, 4f)
            lineTo(9f, 9f)
            lineTo(4f, 9f)
            moveTo(15f, 4f)
            lineTo(15f, 9f)
            lineTo(20f, 9f)
            moveTo(20f, 15f)
            lineTo(15f, 15f)
            lineTo(15f, 20f)
            moveTo(4f, 15f)
            lineTo(9f, 15f)
            lineTo(9f, 20f)
        }
    }
}

internal val IconSync: ImageVector by lazy {
    icon("Sync") {
        linearPath() {
            moveTo(20f, 11f)
            arcTo(8f, 8f, 0f, false, false, 5.5f, 7f)
            moveTo(4f, 4f)
            lineTo(4f, 8f)
            lineTo(8f, 8f)
            moveTo(4f, 13f)
            arcTo(8f, 8f, 0f, false, false, 18.5f, 17f)
            moveTo(20f, 20f)
            lineTo(20f, 16f)
            lineTo(16f, 16f)
        }
    }
}

internal val IconSpeaker: ImageVector by lazy {
    icon("Speaker") {
        linearPath(fill = Ink) {
            moveTo(4f, 9.5f)
            lineTo(7.5f, 9.5f)
            lineTo(12.5f, 5f)
            lineTo(12.5f, 19f)
            lineTo(7.5f, 14.5f)
            lineTo(4f, 14.5f)
            close()
        }
        linearPath() {
            moveTo(16f, 9f)
            arcTo(4f, 4f, 0f, false, true, 16f, 15f)
            moveTo(18.6f, 6.5f)
            arcTo(7.5f, 7.5f, 0f, false, true, 18.6f, 17.5f)
        }
    }
}

internal val IconStar: ImageVector by lazy {
    icon("Star") {
        linearPath(fill = Ink, stroke = null) {
            moveTo(12f, 2.6f)
            lineTo(14.9f, 8.6f)
            lineTo(21.4f, 9.4f)
            lineTo(16.6f, 13.9f)
            lineTo(17.8f, 20.4f)
            lineTo(12f, 17.2f)
            lineTo(6.2f, 20.4f)
            lineTo(7.4f, 13.9f)
            lineTo(2.6f, 9.4f)
            lineTo(9.1f, 8.6f)
            close()
        }
    }
}

internal val IconFlame: ImageVector by lazy {
    icon("Flame") {
        linearPath(fill = Ink, stroke = null) {
            moveTo(12.6f, 2f)
            curveTo(13f, 5.4f, 17.5f, 7.6f, 17.5f, 12.6f)
            arcTo(5.5f, 5.5f, 0f, false, true, 12f, 22f)
            arcTo(5.6f, 5.6f, 0f, false, true, 6.4f, 16.3f)
            curveTo(6.4f, 13.7f, 7.8f, 11.9f, 9.2f, 10.7f)
            curveTo(9.4f, 12.4f, 10.2f, 13.6f, 11.4f, 14.1f)
            curveTo(11.1f, 9.5f, 12.6f, 5.9f, 12.6f, 2f)
            close()
        }
    }
}

internal val IconBolt: ImageVector by lazy {
    icon("Bolt") {
        linearPath(fill = Ink, stroke = null) {
            moveTo(13.5f, 2f)
            lineTo(4f, 14f)
            lineTo(10.5f, 14f)
            lineTo(9.5f, 22f)
            lineTo(19f, 10f)
            lineTo(12.5f, 10f)
            close()
        }
    }
}

internal val IconSpark: ImageVector by lazy {
    icon("Spark") {
        linearPath(fill = Ink, stroke = null) {
            moveTo(12f, 2.5f)
            lineTo(14.1f, 8.8f)
            lineTo(20.5f, 11f)
            lineTo(14.1f, 13.2f)
            lineTo(12f, 19.5f)
            lineTo(9.9f, 13.2f)
            lineTo(3.5f, 11f)
            lineTo(9.9f, 8.8f)
            close()
        }
        linearPath(fill = Ink, stroke = null) {
            moveTo(19f, 16f)
            lineTo(19.8f, 18.2f)
            lineTo(22f, 19f)
            lineTo(19.8f, 19.8f)
            lineTo(19f, 22f)
            lineTo(18.2f, 19.8f)
            lineTo(16f, 19f)
            lineTo(18.2f, 18.2f)
            close()
        }
    }
}

internal val IconWa: ImageVector by lazy {
    icon("Wa") {
        linearPath() {
            moveTo(4f, 20f)
            lineTo(5.2f, 16.2f)
            arcTo(8.2f, 8.2f, 0f, true, true, 8.2f, 19f)
            close()
        }
        linearPath(fill = Ink, stroke = null) {
            moveTo(9f, 9.5f)
            curveTo(9.3f, 11.5f, 11f, 13.7f, 13.8f, 14.5f)
            lineTo(15f, 13.2f)
            lineTo(13.2f, 12.2f)
            lineTo(12.2f, 13f)
            arcTo(4f, 4f, 0f, false, true, 10.4f, 11.1f)
            lineTo(11.2f, 10.1f)
            lineTo(10.2f, 8.3f)
            close()
        }
    }
}
