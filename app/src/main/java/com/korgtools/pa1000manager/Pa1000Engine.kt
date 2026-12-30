package com.korgtools.pa1000manager

data class ProgramAddress(
    val msb: Int,
    val lsb: Int,
    val pc: Int
)

data class RemapRule(
    val from: ProgramAddress,
    val to: ProgramAddress
)

class Pa1000Engine {
    fun remapBytes(raw: ByteArray, rules: List<RemapRule>): ByteArray {
        val out = raw.copyOf()
        if (out.size < 3 || rules.isEmpty()) return out

        var i = 0
        while (i <= out.size - 3) {
            val msb = out[i].toInt() and 0xFF
            val lsb = out[i + 1].toInt() and 0xFF
            val pc = out[i + 2].toInt() and 0xFF

            val matched = rules.firstOrNull { rule ->
                rule.from.msb == msb && rule.from.lsb == lsb && rule.from.pc == pc
            }
            if (matched != null) {
                out[i] = (matched.to.msb and 0xFF).toByte()
                out[i + 1] = (matched.to.lsb and 0xFF).toByte()
                out[i + 2] = (matched.to.pc and 0xFF).toByte()
                i += 3
            } else {
                i += 1
            }
        }
        return out
    }

    fun extractStyleTitlePreview(bytes: ByteArray, maxBytes: Int = 65536): String? {
        val titles = extractAllStyleTitles(bytes = bytes, maxBytes = maxBytes, maxItems = 3)
        if (titles.isEmpty()) return null
        return titles.joinToString(" | ")
    }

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
}
