package com.moekoe.dailyvip.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QqCallbackParserTest {
    @Test
    fun parsesFragmentTokens() {
        val tokens = QqCallbackParser.parse(
            "auth://tauth.qq.com/#access_token=abc%2B123&expires_in=7776000&openid=OPEN%2DID",
        )
        assertEquals("abc+123", tokens?.accessToken)
        assertEquals("OPEN-ID", tokens?.openid)
    }

    @Test
    fun parsesQueryTokens() {
        val tokens = QqCallbackParser.parse(
            "https://example.test/callback?openid=abc&access_token=xyz",
        )
        assertEquals("xyz", tokens?.accessToken)
        assertEquals("abc", tokens?.openid)
    }

    @Test
    fun missingTokenIsRejected() {
        assertNull(QqCallbackParser.parse("auth://tauth.qq.com/#openid=only"))
        assertNull(QqCallbackParser.parse("auth://tauth.qq.com/"))
    }

    @Test
    fun onlyTencentHostsAreAllowedInsideTheWebView() {
        assertTrue(QqCallbackParser.isAllowedQqHost("xui.ptlogin2.qq.com"))
        assertTrue(QqCallbackParser.isAllowedQqHost("QQ.COM"))
        assertFalse(QqCallbackParser.isAllowedQqHost("qq.com.evil.example"))
        assertFalse(QqCallbackParser.isAllowedQqHost("evilqq.com"))
        assertFalse(QqCallbackParser.isAllowedQqHost(null))
    }
}

