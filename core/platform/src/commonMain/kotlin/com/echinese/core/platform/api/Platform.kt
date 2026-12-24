package com.echinese.core.platform.api

import com.echinese.core.model.play.MediaRef
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.StateFlow

/*
 * 平台服务接口。业务代码只依赖这些接口；Android 实现放在 core:platform 的 androidMain（无第三方依赖）
 * 或 androidApp（需要第三方 SDK 的，如崩溃上报）。iOS 以后各自实现，接口不变。
 */

/** 音频播放：全局只有一个播放器（低端机内存）。 */
interface AudioPlayer {
    val state: StateFlow<AudioState>
    /** 播放；[speed] 0.6 为慢速。同时只播一个，新的会打断旧的。 */
    fun play(ref: MediaRef, speed: Float = 1f)
    fun pause()
    fun stop()
}

sealed interface AudioState {
    data object Idle : AudioState
    data class Loading(val url: String) : AudioState
    data class Playing(val url: String, val positionMs: Long = 0, val durationMs: Long = 0) : AudioState
    data class Failed(val url: String, val reason: String) : AudioState
}

/** 录音：跟读题使用。没有权限时 [start] 返回 false，由界面给出「现在不方便说」入口。 */
interface Recorder {
    val level: Flow<Float>
    suspend fun hasPermission(): Boolean
    suspend fun requestPermission(): Boolean
    suspend fun start(): Boolean
    /** 结束录音，返回本地录音引用；没在录音时返回 null。 */
    suspend fun stop(): Recording?
}

data class Recording(val localPath: String, val durationMs: Long)

/** 设备档位：决定动效分级、预取策略、音视频码率。 */
enum class DeviceTier { Low, Mid, High }

interface DeviceProfile {
    val tier: DeviceTier
    val ramMb: Int
    /** 是否在计费网络（移动数据）上：决定是否预取、是否下载。 */
    val metered: StateFlow<Boolean>
    val online: StateFlow<Boolean>
    val appVersionCode: Int
    /** 系统语言（BCP 47 主标签，如 zh / id / en）：首次启动的界面语言跟随它，不支持的语言用 id。 */
    val languageTag: String get() = "id"
}

/** 时钟：业务代码不要直接取系统时间（便于测试与跨平台）。 */
fun interface Clock {
    fun nowMs(): Long
}

interface Haptics {
    fun tap() {}
    fun success() {}
    fun error() {}
}

/** 界面音效（体感规范 docs/体感规范.md）：五种短音效，资源打包在壳里（合计 ≤ 30KB）。 */
enum class Sfx { Tap, Correct, Wrong, Complete, Combo }

/**
 * 音效播放：预加载、低延迟（Android 用 SoundPool），与 [AudioPlayer]（课程音频）互不打断。
 * 是否播放由调用方按用户设置（UserSettings.soundOn）决定；实现本身不读设置。
 */
interface SoundEffects {
    fun play(effect: Sfx) {}
}

object NoopSounds : SoundEffects

/**
 * 每日学习提醒（本机通知，不依赖推送服务）。[minuteOfDay] 为 null 时取消；
 * 通知点开回到 App 学习 Tab。Android 用 AlarmManager + 通知渠道实现。
 */
interface ReminderScheduler {
    fun schedule(minuteOfDay: Int?) {}
}

object NoopReminders : ReminderScheduler

interface CrashReporter {
    fun record(t: Throwable, context: Map<String, String> = emptyMap())
    fun breadcrumb(message: String)
    fun setUser(id: String?)
}

/** 行为埋点（和学习事件分开：埋点可以丢，学习事件不能丢）。 */
interface Analytics {
    fun track(event: String, params: Map<String, Any?> = emptyMap())
}

/**
 * 推送（需求池 17、sop/23）。通道可换：Android 正式用 FCM、国内测试用极光（构建时 PUSH_PROVIDER 二选一）。FCM：[token] 在没有配置 Firebase（BuildConfig 为空）时返回 null，
 * 上层据此不上报；[messages] 是前台收到的数据消息（键值对）；[requestPermission] 在 Android 13+ 弹通知权限。
 */
interface PushService {
    /** 推送通道（sop/23）："fcm"（印尼正式）/ "jpush"（国内测试）/ "none"。登记设备时一起上报，后端按它选发送适配器。 */
    val provider: String get() = "none"
    suspend fun token(): String?
    val messages: Flow<Map<String, String>>
    /** token 轮换（FCM onNewToken）：有新 token 时发出，壳据此重新登记。默认不发。 */
    val tokenChanges: Flow<String> get() = emptyFlow()
    suspend fun requestPermission(): Boolean = true
}

