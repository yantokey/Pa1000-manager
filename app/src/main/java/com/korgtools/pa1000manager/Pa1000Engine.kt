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
        if (bytes.isEmpty()) return null
        val limit = minOf(bytes.size, maxBytes)
        val ignored = setOf("KORG", "KORF", "STYLE", "STY", "BANK", "PCM", "DK")
        val results = linkedSetOf<String>()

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
}
