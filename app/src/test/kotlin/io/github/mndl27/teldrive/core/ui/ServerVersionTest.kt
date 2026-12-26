package io.github.mndl27.teldrive.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ServerVersionTest {
    @Test
    fun stripsSingleLeadingVersionPrefixOnlyWhenFollowedByDigitOrDot() {
        assertEquals("1.8.3", normalizeServerVersion("v1.8.3"))
        assertEquals("1.8.3", normalizeServerVersion("V1.8.3"))
        assertEquals("1.8.3", normalizeServerVersion("1.8.3"))
        assertEquals("version", normalizeServerVersion("version"))
        assertEquals("", normalizeServerVersion(""))
        assertEquals("", normalizeServerVersion("   "))
        assertEquals("1.8.3", normalizeServerVersion("  v1.8.3  "))
        assertEquals("vv1.8.3", normalizeServerVersion("vv1.8.3"))
        assertEquals("v", normalizeServerVersion("v"))
        assertEquals("dev", normalizeServerVersion("dev"))
    }
}