/**
 * 第三方账号登录（需求池 15）：Google（Android Credential Manager）、Apple（iOS）、LINE……
 * [available] 由平台决定（没配 client id / 设备没有 Play 服务 → false，登录页不显示该按钮）；
 * [signIn] 返回带 idToken 的凭据，交给 AuthApi.exchangeExternal 换会话；用户取消返回 null。
 */
interface SocialSignIn {
    fun available(provider: String): Boolean = false
    suspend fun signIn(provider: String): SocialCredential? = null
}

data class SocialCredential(val provider: String, val idToken: String, val email: String? = null, val displayName: String? = null)

object NoopSocialSignIn : SocialSignIn

/** 扫码：用系统能力（Android：Google 码扫描服务），不打包扫码库。取消时返回 null。 */
interface Scanner {
    suspend fun scan(): String?
}

/**
 * 系统分享（周报分享给家长，WhatsApp 优先）。Android 用 ACTION_SEND 文本分享面板；
 * 返回 false 表示没有可用的分享方式（界面改为复制链接）。
 */
interface ShareService {
    fun shareText(text: String): Boolean = false

    /**
     * 分享一张图片（周报卡、成绩卡，需求池 16）：[argb] 是 width × height 的 ARGB 像素
     * （Compose 侧用 ImageBitmap.readPixels 取），平台转成 PNG 临时文件后走系统分享面板；[text] 作为附带文字。
     * 返回 false 时界面退回文字分享。
     */
    fun shareImage(width: Int, height: Int, argb: IntArray, text: String? = null): Boolean = false
}

object NoopShare : ShareService

/** 打开外部链接 / 深链（WhatsApp `https://wa.me/<号码>`、LINE `https://line.me/R/ti/p/@<id>`、网页）。没有能处理的应用返回 false。 */
interface Links {
    fun open(url: String): Boolean = false
}

object NoopLinks : Links

/**
 * 头像选图（REQ-016）：从系统图库选图并压缩成 data URL base64（`data:image/jpeg;base64,...`，确保 < 2MB）。
 * 用户取消或平台不支持返回 null。
 */
interface AvatarPicker {
    suspend fun pickAvatarDataUrl(): String? = null
}

object NoopAvatarPicker : AvatarPicker

/** 一个应用里所有平台服务的集合，由 androidApp / iosApp 提供实现，shell 组装时注入。 */
/**
 * 媒体离线（docs/sop/24 第 3.5 节）：把课程里的图片 / 音频提前下载到本机缓存，之后播放器和图片组件优先用缓存，没网也能学。
 * [prefetch] 只下载还没缓存的地址，返回本次成功缓存的个数；失败的跳过不抛异常。[wifiOnly] 为 true 时不在移动网络下载。
 */
interface MediaCache {
    suspend fun prefetch(urls: List<String>, wifiOnly: Boolean = false): Int
    /**
     * 按媒体类型预取（12-10）：图片交给图片加载库（Coil）进它的磁盘缓存，界面直接命中；音频 / 视频下载到本机文件，播放器优先用本地文件。
     * 默认实现退回 [prefetch]（不区分类型）。
     */
    suspend fun prefetchAssets(assets: List<MediaAsset>, wifiOnly: Boolean = false): Int = prefetch(assets.map { it.url }, wifiOnly)
    /** 已缓存的个数（设置页「已下载」显示用）。 */
    suspend fun cachedCount(urls: List<String>): Int = 0
    /** 清空媒体缓存（设置页「存储」）。 */
    suspend fun clear() {}
}

/** 一个要预取的媒体。[kind] 见 [MediaAsset.Kind]。 */
data class MediaAsset(val url: String, val kind: String) {
    object Kind {
        const val IMAGE = "image"
        const val AUDIO = "audio"
        const val VIDEO = "video"
    }
}

object NoopMediaCache : MediaCache {
    override suspend fun prefetch(urls: List<String>, wifiOnly: Boolean): Int = 0
}

data class PlatformServices(
    val audio: AudioPlayer,
    val recorder: Recorder,
    val device: DeviceProfile,
    val clock: Clock,
    val haptics: Haptics,
    val crash: CrashReporter,
    val analytics: Analytics,
    val push: PushService,
    val scanner: Scanner,
    val sounds: SoundEffects = NoopSounds,
    val reminders: ReminderScheduler = NoopReminders,
    val share: ShareService = NoopShare,
    val links: Links = NoopLinks,
    val social: SocialSignIn = NoopSocialSignIn,
    val media: MediaCache = NoopMediaCache,
    /** 会话凭证等敏感值的本机存储（REQ-001）；生产壳传 Keystore 实现，测试默认进程内。 */
    val secureStore: SecureStore = MemorySecureStore(),
    /** 系统选图并压缩为头像 data URL（REQ-016）；测试与桌面端默认返回 null。 */
    val avatarPicker: AvatarPicker = NoopAvatarPicker,
)
