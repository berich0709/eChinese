package com.echinese.engine.step.api

import com.echinese.core.model.play.MediaRef
import com.echinese.engine.step.stem.lookup.LookupTestHost
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * CT-8 ①：图片组件把 host.resolve() 的返回值直接交给 Coil；网络图片要按原地址加载，
 * 不能在这里被改写成演示 / 本地路径（离线缓存由 Coil 磁盘缓存和媒体预取负责）。
 */
class StepHostResolveTest {

    private val host = LookupTestHost(null)

    @Test
    fun 网络图片地址原样返回() {
        val url = "https://14.103.84.225/v1/delivery/packs/pack-a/versions/0.1.0/media/media_06c99b23"
        assertEquals(url, host.resolve(MediaRef(url)))
        assertEquals("https://cdn.test/a.png", host.resolve(MediaRef("https://cdn.test/a.png")))
    }

    @Test
    fun 本地与相对地址原样返回() {
        assertEquals("media/pinyin/ma3.m4a", host.resolve(MediaRef("media/pinyin/ma3.m4a")))
        assertEquals("file:///data/user/0/app/cache/media/a.audio", host.resolve(MediaRef("file:///data/user/0/app/cache/media/a.audio")))
    }
}
