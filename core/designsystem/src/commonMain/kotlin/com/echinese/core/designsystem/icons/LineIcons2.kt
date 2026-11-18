package com.echinese.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector

internal val IconMe: ImageVector by lazy {
    icon("Me") {
        linearPath() {
            moveTo(16f, 8f)
            arcTo(4f, 4f, 0f, false, true, 12f, 12f)
            arcTo(4f, 4f, 0f, false, true, 8f, 8f)
            arcTo(4f, 4f, 0f, false, true, 12f, 4f)
            arcTo(4f, 4f, 0f, false, true, 16f, 8f)
            close()
        }
        linearPath() {
            moveTo(4f, 21f)
            arcTo(8f, 8f, 0f, false, true, 20f, 21f)
        }
    }
}

internal val IconQr: ImageVector by lazy {
    icon("Qr") {
        linearPath() {
            moveTo(4.7f, 3.5f)
            lineTo(8.8f, 3.5f)
            arcTo(1.2f, 1.2f, 0f, false, true, 10f, 4.7f)
            lineTo(10f, 8.8f)
            arcTo(1.2f, 1.2f, 0f, false, true, 8.8f, 10f)
            lineTo(4.7f, 10f)
            arcTo(1.2f, 1.2f, 0f, false, true, 3.5f, 8.8f)
            lineTo(3.5f, 4.7f)
            arcTo(1.2f, 1.2f, 0f, false, true, 4.7f, 3.5f)
            close()
        }
        linearPath() {
            moveTo(15.2f, 3.5f)
            lineTo(19.3f, 3.5f)
            arcTo(1.2f, 1.2f, 0f, false, true, 20.5f, 4.7f)
            lineTo(20.5f, 8.8f)
            arcTo(1.2f, 1.2f, 0f, false, true, 19.3f, 10f)
            lineTo(15.2f, 10f)
            arcTo(1.2f, 1.2f, 0f, false, true, 14f, 8.8f)
            lineTo(14f, 4.7f)
            arcTo(1.2f, 1.2f, 0f, false, true, 15.2f, 3.5f)
            close()
        }
        linearPath() {
            moveTo(4.7f, 14f)
            lineTo(8.8f, 14f)
            arcTo(1.2f, 1.2f, 0f, false, true, 10f, 15.2f)
            lineTo(10f, 19.3f)
            arcTo(1.2f, 1.2f, 0f, false, true, 8.8f, 20.5f)
            lineTo(4.7f, 20.5f)
            arcTo(1.2f, 1.2f, 0f, false, true, 3.5f, 19.3f)
            lineTo(3.5f, 15.2f)
            arcTo(1.2f, 1.2f, 0f, false, true, 4.7f, 14f)
            close()
        }
        linearPath() {
            moveTo(14f, 14f)
            lineTo(17f, 14f)
            lineTo(17f, 17f)
            moveTo(20.5f, 14f)
            lineTo(20.5f, 14.5f)
            moveTo(14f, 20.5f)
            lineTo(17f, 20.5f)
            moveTo(20.5f, 17.5f)
            lineTo(20.5f, 20.5f)
        }
    }
}

internal val IconDownload: ImageVector by lazy {
    icon("Download") {
        linearPath() {
            moveTo(12f, 3.5f)
            lineTo(12f, 14.5f)
            moveTo(7.5f, 10f)
            lineTo(12f, 14.5f)
            lineTo(16.5f, 10f)
            moveTo(4.5f, 20f)
            lineTo(19.5f, 20f)
        }
    }
}

internal val IconGlobe: ImageVector by lazy {
    icon("Globe") {
        linearPath() {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, false, true, 12f, 21f)
            arcTo(9f, 9f, 0f, false, true, 3f, 12f)
            arcTo(9f, 9f, 0f, false, true, 12f, 3f)
            arcTo(9f, 9f, 0f, false, true, 21f, 12f)
            close()
        }
        linearPath() {
            moveTo(3f, 12f)
            lineTo(21f, 12f)
            moveTo(12f, 3f)
            arcTo(14f, 14f, 0f, false, true, 12f, 21f)
            moveTo(12f, 3f)
            arcTo(14f, 14f, 0f, false, false, 12f, 21f)
        }
    }
}

