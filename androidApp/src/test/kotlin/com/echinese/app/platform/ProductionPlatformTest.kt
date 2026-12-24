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
import com.echinese.shell.scan.SCANNER_UNSUPPORTED
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * P0-3：生产壳的 PlatformServices 每个字段都是正式实现。
 * 反射检查每个字段的运行类名：不能出现 core:platform fake 包的 Fake* / RecordingAnalytics 测试替身。
 */
class ProductionPlatformTest {

    @Test
    fun `P0-3 生产 PlatformServices 里没有 Fake 类型`() {
        val platform = productionPlatformServices(
            audio = stub(AudioPlayer::class.java),
            recorder = stub(Recorder::class.java),
            device = stub(DeviceProfile::class.java),
            clock = stub(Clock::class.java),
            haptics = stub(Haptics::class.java),
            crash = stub(CrashReporter::class.java),
            push = stub(PushService::class.java),
            sounds = stub(SoundEffects::class.java),
            reminders = stub(ReminderScheduler::class.java),
            share = stub(ShareService::class.java),
            links = stub(Links::class.java),
            social = stub(SocialSignIn::class.java),
            media = stub(MediaCache::class.java),
            secureStore = stub(SecureStore::class.java),
            avatarPicker = stub(AvatarPicker::class.java),
        )

        val services = PlatformServices::class.java.declaredFields
            .filter { !it.isSynthetic && !Modifier.isStatic(it.modifiers) }
            .associate { field ->
                field.isAccessible = true
                field.name to field.get(platform)
            }

        assertTrue(services.size > 1, "应能反射读到 PlatformServices 的每个字段")
        for ((name, service) in services) {
            assertNotNull(service, "PlatformServices.$name 不能为 null")
            val type = service.javaClass
            assertTrue(
                !type.simpleName.startsWith("Fake"),
                "PlatformServices.$name 落到了测试替身 ${type.name}",
            )
            assertTrue(
                !type.name.startsWith("com.echinese.core.platform.fake."),
                "PlatformServices.$name 落到了 core:platform fake 包 ${type.name}",
            )
        }
        assertTrue(services["analytics"] === NoopAnalytics, "埋点必须是明确禁用的 NoopAnalytics")
        assertTrue(services["scanner"] is DisabledScanner, "扫码必须是明确禁用的 DisabledScanner")
    }

    @Test
    fun `P0-3 DisabledScanner 返回暂不支持结果且不返回任何链接`() {
        val result = runBlocking { DisabledScanner().scan() }

        assertEquals(SCANNER_UNSUPPORTED, result)
        assertTrue(result?.contains("http", ignoreCase = true) != true, "不能返回链接：$result")
        assertTrue(result?.contains("echinese.app") != true, "不能返回演示链接：$result")
    }

    @Test
    fun `P0-3 NoopAnalytics 丢弃事件且不保留任何状态`() {
        NoopAnalytics.track("lesson.start", mapOf("id" to "s1", "count" to 1))

        val instanceFields = NoopAnalytics::class.java.declaredFields
            .filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic }
        assertTrue(instanceFields.isEmpty(), "NoopAnalytics 不应缓存事件")
    }

    /** 只用于填充 Android 组件参数：JDK 动态代理，构造 PlatformServices 时不会调用任何方法。 */
    @Suppress("UNCHECKED_CAST")
    private fun <T> stub(type: Class<T>): T =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, method, args ->
            when (method.name) {
                "toString" -> "stub(${type.simpleName})"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                else -> defaultValue(method.returnType)
            }
        } as T

    private fun defaultValue(type: Class<*>): Any? = when (type) {
        java.lang.Boolean.TYPE -> false
        java.lang.Byte.TYPE -> 0.toByte()
        java.lang.Character.TYPE -> '\u0000'
        java.lang.Short.TYPE -> 0.toShort()
        java.lang.Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Float.TYPE -> 0f
        java.lang.Double.TYPE -> 0.0
        else -> null
    }
}
