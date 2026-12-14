package com.echinese.engine.step.stem

import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.fake.FakeAudioPlayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** P1-11 ②：自动播放发音（UserSettings.autoplayAudio）的三条路径（开 / 关 / 没有音频）。 */
class AudioAutoplayTest {
    private val ref = MediaRef("tts:你好")

    @Test
    fun `P1-11 自动播放打开时步骤出现自动播一次`() {
        val audio = FakeAudioPlayer()

        assertTrue(autoplayAudioOnce(enabled = true, audio = audio, ref = ref))

        assertEquals(listOf("tts:你好" to 1f), audio.played)
    }

    @Test
    fun `P1-11 自动播放关闭时步骤出现不播放`() {
        val audio = FakeAudioPlayer()

        assertFalse(autoplayAudioOnce(enabled = false, audio = audio, ref = ref))

        assertTrue(audio.played.isEmpty())
    }

    @Test
    fun `P1-11 步骤没有音频时不播放`() {
        val audio = FakeAudioPlayer()

        assertFalse(autoplayAudioOnce(enabled = true, audio = audio, ref = null))

        assertTrue(audio.played.isEmpty())
    }
}
