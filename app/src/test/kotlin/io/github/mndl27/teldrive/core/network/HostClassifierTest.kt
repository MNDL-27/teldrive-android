package io.github.mndl27.teldrive.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostClassifierTest {
    @Test
    fun onlyConfiguredNetworkRangesAndHostnamesUseLocalPolicy() {
        val local =
            listOf(
                "localhost",
                "nas",
                "drive.local",
                "drive.lan",
                "drive.home.arpa",
                "drive.internal",
                "10.0.0.0",
                "127.230.0.5",
                "172.16.0.0",
                "172.31.255.255",
                "192.168.1.1",
                "100.64.0.0",
                "100.127.255.255",
                "::1",
                "fe80::1",
                "febf::1",
                "[fc00::1]",
                "fd99::1",
            )
        val remote =
            listOf(
                "172.15.255.255",
                "172.32.0.0",
                "100.63.255.255",
                "100.128.0.0",
                "192.169.1.1",
                "host.example.ts.net",
                "example.com",
                "8.8.8.8",
                "2001:db8::1",
                "fec0::1",
                "not:an:address",
                "2130706433",
                "192.168.1.999",
                "010.0.0.1",
                "0x08080808",
            )
        local.forEach { assertTrue(it, HostClassifier.isLocalHost(it)) }
        remote.forEach { assertFalse(it, HostClassifier.isLocalHost(it)) }
    }
}
