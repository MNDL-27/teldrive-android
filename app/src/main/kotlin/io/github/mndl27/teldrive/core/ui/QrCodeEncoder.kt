package io.github.mndl27.teldrive.core.ui

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.github.mndl27.teldrive.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.withContext

/** Boolean module grid of a QR code, `true` meaning a dark module. */
internal class QrMatrix(val size: Int, private val modules: BooleanArray) {

    init {
        require(size > 0) { "size must be positive" }
        require(modules.size == size * size) { "modules must hold size * size entries" }
    }

    operator fun get(x: Int, y: Int): Boolean = modules[y * size + x]
}

/**
 * Encodes a `tg://login?token=...` string into a [QrMatrix].
 *
 * The matrix is rendered as one `androidx.compose.foundation.Canvas` box per dark module on a
 * `#FFFFFF` surface, so the encoder stays pure Kotlin and unit-testable without `android.graphics`.
 * The renderer adds the quiet zone so each module can align to whole pixels.
 */
internal suspend fun encodeQrMatrix(
    content: String,
    dispatchers: DispatcherProvider,
): QrMatrix = withContext(dispatchers.default) { buildQrMatrix(content) }

internal fun buildQrMatrix(content: String): QrMatrix {
    val hints =
        mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0,
        )
    val bits = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
    val width = bits.width
    val modules = BooleanArray(width * bits.height) { index -> bits[index % width, index / width] }
    return QrMatrix(width, modules)
}
