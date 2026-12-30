package com.moekoe.dailyvip.protocol

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.UUID

/**
 * Read-only, account-free network probe. It is skipped unless explicitly
 * enabled, so normal builds do not depend on third-party service availability.
 */
class ProtocolNetworkProbeTest {
    @Test
    fun deviceRegistrationAndQqAuthorizePageAreReachable() {
        assumeTrue(System.getenv("RUN_NETWORK_PROBE") == "1")
        val api = KugouApi()
        val uuid = UUID.randomUUID().toString()
        val device = DeviceInfo(
            dev = KugouCrypto.randomUpperDigits(10),
            uuid = uuid,
            mid = KugouCrypto.calculateMid(uuid),
            webgl = KugouCrypto.generateWebglHash(),
        )
        val registered = api.registerDevice(device)
        assertTrue(registered.dfid.length >= 10)

        val url = api.prepareQqAuthorizeUrl()
        assertTrue(url.startsWith("https://xui.ptlogin2.qq.com/"))
        assertTrue(url.contains("force_qr=0"))
        println("Network probe OK: dfid length=${registered.dfid.length}, QQ url length=${url.length}")
    }
}

