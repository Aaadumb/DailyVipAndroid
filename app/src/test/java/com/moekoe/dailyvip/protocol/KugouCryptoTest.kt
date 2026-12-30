package com.moekoe.dailyvip.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class KugouCryptoTest {
    @Test
    fun md5MatchesReference() {
        assertEquals("900150983cd24fb0d6963f7d28e17f72", KugouCrypto.md5("abc"))
    }

    @Test
    fun aesMatchesReferenceVector() {
        val encrypted = KugouCrypto.aesEncryptHex(
            "{\"hello\":\"世界\"}".toByteArray(StandardCharsets.UTF_8),
            key = "0123456789abcdef0123456789abcdef",
            iv = "fedcba9876543210",
        )
        assertEquals(
            "c65ceba7c302c50d1b21ddbe2c70a3a200ad9bc5602e9b1e2d79d477cb425adb",
            encrypted,
        )
    }

    @Test
    fun generatedKeyEncryptionAndSecuParamsDecryptionMatchReference() {
        val plaintext = "{\"mobile\":\"13800000000\",\"code\":\"123456\"}"
        val payload = KugouCrypto.encryptWithGeneratedKey(plaintext, "abcdefghijklmnop")
        assertEquals("abcdefghijklmnop", payload.key)
        assertEquals(
            "c6dac6892d9b32a77fc2f9ada5c749b14d07be712184619b72c08748b9c83902118f8e64f117c1be68bbcb3b3c42506e",
            payload.hex,
        )
        assertEquals(plaintext, KugouCrypto.decryptSecuParams(payload.hex, payload.key))
    }

    @Test
    fun signatureAlgorithmsMatchReference() {
        val params = mapOf(
            "busi_type" to "concept",
            "appid" to "3116",
            "clientver" to "11440",
            "clienttime" to "1798636800",
            "dfid" to "DFID_TEST_123",
            "mid" to "123456789",
            "token" to "tok_test",
            "userid" to "42",
            "uuid" to "-",
        )
        assertEquals(
            "752506fdd949bb23e8c4eb52b54daea0",
            KugouSigner.signAndroidParams(params),
        )
        assertEquals(
            "f85d9409d872e486e375d54c96a5a6a4",
            KugouSigner.signAndroidParams(params, "{\"x\":1}"),
        )
        assertEquals("3a05b3681984da487257345f9444b816", KugouSigner.signParamsKey(1798636800))
        assertEquals("9df1653bc985beac00a89b5f05057ce0", KugouCrypto.qqAuthorizeSign(1798636800))
    }

    @Test
    fun rawRsaTailPaddingMatchesReferenceVector() {
        assertEquals(
            "8F2F28A0E5BB43E777E70E4283DEC8256520141680490E599A7579E75010CB30" +
                "2343F731E0AA6C473BE0675174B07253EF364DEB5B5F8FDC668575A6874BBFDB" +
                "7067D8CE9FFD7D2AAC1BD00AEAE6D49FA83C1C58A5894B33FA6FE032497B628E" +
                "0BE56E1079C84B07E49FC1161900B0FC8702581BC009253956B747DA17B5985A",
            KugouCrypto.rsaRawEncrypt(
                "{\"clienttime_ms\":1798636800000,\"key\":\"abcdefghijklmnop\"}",
            ).uppercase(),
        )
    }

    @Test
    fun playlistCipherMatchesReferenceAndRoundTrips() {
        assertEquals(
            "{\"busi_vip\":\"test\"}",
            KugouCrypto.playlistAesDecrypt("47nadnPmrzn8Kr8Z887V2JnqKQ3zNjTw6dn23OUlSiE=", "abcdef"),
        )
        val encrypted = KugouCrypto.playlistAesEncrypt("{\"status\":1}")
        assertEquals(6, encrypted.key.length)
        assertEquals("{\"status\":1}", KugouCrypto.playlistAesDecrypt(encrypted.base64, encrypted.key))
    }

    @Test
    fun pkcs1EncryptionProducesExpectedLength() {
        val encrypted = KugouCrypto.rsaPkcs1Encrypt("{\"aes\":\"abcdef\",\"uid\":0,\"token\":\"\"}")
        assertEquals(256, encrypted.length)
        assertTrue(encrypted.all { it in "0123456789abcdef" })
    }
}
