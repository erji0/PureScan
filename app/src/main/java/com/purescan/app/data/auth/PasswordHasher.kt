package com.purescan.app.data.auth

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * 本地密码安全工具：
 * - 新密码采用 16 字节随机盐 + PBKDF2WithHmacSHA256（120,000 次迭代，256 位密钥）
 * - 兼容验证早期单次 SHA-256 哈希，登录成功时可无感升级至 PBKDF2
 */
object PasswordHasher {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val DEFAULT_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val PREFIX = "pbkdf2"

    private val secureRandom = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPassword(password: String, salt: String, iterations: Int = DEFAULT_ITERATIONS): String {
        val derived = derivePbkdf2(password, salt, iterations)
        return "$PREFIX$$iterations$$derived"
    }

    fun verify(password: String, salt: String, storedHash: String): Boolean {
        if (salt.isBlank() || storedHash.isBlank()) return false
        return if (storedHash.startsWith("$PREFIX$")) {
            val parts = storedHash.split("$")
            if (parts.size != 3) return false
            val iterations = parts[1].toIntOrNull() ?: return false
            val expectedHex = parts[2]
            val actualHex = derivePbkdf2(password, salt, iterations)
            MessageDigest.isEqual(
                actualHex.toByteArray(Charsets.UTF_8),
                expectedHex.toByteArray(Charsets.UTF_8)
            )
        } else {
            // 兼容旧版单次 SHA-256 哈希
            val digest = MessageDigest.getInstance("SHA-256")
            val legacyHex = digest.digest("$salt:$password".toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            MessageDigest.isEqual(
                legacyHex.toByteArray(Charsets.UTF_8),
                storedHash.toByteArray(Charsets.UTF_8)
            )
        }
    }

    fun needsUpgrade(storedHash: String): Boolean = !storedHash.startsWith("$PREFIX$")

    private fun derivePbkdf2(password: String, salt: String, iterations: Int): String {
        val spec = PBEKeySpec(password.toCharArray(), salt.toByteArray(Charsets.UTF_8), iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
        } finally {
            spec.clearPassword()
        }
    }
}
