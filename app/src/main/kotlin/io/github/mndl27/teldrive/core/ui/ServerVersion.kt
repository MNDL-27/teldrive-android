package io.github.mndl27.teldrive.core.ui

/**
 * Normalizes a server-reported version for display behind a literal `v` prefix.
 *
 * Trims surrounding whitespace and strips a single leading `v`/`V` only when followed by a digit
 * or dot, so `v1.8.3` and `V1.8.3` both become `1.8.3` while other strings stay intact.
 */
internal fun normalizeServerVersion(version: String): String {
    val trimmed = version.trim()
    val hasVersionPrefix =
        trimmed.length > 1 &&
            (trimmed[0] == 'v' || trimmed[0] == 'V') &&
            (trimmed[1].isDigit() || trimmed[1] == '.')
    return if (hasVersionPrefix) trimmed.substring(1) else trimmed
}
