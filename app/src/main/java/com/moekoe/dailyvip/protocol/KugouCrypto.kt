package com.moekoe.dailyvip.protocol

import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Minimal port of the crypto primitives used by the pinned kugoumusicapi package.
 * This deliberately contains only primitives needed by the login and VIP flow.
 */
object KugouCrypto {
    const val LITE_APP_ID = 3116
    const val LITE_CLIENT_VER = 11440
    const val LITE_SIGN_SALT = "LnT6xpN3khm36zse0QzvmgTZ3waWdRSA"
    const val LITE_T2_KEY = "fd14b35e3f81af3817a20ae7adae7020"
    const val LITE_T2_IV = "17a20ae7adae7020"
    const val LITE_T1_KEY = "5e4ef500e9597fe004bd09a46d8add98"
    const val LITE_T1_IV = "04bd09a46d8add98"
    const val QQ_LITE_APP_ID = "101706348"
    const val QQ_APK_SIG_MD5 = "fe4a24d80fcf253a00676a808f62c2c6"

    private const val DIGITS_UPPER = "1234567890ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LOWER_ALNUM = "0123456789abcdefghijklmnopqrstuvwxyz"
    private val random = SecureRandom()

    private const val LITE_PUBLIC_KEY_PEM =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDECi0Np2UR87scwrvTr72L6oO01rBbbBPriSDFPxr3Z5syug0O24QyQO8bg27+0+4kBzTBTBOZ/WWU0WryL1JSXRTXLgFVxtzIY41Pe7lPOgsfTCn5kZcvKhYKJesKnnJDNr5/abvTGf+rHG3YRwsCHcQ08/q6ifSioBszvb3QiwIDAQAB"

    private val litePublicKey: RSAPublicKey by lazy {
        val der = Base64.getDecoder().decode(LITE_PUBLIC_KEY_PEM)
        KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(der)) as RSAPublicKey
    }

    fun md5(value: String): String = md5(value.toByteArray(StandardCharsets.UTF_8))

    fun md5(value: ByteArray): String {
        val digest = MessageDigest.getInstance("MD5").digest(value)
        return toHex(digest)
    }

    fun toHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (byte in bytes) {
            val value = byte.toInt() and 0xff
            append("0123456789abcdef"[value ushr 4])
            append("0123456789abcdef"[value and 0x0f])
        }
    }

    private fun fromHex(value: String): ByteArray {
        require(value.length % 2 == 0) { "Invalid hex length" }
        return ByteArray(value.length / 2) { index ->
            value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    fun randomFromAlphabet(length: Int, alphabet: String = DIGITS_UPPER): String =
        buildString(length) {
            repeat(length) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }

    fun randomUpperDigits(length: Int): String =
        randomFromAlphabet(length, DIGITS_UPPER)

    fun randomLowerAlnum(length: Int): String =
        randomFromAlphabet(length, LOWER_ALNUM)

    fun calculateMid(uuid: String): String =
        BigInteger(md5(uuid), 16).toString(10)

    fun generateWebglHash(): String =
        BigInteger(64, random).toString(10)

    fun aesEncryptHex(data: ByteArray, key: String, iv: String): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key.toByteArray(StandardCharsets.UTF_8), "AES"),
            IvParameterSpec(iv.toByteArray(StandardCharsets.UTF_8)),
        )
        return toHex(cipher.doFinal(data))
    }

    fun aesDecryptHex(ciphertextHex: String, key: String, iv: String): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key.toByteArray(StandardCharsets.UTF_8), "AES"),
            IvParameterSpec(iv.toByteArray(StandardCharsets.UTF_8)),
        )
        return String(cipher.doFinal(fromHex(ciphertextHex)), StandardCharsets.UTF_8)
    }

    /**
     * Mirrors cryptoAesEncrypt without an explicit key: a 16-char temp key is
     * returned to the caller and only MD5(tempKey) / its last 16 chars are used.
     */
    fun encryptWithGeneratedKey(
        plaintext: String,
        tempKey: String = randomLowerAlnum(16),
    ): EncryptedPayload {
        val digest = md5(tempKey)
        val key = digest.substring(0, 32)
        val iv = key.substring(key.length - 16)
        return EncryptedPayload(
            hex = aesEncryptHex(plaintext.toByteArray(StandardCharsets.UTF_8), key, iv),
            key = tempKey,
        )
    }

    fun decryptSecuParams(ciphertextHex: String, tempKey: String): String {
        val key = md5(tempKey).substring(0, 32)
        return aesDecryptHex(ciphertextHex, key, key.takeLast(16))
    }

    /**
     * Playlist/device-registration AES variant: six random chars form the temp
     * key, MD5(key)[0..16) is the AES key and MD5(key)[16..32) is the IV.
     */
    fun playlistAesEncrypt(plaintext: String): PlaylistCipher {
        val tempKey = randomLowerAlnum(6)
        val digest = md5(tempKey)
        val key = digest.substring(0, 16)
        val iv = digest.substring(16, 32)
        val cipherBytes = aesEncryptHexBytes(
            plaintext.toByteArray(StandardCharsets.UTF_8),
            key,
            iv,
        )
        return PlaylistCipher(
            key = tempKey,
            base64 = Base64.getEncoder().encodeToString(cipherBytes),
        )
    }

    fun playlistAesDecrypt(ciphertextBase64: String, tempKey: String): String {
        val digest = md5(tempKey)
        val key = digest.substring(0, 16)
        val iv = digest.substring(16, 32)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key.toByteArray(StandardCharsets.UTF_8), "AES"),
            IvParameterSpec(iv.toByteArray(StandardCharsets.UTF_8)),
        )
        val clear = cipher.doFinal(Base64.getDecoder().decode(ciphertextBase64))
        return String(clear, StandardCharsets.UTF_8)
    }

    private fun aesEncryptHexBytes(data: ByteArray, key: String, iv: String): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key.toByteArray(StandardCharsets.UTF_8), "AES"),
            IvParameterSpec(iv.toByteArray(StandardCharsets.UTF_8)),
        )
        return cipher.doFinal(data)
    }

    /**
     * Raw RSA used for "pk" in login requests. The reference implementation
     * zero-fills the *tail* of the block before computing message^e mod n
     * (JSON bytes followed by zero bytes), which differs from textbook raw RSA.
     * Matching this byte-for-byte is required for Kugou to decrypt "pk".
     */
    fun rsaRawEncrypt(plaintext: String): String {
        val original = plaintext.toByteArray(StandardCharsets.UTF_8)
        val keyBytes = (litePublicKey.modulus.bitLength() + 7) / 8
        require(original.size <= keyBytes) { "Data length exceeds RSA key size" }
        val padded = if (original.size == keyBytes) {
            original
        } else {
            original + ByteArray(keyBytes - original.size)
        }
        val message = BigInteger(1, padded)
        val encrypted = message.modPow(litePublicKey.publicExponent, litePublicKey.modulus)
        val hexLength = keyBytes * 2
        return encrypted.toString(16).padStart(hexLength, '0')
    }

    /** Standard RSAES-PKCS1-v1_5, used for the "p" field of device registration. */
    fun rsaPkcs1Encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, litePublicKey)
        return toHex(cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8)))
    }

    fun qqAuthorizeSign(timeSeconds: Long): String =
        md5("${QQ_APK_SIG_MD5}_$timeSeconds")
}

data class EncryptedPayload(val hex: String, val key: String)

data class PlaylistCipher(val key: String, val base64: String)
