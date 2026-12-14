package com.echinese.core.data.learn

/*
 * SHA-256（FIPS 180-4）纯 Kotlin 实现。
 *
 * 课程包的制品完整性校验要求 sha256(bytes) == manifest.artifacts[role].hash（docs/sop/24 第 2 节）；
 * commonMain 里没有 java.security / 加密依赖（不加依赖、不在 commonMain 用平台 API），
 * 所以在这里实现一份只用于内容校验的小工具（约 80 行，输入是几十 KB 的课程 JSON）。
 */
internal fun sha256Hex(bytes: ByteArray): String =
    sha256(bytes).joinToString("") { byte -> ((byte.toInt() and 0xff) + 0x100).toString(16).substring(1) }

private fun sha256(input: ByteArray): ByteArray {
    val bitLength = input.size.toLong() * 8
    var paddedSize = input.size + 1 + 8
    while (paddedSize % BLOCK_SIZE != 0) paddedSize++
    val padded = ByteArray(paddedSize)
    input.copyInto(padded)
    padded[input.size] = 0x80.toByte()
    for (i in 0 until 8) {
        padded[padded.size - 1 - i] = ((bitLength ushr (8 * i)) and 0xff).toByte()
    }

    val hash = INITIAL_HASH.copyOf()
    val schedule = IntArray(64)
    var offset = 0
    while (offset < padded.size) {
        for (i in 0 until 16) {
            val index = offset + i * 4
            schedule[i] = ((padded[index].toInt() and 0xff) shl 24) or
                ((padded[index + 1].toInt() and 0xff) shl 16) or
                ((padded[index + 2].toInt() and 0xff) shl 8) or
                (padded[index + 3].toInt() and 0xff)
        }
        for (i in 16 until 64) {
            val s0 = schedule[i - 15].rotateRight(7) xor schedule[i - 15].rotateRight(18) xor (schedule[i - 15] ushr 3)
            val s1 = schedule[i - 2].rotateRight(17) xor schedule[i - 2].rotateRight(19) xor (schedule[i - 2] ushr 10)
            schedule[i] = schedule[i - 16] + s0 + schedule[i - 7] + s1
        }

        var a = hash[0]
        var b = hash[1]
        var c = hash[2]
        var d = hash[3]
        var e = hash[4]
        var f = hash[5]
        var g = hash[6]
        var h = hash[7]
        for (i in 0 until 64) {
            val sigma1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
            val choose = (e and f) xor (e.inv() and g)
            val temp1 = h + sigma1 + choose + K[i] + schedule[i]
            val sigma0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
            val majority = (a and b) xor (a and c) xor (b and c)
            val temp2 = sigma0 + majority
            h = g
            g = f
            f = e
            e = d + temp1
            d = c
            c = b
            b = a
            a = temp1 + temp2
        }
        hash[0] += a
        hash[1] += b
        hash[2] += c
        hash[3] += d
        hash[4] += e
        hash[5] += f
        hash[6] += g
        hash[7] += h
        offset += BLOCK_SIZE
    }

    val result = ByteArray(32)
    for (i in 0 until 8) {
        val word = hash[i]
        result[i * 4] = (word ushr 24).toByte()
        result[i * 4 + 1] = (word ushr 16).toByte()
        result[i * 4 + 2] = (word ushr 8).toByte()
        result[i * 4 + 3] = word.toByte()
    }
    return result
}

private fun Int.rotateRight(bits: Int): Int = (this ushr bits) or (this shl (32 - bits))

private const val BLOCK_SIZE = 64

private val INITIAL_HASH = intArrayOf(
    0x6a09e667,
    0xbb67ae85.toInt(),
    0x3c6ef372,
    0xa54ff53a.toInt(),
    0x510e527f,
    0x9b05688c.toInt(),
    0x1f83d9ab,
    0x5be0cd19,
)

private val K = intArrayOf(
    0x428a2f98, 0x71374491, 0xb5c0fbcf.toInt(), 0xe9b5dba5.toInt(), 0x3956c25b, 0x59f111f1, 0x923f82a4.toInt(), 0xab1c5ed5.toInt(),
    0xd807aa98.toInt(), 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe.toInt(), 0x9bdc06a7.toInt(), 0xc19bf174.toInt(),
    0xe49b69c1.toInt(), 0xefbe4786.toInt(), 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
    0x983e5152.toInt(), 0xa831c66d.toInt(), 0xb00327c8.toInt(), 0xbf597fc7.toInt(), 0xc6e00bf3.toInt(), 0xd5a79147.toInt(), 0x06ca6351, 0x14292967,
    0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e.toInt(), 0x92722c85.toInt(),
    0xa2bfe8a1.toInt(), 0xa81a664b.toInt(), 0xc24b8b70.toInt(), 0xc76c51a3.toInt(), 0xd192e819.toInt(), 0xd6990624.toInt(), 0xf40e3585.toInt(), 0x106aa070,
    0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
    0x748f82ee, 0x78a5636f, 0x84c87814.toInt(), 0x8cc70208.toInt(), 0x90befffa.toInt(), 0xa4506ceb.toInt(), 0xbef9a3f7.toInt(), 0xc67178f2.toInt(),
)
