package com.echinese.shell

import com.echinese.core.model.play.MediaRef
import com.echinese.core.platform.fake.FakeAudioPlayer
import com.echinese.core.platform.fake.fakePlatform
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** P1-11 ①：普通速度的播放用设置里的语速；慢速按钮显式传的 0.6 不被覆盖。 */
class AudioRatePlayerTest {
    @Test
    fun `P1-11 默认语速取设置值_慢速保持0点6`() {
        val delegate = FakeAudioPlayer()
        var rate = 0.75f
        val player = RateAudioPlayer(delegate) { rate }

        player.play(MediaRef("tts:你好"))
        player.play(MediaRef("tts:再见"), 1f)
        player.play(MediaRef("tts:慢"), 0.6f)
        rate = 1.25f
        player.play(MediaRef("tts:快"), 1f)
        player.play(MediaRef("tts:快2"))

        assertEquals(
            listOf(
                "tts:你好" to 0.75f,
                "tts:再见" to 0.75f,
                "tts:慢" to 0.6f,
                "tts:快" to 1.25f,
                "tts:快2" to 1.25f,
            ),
            delegate.played,
        )
    }

    @Test
    fun `P1-11 设置里的语速经 AppGraph 传到音频播放`() = runTest {
        val fake = FakeAudioPlayer()
        withGraph(AppGraph(fakePlatform().copy(audio = fake))) { graph ->
            graph.repos.settings.update { it.copy(audioRate = 0.75f) }

            graph.platform.audio.play(MediaRef("tts:你好"))
            graph.platform.audio.play(MediaRef("tts:慢"), 0.6f)

            assertEquals(listOf("tts:你好" to 0.75f, "tts:慢" to 0.6f), fake.played)
        }
    }
}
