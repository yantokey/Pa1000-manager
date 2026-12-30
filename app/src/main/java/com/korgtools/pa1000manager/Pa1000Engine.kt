    fun extractAllStyleTitles(
        bytes: ByteArray,
        maxBytes: Int = 8_000_000,
        maxItems: Int = 500
    ): List<String> {
        if (bytes.isEmpty()) return emptyList()
        val limit = minOf(bytes.size, maxBytes)
        val ignored = setOf("KORG", "KORF", "STYLE", "STY", "BANK", "PCM", "DK", "PAD", "STS")
        val results = linkedSetOf<String>()

        fun isPrintableByte(b: Int): Boolean = b in 32..126 || b in 160..255

        fun accept(rawToken: String) {
            if (results.size >= maxItems) return
            val token = rawToken.replace(Regex("\\s+"), " ").trim()
            if (token.length in 2..64 &&
                token.any { it.isLetterOrDigit() } &&
                token.uppercase() !in ignored &&
                !token.endsWith(".STY", ignoreCase = true)
            ) {
                results.add(token)
            }
        }

        // 1. Scan ASCII + Latin-1 runs (lebih toleran pada karakter aksen/simbol)
        val textRun = StringBuilder()
        for (i in 0 until limit) {
            val b = bytes[i].toInt() and 0xFF
            if (isPrintableByte(b)) {
                textRun.append(b.toChar())
            } else {
                if (textRun.length >= 2) accept(textRun.toString())
                textRun.setLength(0)
            }
            if (results.size >= maxItems) break
        }
        if (textRun.length >= 2 && results.size < maxItems) accept(textRun.toString())

        // 2. Scan UTF-16LE runs (jika masih ada slot tersisa)
        if (results.size < maxItems) {
            val utf16 = StringBuilder()
            var i = 0
            while (i + 1 < limit && results.size < maxItems) {
                val lo = bytes[i].toInt() and 0xFF
                val hi = bytes[i + 1].toInt() and 0xFF
                if (hi == 0 && isPrintableByte(lo)) {
                    utf16.append(lo.toChar())
                    i += 2
                } else {
                    if (utf16.length >= 2) accept(utf16.toString())
                    utf16.setLength(0)
                    i += 1
                }
            }
            if (utf16.length >= 2 && results.size < maxItems) accept(utf16.toString())
        }

        return results.toList()
    }