internal val IconPalette: ImageVector by lazy {
    icon("Palette") {
        linearPath() {
            moveTo(12f, 3f)
            arcTo(9f, 9f, 0f, true, false, 12f, 21f)
            curveTo(13.3f, 21f, 13.7f, 20f, 13.2f, 19.1f)
            curveTo(12.6f, 18.1f, 13.3f, 16.8f, 14.5f, 16.8f)
            lineTo(17f, 16.8f)
            arcTo(4f, 4f, 0f, false, false, 21f, 12.8f)
            curveTo(21f, 7.4f, 17f, 3f, 12f, 3f)
            close()
        }
        linearPath(fill = Ink) {
            moveTo(8.5f, 11f)
            arcTo(1f, 1f, 0f, false, true, 7.5f, 12f)
            arcTo(1f, 1f, 0f, false, true, 6.5f, 11f)
            arcTo(1f, 1f, 0f, false, true, 7.5f, 10f)
            arcTo(1f, 1f, 0f, false, true, 8.5f, 11f)
            close()
        }
        linearPath(fill = Ink) {
            moveTo(11.5f, 7f)
            arcTo(1f, 1f, 0f, false, true, 10.5f, 8f)
            arcTo(1f, 1f, 0f, false, true, 9.5f, 7f)
            arcTo(1f, 1f, 0f, false, true, 10.5f, 6f)
            arcTo(1f, 1f, 0f, false, true, 11.5f, 7f)
            close()
        }
        linearPath(fill = Ink) {
            moveTo(16.5f, 7.5f)
            arcTo(1f, 1f, 0f, false, true, 15.5f, 8.5f)
            arcTo(1f, 1f, 0f, false, true, 14.5f, 7.5f)
            arcTo(1f, 1f, 0f, false, true, 15.5f, 6.5f)
            arcTo(1f, 1f, 0f, false, true, 16.5f, 7.5f)
            close()
        }
    }
}

internal val IconBell: ImageVector by lazy {
    icon("Bell") {
        linearPath() {
            moveTo(6f, 16f)
            lineTo(6f, 11f)
            arcTo(6f, 6f, 0f, false, true, 18f, 11f)
            lineTo(18f, 16f)
            lineTo(19.5f, 18f)
            lineTo(4.5f, 18f)
            close()
        }
        linearPath() {
            moveTo(10f, 21f)
            lineTo(14f, 21f)
        }
    }
}

internal val IconLogout: ImageVector by lazy {
    icon("Logout") {
        linearPath() {
            moveTo(14f, 4f)
            lineTo(19f, 4f)
            lineTo(19f, 20f)
            lineTo(14f, 20f)
            moveTo(10f, 8f)
            lineTo(6f, 12f)
            lineTo(10f, 16f)
            moveTo(6f, 12f)
            lineTo(16f, 12f)
        }
    }
}

internal val IconKey: ImageVector by lazy {
    icon("Key") {
        linearPath() {
            moveTo(12f, 15f)
            arcTo(4f, 4f, 0f, false, true, 8f, 19f)
            arcTo(4f, 4f, 0f, false, true, 4f, 15f)
            arcTo(4f, 4f, 0f, false, true, 8f, 11f)
            arcTo(4f, 4f, 0f, false, true, 12f, 15f)
            close()
        }
        linearPath() {
            moveTo(11f, 12f)
            lineTo(19.5f, 3.5f)
            moveTo(16.5f, 6.5f)
            lineTo(19.5f, 9.5f)
            moveTo(14.5f, 8.5f)
            lineTo(16.5f, 10.5f)
        }
    }
}

internal val IconClock: ImageVector by lazy {
    icon("Clock") {
        linearPath() {
            moveTo(20.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, false, true, 12f, 20.5f)
            arcTo(8.5f, 8.5f, 0f, false, true, 3.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, false, true, 12f, 3.5f)
            arcTo(8.5f, 8.5f, 0f, false, true, 20.5f, 12f)
            close()
        }
        linearPath() {
            moveTo(12f, 7.5f)
            lineTo(12f, 12f)
            lineTo(15f, 14f)
        }
    }
}

