fun extractStyleTitlePreview(bytes: ByteArray, maxBytes: Int = 65536): String? {
    if (bytes.isEmpty()) return null
    val limit = minOf(bytes.size, maxBytes)
    val ignored = setOf("KORG", "KORF", "STYLE", "STY", "BANK", "PCM", "DK")
    val results = linkedSetOf<String>()

    // 1. Scan ASCII runs
    val ascii = StringBuilder()
    fun flushAscii() {
        val token = ascii.toString().trim()
        ascii.setLength(0)
        if (token.length in 3..32 &&
            token.any { it.isLetter() } &&
            token.uppercase() !in ignored &&
            !token.endsWith(".STY", ignoreCase = true)
        ) {
            results.add(token)
        }
    }
    for (i in 0 until limit) {
        val b = bytes[i].toInt() and 0xFF
        if (b in 32..126) ascii.append(b.toChar()) else flushAscii()
    }
    flushAscii()

    // 2. Scan UTF-16LE runs (sering muncul di struktur internal)
    val utf16 = StringBuilder()
    fun flushUtf16() {
        val token = utf16.toString().trim()
        utf16.setLength(0)
        if (token.length in 3..32 &&
            token.any { it.isLetter() } &&
            token.uppercase() !in ignored
        ) {
            results.add(token)
        }
    }
    var i = 0
    while (i + 1 < limit) {
        val lo = bytes[i].toInt() and 0xFF
        val hi = bytes[i + 1].toInt() and 0xFF
        if (hi == 0 && lo in 32..126) {
            utf16.append(lo.toChar())
            i += 2
        } else {
            flushUtf16()
            i += 1
        }
    }
    flushUtf16()

    if (results.isEmpty()) return null
    return results.take(3).joinToString(" | ")
}
