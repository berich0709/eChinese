package com.echinese.app.platform

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.echinese.core.platform.api.SecureStore
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * REQ-001：会话凭证的 Android 实现。
 *
 * - 密钥：AndroidKeyStore 里的 AES-256（GCM、不可导出）；第一次写入时生成。
 * - 存储：每个键单独加密，SharedPreferences 里保存 Base64(iv ‖ 密文 + tag)；不写明文。
 * - 失败：系统重置 Keystore、数据损坏等导致解密失败时删掉这一项并返回 null，
 *   上层当作「没有凭证」（会话按未登录 / 过期处理），绝不崩溃。
 *
 * 不依赖第三方库（不加 androidx.security）；不打印任何值。
 */
internal class AndroidSecureStore(context: Context) : SecureStore {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    override fun get(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return try {
            decrypt(stored)
        } catch (_: GeneralSecurityException) {
            prefs.edit().remove(key).apply()
            null
        } catch (_: ProviderException) {
            prefs.edit().remove(key).apply()
            null
        } catch (_: IllegalArgumentException) {
            prefs.edit().remove(key).apply()
            null
        }
    }

    @Synchronized
    override fun put(key: String, value: String) {
        val encrypted = try {
            encrypt(value)
        } catch (_: GeneralSecurityException) {
            // 加密不可用（极少数 ROM 的 Keystore 故障）：不落明文，宁可下次启动重新登录。
            prefs.edit().remove(key).apply()
            return
        } catch (_: ProviderException) {
            prefs.edit().remove(key).apply()
            return
        }
        prefs.edit().putString(key, encrypted).apply()
    }

    @Synchronized
    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val sealed = cipher.doFinal(plain.encodeToByteArray())
        return Base64.encodeToString(iv + sealed, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        if (bytes.size <= IV_BYTES) throw IllegalArgumentException("ciphertext too short")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES),
        )
        return cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "echinese.secure"
        const val KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "echinese.session.key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_BITS = 256
        const val TAG_BITS = 128
        const val IV_BYTES = 12
    }
}
