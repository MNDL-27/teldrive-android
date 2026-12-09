package io.github.mndl27.teldrive.core.ui

import io.github.mndl27.teldrive.core.storage.testDispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeEncoderTest {

    @Test
    fun `encodes login url into square matrix`() = runTest {
        val matrix =
            encodeQrMatrix(
                "tg://login?token=abc123",
                testDispatchers(StandardTestDispatcher(testScheduler)),
            )

        assertTrue("expected a positive module count", matrix.size > 0)
        // Every QR version is square; the smallest version 1 is 21 modules per side.
        assertTrue("expected a plausible QR size", matrix.size >= 21)
    }

    @Test
    fun `finder pattern marks the top left corner`() = runTest {
        val matrix =
            encodeQrMatrix(
                "tg://login?token=abc123",
                testDispatchers(StandardTestDispatcher(testScheduler)),
            )

        // The top-left finder pattern always starts with a dark module at (0, 0).
        assertTrue(matrix[0, 0])
    }

    @Test
    fun `different payloads produce different matrices`() = runTest {
        val dispatchers = testDispatchers(StandardTestDispatcher(testScheduler))
        val first = encodeQrMatrix("tg://login?token=aaaa", dispatchers)
        val second = encodeQrMatrix("tg://login?token=bbbb", dispatchers)

        assertTrue("distinct payloads must not collide", grid(first) != grid(second))
    }

    private fun grid(matrix: QrMatrix) =
        (0 until matrix.size).flatMap { y -> (0 until matrix.size).map { x -> matrix[x, y] } }
}
