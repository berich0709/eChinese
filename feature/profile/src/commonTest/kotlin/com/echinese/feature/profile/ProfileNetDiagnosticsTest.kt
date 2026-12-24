package com.echinese.feature.profile

import com.echinese.core.data.api.RealtimeConnectionState
import com.echinese.core.designsystem.i18n.Strings
import com.echinese.core.designsystem.i18n.problems
import com.echinese.core.model.Langs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** REQ-026：ProfileStrings 三语一致与调试面板 SSE/网络诊断摘要单测。 */
class ProfileNetDiagnosticsTest {

    @Test
    fun profileStrings三语一致且包含网络诊断与SSE文案() {
        assertTrue(ProfileStrings.problems().isEmpty(), ProfileStrings.problems().toString())
        val keys = listOf(
            "profile.debug.sse.badge",
            "profile.debug.sse.connected",
            "profile.debug.sse.connecting",
            "profile.debug.sse.disconnected",
            "profile.debug.net.title",
            "profile.debug.net.clear",
            "profile.debug.net.share",
            "profile.debug.net.empty",
        )
        keys.forEach { key ->
            assertTrue(ProfileStrings.id.containsKey(key), "id missing $key")
            assertTrue(ProfileStrings.en.containsKey(key), "en missing $key")
            assertTrue(ProfileStrings.zh.containsKey(key), "zh missing $key")
        }
    }

    @Test
    fun sse状态与摘要头格式化正确() {
        val zh = Strings(Langs.ZH, listOf(ProfileStrings))
        assertEquals("已连接", sseStateName(RealtimeConnectionState.Connected, zh))
        assertEquals("连接中", sseStateName(RealtimeConnectionState.Connecting, zh))
        assertEquals("未连接", sseStateName(RealtimeConnectionState.Disconnected, zh))

        assertEquals(
            "eChinese NetDiagnostics v42 | SSE=Connected",
            buildDiagnosticsSummaryHeader(42, RealtimeConnectionState.Connected),
        )
        assertEquals(
            "eChinese NetDiagnostics v42",
            buildDiagnosticsSummaryHeader(42, null),
        )
    }
}
