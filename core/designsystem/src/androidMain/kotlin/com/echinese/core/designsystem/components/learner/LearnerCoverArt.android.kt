package com.echinese.core.designsystem.components.learner

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

private val androidCoverCache = ConcurrentHashMap<LearnerCoverArt, ImageBitmap>()

internal actual fun loadLearnerCoverBitmap(art: LearnerCoverArt): ImageBitmap? {
    androidCoverCache[art]?.let { return it }
    val bytes = runCatching {
        LearnerCoverArt::class.java.classLoader
            ?.getResourceAsStream(art.resourcePath)
            ?.use { it.readBytes() }
    }.getOrNull() ?: return null
    val decoded = runCatching {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull() ?: return null
    androidCoverCache[art] = decoded
    return decoded
}
