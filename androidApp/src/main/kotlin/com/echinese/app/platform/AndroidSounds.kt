package com.echinese.app.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.echinese.app.R
import com.echinese.core.platform.api.Sfx
import com.echinese.core.platform.api.SoundEffects
import java.util.concurrent.ConcurrentHashMap

/**
 * 界面音效（体感规范第 3 节）：SoundPool 在构造时预加载五个 wav，[play] 只做一次 [SoundPool.play]，延迟低。
 *
 * - 用 USAGE_ASSISTANCE_SONIFICATION 的独立音频流，不打断课程音频（[AndroidAudioPlayer]）；
 * - 首次解码完成前的播放请求直接忽略（SoundPool 未加载时播放是静音的），不会抛异常；
 * - 进程内只有一个实例（P0-1，由 EchineseApp 创建）；[release] 只在进程结束 / 测试时调用。
 */
class AndroidSounds(context: Context) : SoundEffects {
    private val appContext = context.applicationContext
    private val pool = SoundPool.Builder()
        .setMaxStreams(MAX_STREAMS)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()
    private val loadedSamples = ConcurrentHashMap.newKeySet<Int>()
    private val samples = HashMap<Sfx, Int>(SFX_RESOURCES.size)
    @Volatile
    private var released = false

    init {
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == LOAD_OK) loadedSamples += sampleId
        }
        SFX_RESOURCES.forEach { (effect, resource) ->
            samples[effect] = pool.load(appContext, resource, LOAD_PRIORITY)
        }
    }

    override fun play(effect: Sfx) {
        if (released) return
        val sample = samples[effect] ?: return
        if (sample !in loadedSamples) return
        pool.play(sample, VOLUME, VOLUME, PLAY_PRIORITY, NO_LOOP, NORMAL_RATE)
    }

    /** 释放 SoundPool；Activity 销毁时调用，之后 [play] 静默。 */
    fun release() {
        if (released) return
        released = true
        runCatching { pool.release() }
        loadedSamples.clear()
    }

    private companion object {
        const val MAX_STREAMS = 2
        const val LOAD_PRIORITY = 1
        const val PLAY_PRIORITY = 1
        const val NO_LOOP = 0
        const val NORMAL_RATE = 1f
        const val VOLUME = 1f
        const val LOAD_OK = 0

        /** 五种音效 → `res/raw/sfx_*.wav`（tools/sfx/gen_sfx.py 生成，合计约 32KB）。 */
        val SFX_RESOURCES: Map<Sfx, Int> = mapOf(
            Sfx.Tap to R.raw.sfx_tap,
            Sfx.Correct to R.raw.sfx_correct,
            Sfx.Wrong to R.raw.sfx_wrong,
            Sfx.Combo to R.raw.sfx_combo,
            Sfx.Complete to R.raw.sfx_complete,
        )
    }
}
