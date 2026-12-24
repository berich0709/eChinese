package com.echinese.core.designsystem.components.learner

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.jetbrains.skia.Image
import java.util.concurrent.ConcurrentHashMap

private val jvmCoverCache = ConcurrentHashMap<LearnerCoverArt, ImageBitmap>()

internal actual fun loadLearnerCoverBitmap(art: LearnerCoverArt): ImageBitmap? {
    jvmCoverCache[art]?.let { return it }
    val bytes = runCatching {
        LearnerCoverArt::class.java.classLoader
            ?.getResourceAsStream(art.resourcePath)
            ?.use { it.readBytes() }
    }.getOrNull() ?: return null
    val decoded = runCatching {
        Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull() ?: return null
    jvmCoverCache[art] = decoded
    return decoded
}
