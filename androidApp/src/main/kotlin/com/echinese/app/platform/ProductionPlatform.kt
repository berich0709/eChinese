package com.echinese.app.platform

import com.echinese.core.platform.api.AudioPlayer
import com.echinese.core.platform.api.AvatarPicker
import com.echinese.core.platform.api.Clock
import com.echinese.core.platform.api.CrashReporter
import com.echinese.core.platform.api.DeviceProfile
import com.echinese.core.platform.api.Haptics
import com.echinese.core.platform.api.Links
import com.echinese.core.platform.api.MediaCache
import com.echinese.core.platform.api.PlatformServices
import com.echinese.core.platform.api.PushService
import com.echinese.core.platform.api.Recorder
import com.echinese.core.platform.api.ReminderScheduler
import com.echinese.core.platform.api.SecureStore
import com.echinese.core.platform.api.ShareService
import com.echinese.core.platform.api.SocialSignIn
import com.echinese.core.platform.api.SoundEffects

/**
 * P0-3：生产壳的 [PlatformServices] 组装：每个字段都显式给出正式实现，不再从测试替身起步。
 *
 * 扫码与埋点由这里固定成明确禁用的安全实现（[DisabledScanner] / [NoopAnalytics]）；
 * 所有字段都显式传参，以后新增字段时漏接线会编译失败，不会悄悄落到 core:platform 的测试实现上。
 */
internal fun productionPlatformServices(
    audio: AudioPlayer,
    recorder: Recorder,
    device: DeviceProfile,
    clock: Clock,
    haptics: Haptics,
    crash: CrashReporter,
    push: PushService,
    sounds: SoundEffects,
    reminders: ReminderScheduler,
    share: ShareService,
    links: Links,
    social: SocialSignIn,
    media: MediaCache,
    secureStore: SecureStore,
    avatarPicker: AvatarPicker,
): PlatformServices = PlatformServices(
    audio = audio,
    recorder = recorder,
    device = device,
    clock = clock,
    haptics = haptics,
    crash = crash,
    analytics = NoopAnalytics,
    push = push,
    scanner = DisabledScanner(),
    sounds = sounds,
    reminders = reminders,
    share = share,
    links = links,
    social = social,
    media = media,
    secureStore = secureStore,
    avatarPicker = avatarPicker,
)
