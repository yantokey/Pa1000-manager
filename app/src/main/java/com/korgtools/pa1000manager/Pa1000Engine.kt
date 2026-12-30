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
}
