package io.github.mndl27.teldrive.core.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFileNamesTest {

    @Test
    fun sanitizeStripsPathsHostileCharsAndBlankFallback() {
        assertEquals("report.pdf", sanitizeDownloadDisplayName("report.pdf"))
        assertEquals("passwd", sanitizeDownloadDisplayName("../etc/passwd"))
        assertEquals("c.txt", sanitizeDownloadDisplayName("a/b\\c.txt"))
        assertEquals("badname.txt", sanitizeDownloadDisplayName("bad:name*.txt?"))
        assertEquals("ab.txt", sanitizeDownloadDisplayName("a\u0007b.txt"))
        assertEquals("name", sanitizeDownloadDisplayName("name...   "))
        assertEquals("download", sanitizeDownloadDisplayName("   "))
        assertEquals("download", sanitizeDownloadDisplayName(""))
        assertEquals("download", sanitizeDownloadDisplayName(".."))
    }

    @Test
    fun sanitizeCapsLengthPreservingExtension() {
        val long = "a".repeat(250) + ".pdf"
        val sanitized = sanitizeDownloadDisplayName(long)
        assertEquals(200, sanitized.length)
        assertTrue(sanitized.endsWith(".pdf"))
        assertTrue(sanitized.startsWith("aaa"))
    }

    @Test
    fun dedupeAppendsCounterBeforeExtension() {
        assertEquals("a.pdf", dedupeDownloadDisplayName("a.pdf") { false })
        assertEquals("a (1).pdf", dedupeDownloadDisplayName("a.pdf") { it == "a.pdf" })
        assertEquals(
            "a (2).pdf",
            dedupeDownloadDisplayName("a.pdf") { it == "a.pdf" || it == "a (1).pdf" },
        )
        assertEquals("README (1)", dedupeDownloadDisplayName("README") { it == "README" })
        assertEquals(".env (1)", dedupeDownloadDisplayName(".env") { it == ".env" })
    }
}
