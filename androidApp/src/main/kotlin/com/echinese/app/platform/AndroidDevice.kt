package com.echinese.app.platform

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import com.echinese.core.model.Langs
import com.echinese.core.platform.api.DeviceProfile
import com.echinese.core.platform.api.DeviceTier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Android 设备档位与网络状态（P-12）。
 *
 * - [ramMb]：`ActivityManager.MemoryInfo.totalMem`，系统物理内存总量；
 * - [tier]：系统标记的低端机或 ≤ 3GB 为 Low，≤ 6GB 为 Mid，其余 High；
 * - [online] / [metered]：默认网络回调实时更新，开飞行模式时 `onLost` 把状态置为离线；
 * - [appVersionCode]：`PackageInfo` 的版本号（API 28+ 用 longVersionCode）；
 * - [languageTag]：系统语言主标签（Q-09），只支持 zh / id / en，其余用印尼语。
 *
 * 进程内只有一个实例（P0-1，由 EchineseApp 创建）；[close] 在进程结束 / 测试时取消网络回调。
 */
class AndroidDevice(context: Context) : DeviceProfile {
    private val appContext = context.applicationContext
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val connectivity = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    override val ramMb: Int = readTotalRamMb(activityManager)
    override val tier: DeviceTier = deviceTierFor(ramMb, isLowRamDevice(activityManager))
    override val appVersionCode: Int = readAppVersionCode(appContext)
    override val languageTag: String = languageTagFor(Locale.getDefault().language)

    private val _online = MutableStateFlow(true)
    private val _metered = MutableStateFlow(false)
    override val online: StateFlow<Boolean> = _online.asStateFlow()
    override val metered: StateFlow<Boolean> = _metered.asStateFlow()

    @Volatile
    private var closed = false

    @Volatile
    private var networkCallbackRegistered = false

    /**
     * ACCESS_NETWORK_STATE 是普通权限，但必须先在 Manifest 声明。没有声明时保持初始的
     * 乐观值（在线、非计费），避免把整台设备误判为离线；调试面板会显示该状态。
     */
    private val hasNetworkStatePermission: Boolean =
        appContext.checkSelfPermission(Manifest.permission.ACCESS_NETWORK_STATE) ==
            PackageManager.PERMISSION_GRANTED

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            applyCapabilities(runCatching { connectivity?.getNetworkCapabilities(network) }.getOrNull())
        }

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            applyCapabilities(capabilities)
        }

        override fun onLost(network: Network) {
            if (closed) return
            _online.value = false
            _metered.value = false
        }
    }

    init {
        if (hasNetworkStatePermission) {
            refreshNetworkState()
            networkCallbackRegistered = runCatching {
                connectivity?.registerDefaultNetworkCallback(networkCallback)
            }.isSuccess
        }
    }

    /** 取消网络回调（进程结束 / 测试）；重复调用无副作用。 */
    fun close() {
        if (closed) return
        closed = true
        if (networkCallbackRegistered) {
            networkCallbackRegistered = false
            runCatching { connectivity?.unregisterNetworkCallback(networkCallback) }
        }
    }

    private fun refreshNetworkState() {
        val manager = connectivity ?: return
        val network = runCatching { manager.activeNetwork }.getOrNull()
        if (network == null) {
            _online.value = false
            _metered.value = false
            return
        }
        applyCapabilities(runCatching { manager.getNetworkCapabilities(network) }.getOrNull())
    }

    private fun applyCapabilities(capabilities: NetworkCapabilities?) {
        if (closed) return
        if (capabilities == null) {
            _online.value = false
            _metered.value = false
            return
        }
        _online.value = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        _metered.value = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
}

/** 1MB = 1024 × 1024 字节；界面里的 GB 也按 1024MB 换算。 */
private const val BYTES_PER_MB = 1024L * 1024L

/** ≤ 3GB（3072MB）算低端机。 */
internal const val LOW_RAM_MAX_MB = 3 * 1024

/** ≤ 6GB（6144MB）算中端机。 */
internal const val MID_RAM_MAX_MB = 6 * 1024

/** 内存 → 设备档位：系统标记的低端机优先，其次按物理内存分档。 */
internal fun deviceTierFor(ramMb: Int, isLowRamDevice: Boolean): DeviceTier = when {
    isLowRamDevice || ramMb <= LOW_RAM_MAX_MB -> DeviceTier.Low
    ramMb <= MID_RAM_MAX_MB -> DeviceTier.Mid
    else -> DeviceTier.High
}

/**
 * 系统语言 → 支持的界面语言（Q-09）：中文 / 英文跟随系统，印尼语（含旧代码 in）和
 * 其他不支持的语言都用印尼语。首次启动的界面语言由此决定，设置保存后不再覆盖。
 */
internal fun languageTagFor(language: String?): String = when (language?.trim()?.lowercase()) {
    Langs.ZH -> Langs.ZH
    Langs.EN -> Langs.EN
    else -> Langs.ID
}

/** 字节 → MB，向下取整；负数与超大值收敛到合法范围。 */
internal fun ramMbFromBytes(totalMemBytes: Long): Int =
    (totalMemBytes / BYTES_PER_MB).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

private fun readTotalRamMb(manager: ActivityManager?): Int {
    if (manager == null) return 0
    val info = ActivityManager.MemoryInfo()
    return runCatching {
        manager.getMemoryInfo(info)
        ramMbFromBytes(info.totalMem)
    }.getOrDefault(0)
}

private fun isLowRamDevice(manager: ActivityManager?): Boolean =
    runCatching { manager?.isLowRamDevice == true }.getOrDefault(false)

/** 版本号：API 28+ 取 longVersionCode，旧版本取已废弃的 versionCode。读不到时返回 0。 */
internal fun readAppVersionCode(context: Context): Int = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        info.longVersionCode.toInt()
    } else {
        legacyVersionCode(info)
    }
}.getOrDefault(0)

@Suppress("DEPRECATION")
private fun legacyVersionCode(info: PackageInfo): Int = info.versionCode
