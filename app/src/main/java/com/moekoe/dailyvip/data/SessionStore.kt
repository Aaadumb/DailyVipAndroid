package com.moekoe.dailyvip.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.moekoe.dailyvip.protocol.DeviceInfo
import com.moekoe.dailyvip.protocol.KugouCrypto
import com.moekoe.dailyvip.protocol.UserSession
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SessionStore(context: Context) {
    private val appContext = context.applicationContext
    private val sessionPrefs = appContext.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
    private val devicePrefs = appContext.getSharedPreferences(DEVICE_PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun loadSession(): UserSession? {
        val encoded = sessionPrefs.getString(KEY_SESSION, null) ?: return null
        return try {
            val clear = decrypt(encoded)
            val obj = json.parseToJsonElement(clear) as? JsonObject
                ?: throw IllegalStateException("Invalid session payload")
            val token = obj["token"]?.jsonString().orEmpty()
            val userId = obj["userid"]?.jsonString().orEmpty()
            if (token.isBlank() || userId.isBlank()) {
                throw IllegalStateException("Incomplete session")
            }
            UserSession(
                token = token,
                userId = userId,
                nickname = obj["nickname"]?.jsonString().orEmpty(),
                t1 = obj["t1"]?.jsonString().orEmpty(),
                vipType = obj["vip_type"]?.jsonString().orEmpty(),
                vipToken = obj["vip_token"]?.jsonString().orEmpty(),
            )
        } catch (_: Exception) {
            clearSession()
            null
        }
    }

    fun saveSession(session: UserSession) {
        val clear = buildJsonObject {
            put("token", session.token)
            put("userid", session.userId)
            put("nickname", session.nickname)
            put("t1", session.t1)
            put("vip_type", session.vipType)
            put("vip_token", session.vipToken)
        }.toString()
        val encrypted = encrypt(clear)
        val saved = sessionPrefs.edit().putString(KEY_SESSION, encrypted).commit()
        if (!saved) throw IOException("Unable to persist the encrypted session")
    }

    fun clearSession() {
        sessionPrefs.edit().remove(KEY_SESSION).apply()
    }

    fun loadOrCreateDevice(): DeviceInfo {
        val saved = devicePrefs.getString(KEY_DEVICE, null)
        if (saved != null) {
            runCatching { decodeDevice(saved) }.getOrNull()?.let { return it }
        }

        val uuid = UUID.randomUUID().toString()
        val device = DeviceInfo(
            dev = KugouCrypto.randomUpperDigits(10),
            uuid = uuid,
            mid = KugouCrypto.calculateMid(uuid),
            webgl = KugouCrypto.generateWebglHash(),
        )
        saveDevice(device)
        return device
    }

    fun saveDevice(device: DeviceInfo) {
        val value = buildJsonObject {
            put("dev", device.dev)
            put("uuid", device.uuid)
            put("mac", device.mac)
            put("mid", device.mid)
            put("webgl", device.webgl)
            put("dfid", device.dfid)
        }.toString()
        devicePrefs.edit().putString(KEY_DEVICE, value).apply()
    }

    private fun decodeDevice(raw: String): DeviceInfo {
        val obj = json.parseToJsonElement(raw) as JsonObject
        return DeviceInfo(
            dev = obj.getValue("dev").jsonString(),
            uuid = obj.getValue("uuid").jsonString(),
            mac = obj.getValue("mac").jsonString(),
            mid = obj.getValue("mid").jsonString(),
            webgl = obj.getValue("webgl").jsonString(),
            dfid = obj["dfid"]?.jsonString().orEmpty(),
        )
    }

    private fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val parts = encoded.split(':', limit = 2)
        require(parts.size == 2) { "Invalid encrypted payload" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun kotlinx.serialization.json.JsonElement.jsonString(): String =
        (this as? JsonPrimitive)?.contentOrNull.orEmpty()

    companion object {
        private const val SESSION_PREFS = "daily_vip_session"
        private const val DEVICE_PREFS = "daily_vip_device"
        private const val KEY_SESSION = "encrypted_session"
        private const val KEY_DEVICE = "device_json"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "daily_vip_session_aes_gcm"
    }
}
