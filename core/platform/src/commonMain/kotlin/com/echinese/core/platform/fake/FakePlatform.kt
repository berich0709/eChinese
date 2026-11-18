package com.echinese.core.platform.fake

import com.echinese.core.model.content.MediaRef
import com.echinese.core.platform.api.Analytics
import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AudioState
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.CrashReporter
import com.echinese.core.platform.api.DeviceProfile
import com.echinese.core.platform.api.DeviceTier
import com.echinese.core.platform.api.Haptics
import com.echinese.core.platform.api.PlatformServices
import com.echinese.core.platform.api.PushService
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.api.Recording
import com.echinese.core.platform.api.Scanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/**
 * 假的平台服务：单测、截图测试、桌面预览使用，也是还没接真实实现时的占位。
 * 行为可预测：录音总是成功、扫码返回预设值、时钟可手动拨动。
 */
class FakeAudioPlayer : AudioPlayer {
    override val state = MutableStateFlow<AudioState>(AudioState.Idle)
    val played = mutableListOf<Pair<String, Float>>()
    override fun play(ref: MediaRef, speed: Float) {
        played += ref.url to speed
        state.value = AudioState.Playing(ref.url)
    }
    override fun pause() { state.value = AudioState.Idle }
    override fun stop() { state.value = AudioState.Idle }
}

class FakeRecorder(var permission: Boolean = true) : Recorder {
    private var recording = false
    override val level: Flow<Float> = flowOf(0.3f)
    override suspend fun hasPermission() = permission
    override suspend fun requestPermission() = permission
    override suspend fun start(): Boolean = permission.also { recording = it }
    override suspend fun stop(): Recording? = if (recording) Recording("fake://recording.m4a", 2400).also { recording = false } else null
}

class FakeClock(var now: Long = 1_795_600_000_000) : Clock {
    override fun nowMs() = now
}

class FakeDevice(
    override val tier: DeviceTier = DeviceTier.Mid,
    override val ramMb: Int = 3072,
    override val appVersionCode: Int = 1,
) : DeviceProfile {
    override val metered: StateFlow<Boolean> = MutableStateFlow(false)
    override val online: StateFlow<Boolean> = MutableStateFlow(true)
}

class RecordingAnalytics : Analytics {
    val events = mutableListOf<Pair<String, Map<String, Any?>>>()
    override fun track(event: String, params: Map<String, Any?>) { events += event to params }
}

object NoopCrash : CrashReporter {
    override fun record(t: Throwable, context: Map<String, String>) {}
    override fun breadcrumb(message: String) {}
    override fun setUser(id: String?) {}
}

object NoopHaptics : Haptics

object NoopPush : PushService {
    override suspend fun token(): String? = null
    override val messages: Flow<Map<String, String>> = emptyFlow()
}

class FakeScanner(var result: String? = "https://echinese.app/join/JAYA-HSK4-2711") : Scanner {
    override suspend fun scan(): String? = result
}

fun fakePlatform(): PlatformServices = PlatformServices(
    audio = FakeAudioPlayer(),
    recorder = FakeRecorder(),
    device = FakeDevice(),
    clock = FakeClock(),
    haptics = NoopHaptics,
    crash = NoopCrash,
    analytics = RecordingAnalytics(),
    push = NoopPush,
    scanner = FakeScanner(),
)
