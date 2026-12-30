fun extractAllStyleTitles(
    bytes: ByteArray,
    maxBytes: Int = 2_000_000,
    maxItems: Int = 200
): List<String> {
    if (bytes.isEmpty()) return emptyList()
    val limit = minOf(bytes.size, maxBytes)
    val ignored = setOf("KORG", "KORF", "STYLE", "STY", "BANK", "PCM", "DK", "PAD", "STS")
    val results = linkedSetOf<String>()

    fun accept(rawToken: String) {
        if (results.size >= maxItems) return
        val token = rawToken.replace(Regex("\\s+"), " ").trim()
        if (token.length in 3..48 &&
            token.any { it.isLetter() } &&
            token.uppercase() !in ignored &&
            !token.endsWith(".STY", ignoreCase = true)
        ) {
            results.add(token)
        }
    }

    // Scan ASCII runs
    val ascii = StringBuilder()
    for (i in 0 until limit) {
        val b = bytes[i].toInt() and 0xFF
        if (b in 32..126) {
            ascii.append(b.toChar())
        } else {
            if (ascii.length >= 3) accept(ascii.toString())
            ascii.setLength(0)
        }
        if (results.size >= maxItems) break
    }
    if (ascii.length >= 3 && results.size < maxItems) accept(ascii.toString())

    // Scan UTF-16LE runs (jika masih kurang)
    if (results.size < maxItems) {
        val utf16 = StringBuilder()
        var i = 0
        while (i + 1 < limit && results.size < maxItems) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt() and 0xFF
            if (hi == 0 && lo in 32..126) {
                utf16.append(lo.toChar())
                i += 2
            } else {
                if (utf16.length >= 3) accept(utf16.toString())
                utf16.setLength(0)
                i += 1
            }
        }
        if (utf16.length >= 3 && results.size < maxItems) accept(utf16.toString())
    }

    return results.toList()
}