internal val IconGrid: ImageVector by lazy {
    icon("Grid") {
        linearPath() {
            moveTo(5.5f, 4f)
            lineTo(9.5f, 4f)
            arcTo(1.5f, 1.5f, 0f, false, true, 11f, 5.5f)
            lineTo(11f, 9.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 9.5f, 11f)
            lineTo(5.5f, 11f)
            arcTo(1.5f, 1.5f, 0f, false, true, 4f, 9.5f)
            lineTo(4f, 5.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 4f)
            close()
        }
        linearPath() {
            moveTo(14.5f, 4f)
            lineTo(18.5f, 4f)
            arcTo(1.5f, 1.5f, 0f, false, true, 20f, 5.5f)
            lineTo(20f, 9.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 18.5f, 11f)
            lineTo(14.5f, 11f)
            arcTo(1.5f, 1.5f, 0f, false, true, 13f, 9.5f)
            lineTo(13f, 5.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 14.5f, 4f)
            close()
        }
        linearPath() {
            moveTo(5.5f, 13f)
            lineTo(9.5f, 13f)
            arcTo(1.5f, 1.5f, 0f, false, true, 11f, 14.5f)
            lineTo(11f, 18.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 9.5f, 20f)
            lineTo(5.5f, 20f)
            arcTo(1.5f, 1.5f, 0f, false, true, 4f, 18.5f)
            lineTo(4f, 14.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 5.5f, 13f)
            close()
        }
        linearPath() {
            moveTo(14.5f, 13f)
            lineTo(18.5f, 13f)
            arcTo(1.5f, 1.5f, 0f, false, true, 20f, 14.5f)
            lineTo(20f, 18.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 18.5f, 20f)
            lineTo(14.5f, 20f)
            arcTo(1.5f, 1.5f, 0f, false, true, 13f, 18.5f)
            lineTo(13f, 14.5f)
            arcTo(1.5f, 1.5f, 0f, false, true, 14.5f, 13f)
            close()
        }
    }
}

internal val IconMail: ImageVector by lazy {
    icon("Mail") {
        linearPath() {
            moveTo(5.5f, 5f)
            lineTo(18.5f, 5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 21f, 7.5f)
            lineTo(21f, 16.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 18.5f, 19f)
            lineTo(5.5f, 19f)
            arcTo(2.5f, 2.5f, 0f, false, true, 3f, 16.5f)
            lineTo(3f, 7.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 5.5f, 5f)
            close()
        }
        linearPath() {
            moveTo(3.5f, 7f)
            lineTo(12f, 13f)
            lineTo(20.5f, 7f)
        }
    }
}

internal val IconBuilding: ImageVector by lazy {
    icon("Building") {
        linearPath() {
            moveTo(4f, 21f)
            lineTo(4f, 5f)
            arcTo(1f, 1f, 0f, false, true, 5f, 4f)
            lineTo(14f, 4f)
            lineTo(14f, 21f)
            moveTo(14f, 9f)
            lineTo(19f, 9f)
            arcTo(1f, 1f, 0f, false, true, 20f, 10f)
            lineTo(20f, 21f)
            moveTo(8f, 8f)
            lineTo(10f, 8f)
            moveTo(8f, 12f)
            lineTo(10f, 12f)
            moveTo(8f, 16f)
            lineTo(10f, 16f)
            moveTo(3f, 21f)
            lineTo(21f, 21f)
        }
    }
}

internal val IconTarget: ImageVector by lazy {
    icon("Target") {
        linearPath() {
            moveTo(20.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, false, true, 12f, 20.5f)
            arcTo(8.5f, 8.5f, 0f, false, true, 3.5f, 12f)
            arcTo(8.5f, 8.5f, 0f, false, true, 12f, 3.5f)
            arcTo(8.5f, 8.5f, 0f, false, true, 20.5f, 12f)
            close()
        }
        linearPath() {
            moveTo(16.5f, 12f)
            arcTo(4.5f, 4.5f, 0f, false, true, 12f, 16.5f)
            arcTo(4.5f, 4.5f, 0f, false, true, 7.5f, 12f)
            arcTo(4.5f, 4.5f, 0f, false, true, 12f, 7.5f)
            arcTo(4.5f, 4.5f, 0f, false, true, 16.5f, 12f)
            close()
        }
        linearPath(fill = Ink) {
            moveTo(13f, 12f)
            arcTo(1f, 1f, 0f, false, true, 12f, 13f)
            arcTo(1f, 1f, 0f, false, true, 11f, 12f)
            arcTo(1f, 1f, 0f, false, true, 12f, 11f)
            arcTo(1f, 1f, 0f, false, true, 13f, 12f)
            close()
        }
    }
}

internal val IconCards: ImageVector by lazy {
    icon("Cards") {
        linearPath() {
            moveTo(9.5f, 3f)
            lineTo(17.5f, 3f)
            arcTo(2.5f, 2.5f, 0f, false, true, 20f, 5.5f)
            lineTo(20f, 15.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 17.5f, 18f)
            lineTo(9.5f, 18f)
            arcTo(2.5f, 2.5f, 0f, false, true, 7f, 15.5f)
            lineTo(7f, 5.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 9.5f, 3f)
            close()
        }
        linearPath() {
            moveTo(4f, 7f)
            lineTo(4f, 18.5f)
            arcTo(2.5f, 2.5f, 0f, false, false, 6.5f, 21f)
            lineTo(15f, 21f)
        }
    }
}
