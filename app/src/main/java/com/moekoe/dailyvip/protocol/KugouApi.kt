package com.moekoe.dailyvip.protocol

import com.moekoe.dailyvip.AppError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * Direct, lite-mode port of only the protocol calls required by this app.
 * No user token or login code is logged.
 */
class KugouApi(
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun registerDevice(device: DeviceInfo): DeviceInfo {
        val payload = buildJsonObject {
            put("availableRamSize", 4_983_533_568L)
            put("availableRomSize", 48_114_719L)
            put("availableSDSize", 48_114_717L)
            put("basebandVer", "")
            put("batteryLevel", 100)
            put("batteryStatus", 3)
            put("brand", "Xiaomi")
            put("buildSerial", "unknown")
            put("device", "marble")
            put("imei", device.uuid)
            put("imsi", "")
            put("manufacturer", "Xiaomi")
            put("uuid", device.uuid)
            put("accelerometer", false)
            put("accelerometerValue", "")
            put("gravity", false)
            put("gravityValue", "")
            put("gyroscope", false)
            put("gyroscopeValue", "")
            put("light", false)
            put("lightValue", "")
            put("magnetic", false)
            put("magneticValue", "")
            put("orientation", false)
            put("orientationValue", "")
            put("pressure", false)
            put("pressureValue", "")
            put("step_counter", false)
            put("step_counterValue", "")
            put("temperature", false)
            put("temperatureValue", "")
        }.toString()

        val encrypted = KugouCrypto.playlistAesEncrypt(payload)
        val p = KugouCrypto.rsaPkcs1Encrypt(
            buildJsonObject {
                put("aes", encrypted.key)
                put("uid", 0)
                put("token", "")
            }.toString(),
        )

        val raw = executeRaw(
            baseUrl = "https://userservice.kugou.com",
            path = "/risk/v3/r_register_dev",
            method = "POST",
            customParams = linkedMapOf("part" to "1", "platid" to "1", "p" to p),
            bodyTextForSign = encrypted.base64,
            bodyBytes = encrypted.base64.toByteArray(StandardCharsets.UTF_8),
            contentType = "application/x-www-form-urlencoded",
            customHeaders = emptyMap(),
            device = device.copy(dfid = "-"),
            session = null,
        )

        val encoded = Base64.getEncoder().encodeToString(raw.body)
        val decodedText = runCatching { KugouCrypto.playlistAesDecrypt(encoded, encrypted.key) }
            .getOrElse { throw KugouApiException(null, raw.httpStatus, "设备登记响应解析失败") }
        val root = parseObject(decodedText)
            ?: throw KugouApiException(null, raw.httpStatus, "设备登记响应解析失败")
        val envelope = envelopeFrom(root, raw.httpStatus, decodedText)
        if (!envelope.isSuccess) {
            throw KugouApiException(envelope.code, raw.httpStatus, AppError.messageForApi(envelope.code, envelope.message, raw.httpStatus))
        }
        val dfid = (envelope.data as? JsonObject)?.get("dfid").asStringOrNull().orEmpty()
        if (dfid.isBlank()) {
            throw KugouApiException(null, raw.httpStatus, "设备登记未返回设备标识")
        }
        return device.copy(dfid = dfid)
    }

    fun sendSmsCode(device: DeviceInfo, mobile: String): ApiEnvelope {
        val body = buildJsonObject {
            put("businessid", 5)
            put("mobile", mobile)
            put("plat", 3)
        }.toString()
        return executeJson(
            baseUrl = "http://login.user.kugou.com",
            path = "/v7/send_mobile_code",
            method = "POST",
            customParams = emptyMap(),
            bodyText = body,
            contentType = "application/json; charset=utf-8",
            customHeaders = emptyMap(),
            device = device,
            session = null,
        )
    }

    fun loginBySms(
        device: DeviceInfo,
        mobile: String,
        code: String,
        selectedUserId: String? = null,
    ): LoginOutcome {
        val dateTime = nowMillis()
        val encrypted = KugouCrypto.encryptWithGeneratedKey(
            buildJsonObject {
                put("mobile", mobile)
                put("code", code)
            }.toString(),
        )
        val maskedMobile = mobile.take(2) + "*****" + mobile.takeLast(1)
        val dfid = device.dfid.ifBlank { KugouCrypto.randomUpperDigits(24) }
        val t2 = KugouCrypto.aesEncryptHex(
            "${device.uuid}|0f607264fc6318a92b9e13c65db7cd3c|${device.mac}|${device.dev}|$dateTime"
                .toByteArray(StandardCharsets.UTF_8),
            KugouCrypto.LITE_T2_KEY,
            KugouCrypto.LITE_T2_IV,
        )
        val t1 = KugouCrypto.aesEncryptHex(
            "|$dateTime".toByteArray(StandardCharsets.UTF_8),
            KugouCrypto.LITE_T1_KEY,
            KugouCrypto.LITE_T1_IV,
        )
        val pk = KugouCrypto.rsaRawEncrypt(
            buildJsonObject {
                put("clienttime_ms", dateTime)
                put("key", encrypted.key)
            }.toString(),
        ).uppercase()

        val body = buildJsonObject {
            put("plat", 1)
            put("support_multi", 1)
            put("t1", t1)
            put("t2", t2)
            put("clienttime_ms", dateTime)
            put("mobile", maskedMobile)
            put("key", KugouSigner.signParamsKey(dateTime))
            put("pk", pk)
            put("params", encrypted.hex)
            if (!selectedUserId.isNullOrBlank()) put("userid", selectedUserId)
            put("dfid", dfid)
            put("dev", device.dev)
            put("gitversion", "5f0b7c4")
        }.toString()

        val envelope = executeJson(
            baseUrl = "https://loginserviceretry.kugou.com",
            path = "/v7/login_by_verifycode",
            method = "POST",
            customParams = emptyMap(),
            bodyText = body,
            contentType = "application/json; charset=utf-8",
            customHeaders = mapOf(
                "support-calm" to "1",
                "User-Agent" to "Android16-1070-11440-130-0-LOGIN-wifi",
            ),
            device = device,
            session = null,
        )
        return parseLoginOutcome(envelope, encrypted.key)
    }

    fun loginByQq(device: DeviceInfo, tokens: QqTokens): LoginOutcome {
        val dateTime = nowMillis()
        val encrypted = KugouCrypto.encryptWithGeneratedKey(
            buildJsonObject { put("access_token", tokens.accessToken) }.toString(),
        )
        val pk = KugouCrypto.rsaRawEncrypt(
            buildJsonObject {
                put("clienttime_ms", dateTime)
                put("key", encrypted.key)
            }.toString(),
        ).uppercase()
        val t2 = KugouCrypto.aesEncryptHex(
            "${device.uuid}|0f607264fc6318a92b9e13c65db7cd3c|${device.mac}|${device.dev}|$dateTime"
                .toByteArray(StandardCharsets.UTF_8),
            KugouCrypto.LITE_T2_KEY,
            KugouCrypto.LITE_T2_IV,
        )
        val t1 = KugouCrypto.aesEncryptHex(
            "|$dateTime".toByteArray(StandardCharsets.UTF_8),
            KugouCrypto.LITE_T1_KEY,
            KugouCrypto.LITE_T1_IV,
        )

        val body = buildJsonObject {
            put("dev", device.dev)
            put("force_login", 1)
            put("partnerid", 1)
            put("clienttime_ms", dateTime)
            put("t1", t1)
            put("t2", t2)
            put("t3", "MCwwLDAsMCwwLDAsMCwwLDA=")
            put("third_appid", KugouCrypto.QQ_LITE_APP_ID)
            put("openid", tokens.openid)
            put("params", encrypted.hex)
            put("pk", pk)
        }.toString()

        val envelope = executeJson(
            baseUrl = "https://gateway.kugou.com",
            path = "/v6/login_by_openplat",
            method = "POST",
            customParams = emptyMap(),
            bodyText = body,
            contentType = "application/json; charset=utf-8",
            customHeaders = mapOf("x-router" to "login.user.kugou.com"),
            device = device,
            session = null,
        )
        return parseLoginOutcome(envelope, encrypted.key)
    }

    fun fetchVip(device: DeviceInfo, session: UserSession): ApiEnvelope =
        executeJson(
            baseUrl = "https://kugouvip.kugou.com",
            path = "/v1/get_union_vip",
            method = "GET",
            customParams = mapOf("busi_type" to "concept"),
            customHeaders = emptyMap(),
            device = device,
            session = session,
        )

    fun claimVip(device: DeviceInfo, session: UserSession, receiveDay: String): ApiEnvelope =
        executeJson(
            baseUrl = "https://gateway.kugou.com",
            path = "/youth/v1/recharge/receive_vip_listen_song",
            method = "POST",
            customParams = linkedMapOf("source_id" to "90139", "receive_day" to receiveDay),
            contentType = "application/x-www-form-urlencoded",
            customHeaders = mapOf("content-type" to "application/x-www-form-urlencoded"),
            device = device,
            session = session,
        )

    fun upgradeVip(device: DeviceInfo, session: UserSession): ApiEnvelope =
        executeJson(
            baseUrl = "https://gateway.kugou.com",
            path = "/youth/v1/listen_song/upgrade_vip_reward",
            method = "POST",
            customParams = linkedMapOf("kugouid" to session.userId, "ad_type" to "1"),
            customHeaders = emptyMap(),
            device = device,
            session = session,
        )

    /**
     * Stop in-flight requests immediately when the user uses "退出程序".
     * This client instance is not reused after the activity is finished.
     */
    fun shutdown() {
        runCatching { client.dispatcher.cancelAll() }
        runCatching { client.connectionPool.evictAll() }
    }

    /**
     * Fetches the QQ Connect mobile login page used by the lite Kugou client.
     * The returned page is loaded in a restricted WebView. A user can sign in
     * there with QQ account/password or the page's own verification flow.
     */
    fun prepareQqAuthorizeUrl(): String {
        val time = nowMillis() / 1000
        val authorizeUrl = "https://openmobile.qq.com/oauth2.0/m_authorize".toHttpUrl()
            .newBuilder()
            .addQueryParameter("cancel_display", "1")
            .addQueryParameter("sdkp", "a")
            .addQueryParameter("display", "mobile")
            .addQueryParameter("format", "json")
            .addQueryParameter("sign", KugouCrypto.qqAuthorizeSign(time))
            .addQueryParameter("sdkv", "3.5.11.lite")
            .addQueryParameter("response_type", "token")
            .addQueryParameter("status_os", "11")
            .addQueryParameter("client_id", KugouCrypto.QQ_LITE_APP_ID)
            .addQueryParameter("switch", "1")
            .addQueryParameter("status_version", "30")
            .addQueryParameter("show_download_ui", "true")
            .addQueryParameter("pf", "openmobile_android")
            .addQueryParameter("scope", "all")
            .addQueryParameter("compat_v", "1")
            .addQueryParameter("status_machine", "MEIZU+18+Pro")
            .addQueryParameter("style", "qr")
            .addQueryParameter("time", time.toString())
            .addQueryParameter("redirect_uri", "auth://tauth.qq.com/")
            .build()

        val request = Request.Builder()
            .url(authorizeUrl)
            .header("User-Agent", QQ_MOBILE_UA)
            .header("Referer", "https://xui.ptlogin2.qq.com/")
            .get()
            .build()

        val html = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw KugouApiException(null, response.code, "无法打开 QQ 授权页")
            }
            response.body?.string().orEmpty()
        }

        val match = Regex("""src\s*=\s*["']([^"']+)["']""").find(html)
            ?: throw KugouApiException(null, null, "QQ 授权页响应异常")
        val xloginUrl = Regex("""\\x([0-9A-Fa-f]{2})""").replace(match.groupValues[1]) { value ->
            value.groupValues[1].toInt(16).toChar().toString()
        }
        if (!xloginUrl.startsWith("https://")) {
            throw KugouApiException(null, null, "QQ 授权页地址异常")
        }
        // The QR-only variant is useful for the upstream scan flow. This app
        // needs the same page's account/password and verification form.
        return xloginUrl.replace("force_qr=1", "force_qr=0")
    }

    private fun parseLoginOutcome(envelope: ApiEnvelope, tempKey: String): LoginOutcome {
        val dataObject = envelope.data as? JsonObject
        val infoList = dataObject?.get("info_list") as? JsonArray
        if (infoList != null && infoList.isNotEmpty()) {
            return LoginOutcome.MultipleAccounts(parseAccounts(infoList))
        }
        if (envelope.code == 34175) {
            return LoginOutcome.Failure(34175, "该手机号绑定多个账号")
        }
        if (!envelope.isSuccess) {
            return LoginOutcome.Failure(
                code = envelope.code,
                message = AppError.messageForApi(envelope.code, envelope.message, envelope.httpStatus),
            )
        }
        if (dataObject == null) {
            return LoginOutcome.Failure(null, "登录响应缺少会话信息")
        }

        val merged = linkedMapOf<String, JsonElement>().apply {
            putAll(dataObject)
        }
        val secu = dataObject["secu_params"].asStringOrNull()?.takeIf { it.isNotBlank() }
        if (secu != null) {
            val clear = runCatching { KugouCrypto.decryptSecuParams(secu, tempKey) }
                .getOrElse { return LoginOutcome.Failure(null, "登录响应解密失败") }
            val parsed = runCatching { Json.parseToJsonElement(clear) }.getOrNull()
            if (parsed is JsonObject) {
                merged.putAll(parsed)
            } else {
                val tokenValue = parsed.asStringOrNull() ?: clear
                merged.put("token", JsonPrimitive(tokenValue))
            }
        }

        val token = merged["token"].asStringOrNull().orEmpty()
        val userId = merged["userid"].asStringOrNull()?.takeIf { it != "0" }.orEmpty()
        if (token.isBlank() || userId.isBlank()) {
            return LoginOutcome.Failure(null, "登录响应缺少会话信息")
        }
        return LoginOutcome.Success(
            UserSession(
                token = token,
                userId = userId,
                nickname = findNickname(JsonObject(merged)).orEmpty(),
                t1 = merged["t1"].asStringOrNull().orEmpty(),
                vipType = merged["vip_type"].asStringOrNull().orEmpty(),
                vipToken = merged["vip_token"].asStringOrNull().orEmpty(),
            ),
        )
    }

    private fun parseAccounts(items: JsonArray): List<AccountChoice> =
        items.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val userId = obj["userid"].asStringOrNull().orEmpty()
            if (userId.isBlank()) return@mapNotNull null
            AccountChoice(
                userId = userId,
                nickname = obj["nickname"].asStringOrNull().orEmpty(),
                avatarUrl = obj["pic"].asStringOrNull()?.takeIf { it.isNotBlank() },
                level = obj["p_grade"].asIntOrNull(),
            )
        }

    private fun executeJson(
        baseUrl: String,
        path: String,
        method: String,
        customParams: Map<String, String> = emptyMap(),
        bodyText: String? = null,
        contentType: String? = null,
        customHeaders: Map<String, String> = emptyMap(),
        device: DeviceInfo,
        session: UserSession?,
    ): ApiEnvelope {
        val raw = executeRaw(
            baseUrl = baseUrl,
            path = path,
            method = method,
            customParams = customParams,
            bodyTextForSign = bodyText.orEmpty(),
            bodyBytes = bodyText?.toByteArray(StandardCharsets.UTF_8),
            contentType = contentType,
            customHeaders = customHeaders,
            device = device,
            session = session,
        )
        val text = raw.body.toString(StandardCharsets.UTF_8)
        val root = parseObject(text)
            ?: throw KugouApiException(null, raw.httpStatus, "服务返回异常，请稍后重试")
        return envelopeFrom(root, raw.httpStatus, text)
    }

    private fun executeRaw(
        baseUrl: String,
        path: String,
        method: String,
        customParams: Map<String, String>,
        bodyTextForSign: String,
        bodyBytes: ByteArray?,
        contentType: String?,
        customHeaders: Map<String, String>,
        device: DeviceInfo,
        session: UserSession?,
    ): RawResponse {
        val clientTimeSeconds = nowMillis() / 1000
        val params = linkedMapOf<String, String>()
        params["dfid"] = device.dfid.ifBlank { "-" }
        params["mid"] = device.mid
        params["uuid"] = "-"
        params["appid"] = KugouCrypto.LITE_APP_ID.toString()
        params["clientver"] = KugouCrypto.LITE_CLIENT_VER.toString()
        params["clienttime"] = clientTimeSeconds.toString()
        if (!session?.token.isNullOrBlank()) params["token"] = session.token
        if (!session?.userId.isNullOrBlank() && session?.userId != "0") {
            params["userid"] = session.userId
        }
        params.putAll(customParams)
        if (!params.containsKey("signature")) {
            params["signature"] = KugouSigner.signAndroidParams(params, bodyTextForSign)
        }

        val url = (baseUrl.trimEnd('/') + path).toHttpUrl().newBuilder()
        params.forEach { (key, value) -> url.addQueryParameter(key, value) }

        val request = Request.Builder().url(url.build())
        val defaultHeaders = linkedMapOf(
            "User-Agent" to DEFAULT_USER_AGENT,
            "dfid" to params.getValue("dfid"),
            "clienttime" to params.getValue("clienttime"),
            "mid" to params.getValue("mid"),
            "kg-rc" to "1",
            "kg-thash" to "5d816a0",
            "kg-rec" to "1",
            "kg-rf" to "B9EDA08A64250DEFFBCADDEE00F8F25F",
        )
        defaultHeaders.putAll(customHeaders)
        defaultHeaders.forEach { (key, value) ->
            if (!key.equals("content-type", ignoreCase = true)) request.header(key, value)
        }

        when (method.uppercase()) {
            "POST" -> {
                val mediaType = (contentType ?: "application/x-www-form-urlencoded").toMediaType()
                request.post((bodyBytes ?: ByteArray(0)).toRequestBody(mediaType))
            }
            "GET" -> request.get()
            else -> throw IllegalArgumentException("Unsupported HTTP method: $method")
        }

        client.newCall(request.build()).execute().use { response ->
            return RawResponse(
                httpStatus = response.code,
                body = response.body?.bytes() ?: ByteArray(0),
            )
        }
    }

    private fun envelopeFrom(root: JsonObject, httpStatus: Int, raw: String): ApiEnvelope {
        val errorCodeElement = root["error_code"] ?: root["errcode"]
        val errorCodeRaw = errorCodeElement.asStringOrNull()
        val code = errorCodeRaw?.toIntOrNull()
        val message = listOf("error_msg", "msg", "errmsg", "message")
            .firstNotNullOfOrNull { key ->
                root[key].asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
            }
        return ApiEnvelope(
            httpStatus = httpStatus,
            status = root["status"].asIntOrNull(),
            code = code,
            errorCodeRaw = errorCodeRaw,
            message = message,
            data = root["data"],
            rawBody = raw,
        )
    }

    private fun parseObject(raw: String): JsonObject? =
        runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()

    private fun findNickname(element: JsonElement?): String? = when (element) {
        is JsonObject -> {
            val direct = listOf("nickname", "nick_name", "nickName")
                .firstNotNullOfOrNull { key ->
                    element[key].asStringOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                }
            direct ?: element.values.asSequence().mapNotNull(::findNickname).firstOrNull()
        }
        is JsonArray -> element.asSequence().mapNotNull(::findNickname).firstOrNull()
        else -> null
    }

    private data class RawResponse(val httpStatus: Int, val body: ByteArray)

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Android15-1070-11083-46-0-DiscoveryDRADProtocol-wifi"
        private const val QQ_MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/120.0.0.0 Mobile Safari/537.36"
    }
}
