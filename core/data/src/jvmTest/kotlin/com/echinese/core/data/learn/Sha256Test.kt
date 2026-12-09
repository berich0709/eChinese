package com.echinese.core.data.learn

import java.security.MessageDigest
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** 纯 Kotlin SHA-256：标准向量 + 与 JVM MessageDigest 对照 + 真实课程包 entry hash。 */
class Sha256Test {

    @Test
    fun 标准测试向量() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", sha256Hex(ByteArray(0)))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256Hex("abc".encodeToByteArray()))
        assertEquals(
            "b94d27b9934d3e08a52e52d7da7dabfac484efe37a5380ee9088f7ace2efcde9",
            sha256Hex("hello world".encodeToByteArray()),
        )
    }

    @Test
    fun 与JVM实现一致() {
        for (size in listOf(1, 3, 55, 56, 57, 63, 64, 65, 1000, 4097)) {
            assertEquals(jvmSha256(ByteArray(size) { (it * 31 + 7).toByte() }), sha256Hex(ByteArray(size) { (it * 31 + 7).toByte() }))
        }
        val text = "课程内容 sha256 校验".encodeToByteArray()
        assertEquals(jvmSha256(text), sha256Hex(text))
    }

    @Test
    fun 真实课程包的entryhash与manifest一致() {
        val entry = LearnSamples.bytes("${LearnSamples.PACK1}-entry.json")
        val manifestHash = (LearnSamples.manifest(LearnSamples.PACK1)["entryHash"] as JsonPrimitive).content
        assertEquals(manifestHash, "sha256:" + sha256Hex(entry))
    }

    private fun jvmSha256(input: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(input)
            .joinToString("") { ((it.toInt() and 0xff) + 0x100).toString(16).substring(1) }
}
