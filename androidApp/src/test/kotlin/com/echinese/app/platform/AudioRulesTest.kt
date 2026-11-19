package com.echinese.app.platform

import kotlin.test.Test
import kotlin.test.assertEquals

class AudioRulesTest {
    @Test
    fun ttsUrlIsSpeechSource() {
        assertEquals(AudioSource.Tts("你好，欢迎学习中文"), classifyAudioUrl("tts:你好，欢迎学习中文"))
    }

    @Test
    fun blankTtsTextIsMissingFile() {
        assertEquals(AudioSource.MissingFile, classifyAudioUrl("tts:"))
        assertEquals(AudioSource.MissingFile, classifyAudioUrl("tts:   "))
    }

    @Test
    fun httpAndHttpsUrlsAreNetworkSources() {
        assertEquals(AudioSource.Network("https://cdn.echinese.app/a.m4a"), classifyAudioUrl("https://cdn.echinese.app/a.m4a"))
        assertEquals(AudioSource.Network("http://cdn.echinese.app/a.m4a"), classifyAudioUrl("http://cdn.echinese.app/a.m4a"))
        assertEquals(AudioSource.Network("HTTPS://cdn.echinese.app/a.m4a"), classifyAudioUrl("HTTPS://cdn.echinese.app/a.m4a"))
    }

    @Test
    fun relativePathsAreMissingFiles() {
        assertEquals(AudioSource.MissingFile, classifyAudioUrl("media/pinyin/ma3.m4a"))
        assertEquals(AudioSource.MissingFile, classifyAudioUrl("file:///data/user/0/app/cache/a.m4a"))
        assertEquals(AudioSource.MissingFile, classifyAudioUrl(""))
        assertEquals(AudioSource.MissingFile, classifyAudioUrl("   "))
    }

    @Test
    fun speedMappingKeepsNormalAndSlowRates() {
        assertEquals(1f, playbackSpeed(1f))
        // 跟读示范的 0.6 慢速要原样传给 setSpeechRate。
        assertEquals(0.6f, playbackSpeed(0.6f))
    }

    @Test
    fun speedMappingClampsOutOfRangeValues() {
        assertEquals(MIN_PLAYBACK_SPEED, playbackSpeed(0.1f))
        assertEquals(MAX_PLAYBACK_SPEED, playbackSpeed(5f))
        assertEquals(1f, playbackSpeed(0f))
        assertEquals(1f, playbackSpeed(-1f))
        assertEquals(1f, playbackSpeed(Float.NaN))
        assertEquals(1f, playbackSpeed(Float.POSITIVE_INFINITY))
    }

    @Test
    fun amplitudeIsNormalizedToZeroOne() {
        assertEquals(0f, normalizeAmplitude(0))
        assertEquals(0f, normalizeAmplitude(-10))
        assertEquals(1f, normalizeAmplitude(32_767))
        assertEquals(1f, normalizeAmplitude(40_000))
        assertEquals(0.5f, normalizeAmplitude(16_383), 0.001f)
    }
}
