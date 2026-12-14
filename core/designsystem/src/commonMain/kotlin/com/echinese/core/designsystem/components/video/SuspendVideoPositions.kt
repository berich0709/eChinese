package com.echinese.core.designsystem.components.video

/**
 * 续播位置的可选挂起读能力（P1-13）。
 *
 * 数据层实现（shell 的 StudyVideoPositions）用它把 SQLite 读取切到 IO 调度器；
 * 只实现 [com.echinese.core.designsystem.slot.VideoPositions] 的测试 / 预览实现仍走同步读。
 */
interface SuspendVideoPositions {
    suspend fun getSuspending(id: String): Long?
}
