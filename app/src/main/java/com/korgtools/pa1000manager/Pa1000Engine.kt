fun extractStyleTitlePreview(bytes: ByteArray, maxBytes: Int = 2048): String? {
    if (bytes.isEmpty()) return null
    val limit = minOf(bytes.size, maxBytes)
    val sb = StringBuilder()
    val candidates = mutableListOf<String>()

    for (i in 0 until limit) {
        val b = bytes[i].toInt() and 0xFF
        if (b in 32..126) {
            sb.append(b.toChar())
        } else {
            if (sb.length >= 4) {
                candidates.add(sb.toString().trim())
            }
            sb.setLength(0)
        }
    }
    if (sb.length >= 4) {
        candidates.add(sb.toString().trim())
    }

    return candidates
        .firstOrNull { token ->
            token.any { it.isLetter() } &&
                !token.startsWith("KORG", ignoreCase = true) &&
                !token.endsWith(".STY", ignoreCase = true)
        }
        ?.take(32)
}
