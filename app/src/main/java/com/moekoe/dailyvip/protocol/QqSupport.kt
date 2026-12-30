package com.moekoe.dailyvip.protocol

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object QqCallbackParser {
    fun parse(url: String): QqTokens? {
        val beforeFragment = url.substringBefore('#')
        val query = beforeFragment.substringAfter('?', missingDelimiterValue = "")
        val fragment = url.substringAfter('#', missingDelimiterValue = "")
        val merged = linkedMapOf<String, String>()

        for (part in listOf(fragment, query)) {
            if (part.isBlank()) continue
            part.split('&').forEach { pair ->
                val key = pair.substringBefore('=', missingDelimiterValue = "")
                if (key.isBlank()) return@forEach
                val value = pair.substringAfter('=', missingDelimiterValue = "")
                merged.putIfAbsent(key, decode(value))
            }
        }

        val openid = merged["openid"]?.takeIf { it.isNotBlank() } ?: return null
        val accessToken = merged["access_token"]?.takeIf { it.isNotBlank() } ?: return null
        return QqTokens(openid = openid, accessToken = accessToken)
    }

    fun isAllowedQqHost(host: String?): Boolean {
        val normalized = host?.lowercase() ?: return false
        return normalized == "qq.com" || normalized.endsWith(".qq.com")
    }

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.toString()) }
            .getOrDefault(value)
}

