package io.github.mndl27.teldrive.core.storage

private const val MAX_DISPLAY_NAME_LENGTH = 200
private const val FALLBACK_DISPLAY_NAME = "download"

/**
 * Reduces an untrusted server-supplied name to a safe single display name: strips any directory
 * portion, removes path separators and filesystem-hostile/control characters, trims trailing
 * dots/spaces, falls back to `"download"` when blank, and caps the length at 200 chars while
 * preserving a trailing extension.
 */
fun sanitizeDownloadDisplayName(raw: String): String {
    val baseName = raw.substringAfterLast('/').substringAfterLast('\\')
    val cleaned =
        baseName
            .filterNot { it.isISOControl() || it in "/\\:*?\"<>|" }
            .trim()
            .trimEnd('.', ' ')
            .ifBlank { FALLBACK_DISPLAY_NAME }
    if (cleaned.length <= MAX_DISPLAY_NAME_LENGTH) return cleaned
    val dotIndex = cleaned.lastIndexOf('.')
    val extension = if (dotIndex > 0) cleaned.substring(dotIndex) else ""
    val stemLength = MAX_DISPLAY_NAME_LENGTH - extension.length
    return cleaned.take(stemLength) + extension
}

/**
 * Returns [name] unchanged when free, otherwise inserts `" (n)"` before the extension (`a.pdf` → `a
 * (1).pdf`), incrementing until [exists] reports a free name. Dotfiles such as `.env` are treated
 * as extension-less (counter goes at the end).
 */
fun dedupeDownloadDisplayName(name: String, exists: (String) -> Boolean): String {
    if (!exists(name)) return name
    val dotIndex = name.lastIndexOf('.')
    val stem = if (dotIndex > 0) name.substring(0, dotIndex) else name
    val extension = if (dotIndex > 0) name.substring(dotIndex) else ""
    var counter = 1
    var candidate = "$stem ($counter)$extension"
    while (exists(candidate)) {
        counter++
        candidate = "$stem ($counter)$extension"
    }
    return candidate
}
