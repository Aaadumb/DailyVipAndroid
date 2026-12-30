package com.moekoe.dailyvip.protocol

/** Signature algorithms from kugoumusicapi/util/helper.js, fixed to lite mode. */
object KugouSigner {
    fun signAndroidParams(params: Map<String, String>, requestBody: String = ""): String {
        val joined = params.toSortedMap()
            .entries
            .joinToString(separator = "") { (key, value) -> "$key=$value" }
        return KugouCrypto.md5(
            KugouCrypto.LITE_SIGN_SALT + joined + requestBody + KugouCrypto.LITE_SIGN_SALT,
        )
    }

    /** key = MD5(appid + salt + clientver + data), with data = clienttime_ms. */
    fun signParamsKey(clientTimeMs: Long): String =
        KugouCrypto.md5(
            "${KugouCrypto.LITE_APP_ID}${KugouCrypto.LITE_SIGN_SALT}" +
                "${KugouCrypto.LITE_CLIENT_VER}$clientTimeMs",
        )
}

