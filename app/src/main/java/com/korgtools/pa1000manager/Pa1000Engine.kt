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
    enum class SoundCategory(val label: String) {
        DK("DK"),
        BASS("Bass"),
        SOUND("Sound")
    }

    data class AutoLinkMove(
        val id: String,
        val category: SoundCategory,
        val from: ProgramAddress,
        val to: ProgramAddress,
        val swapBack: Boolean = false
    ) {
        fun toRules(): List<RemapRule> = buildList {
            add(RemapRule(from = from, to = to))
            if (swapBack) {
                add(RemapRule(from = to, to = from))
            }
        }
    }

    data class StyleBatchReport(
        val relativePath: String,
        val replacedCount: Int,
        val outputBytes: ByteArray
    )

    data class SlotMoveResult(
        val bytes: ByteArray,
        val replacedCount: Int
    )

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

    fun moveSoundSlotInStyle(
        raw: ByteArray,
        fromSlot: ProgramAddress,
        toSlot: ProgramAddress,
        alsoSwapBack: Boolean = false
    ): SlotMoveResult {
        val out = raw.copyOf()
        if (out.size < 3) return SlotMoveResult(out, 0)

        val fMsb = (fromSlot.msb and 0x7F).toByte()
        val fLsb = (fromSlot.lsb and 0x7F).toByte()
        val fPc = (fromSlot.pc and 0x7F).toByte()

        val tMsb = (toSlot.msb and 0x7F).toByte()
        val tLsb = (toSlot.lsb and 0x7F).toByte()
        val tPc = (toSlot.pc and 0x7F).toByte()

        var replaced = 0
        var i = 0
        while (i <= out.size - 3) {
            val b0 = out[i]
            val b1 = out[i + 1]
            val b2 = out[i + 2]

            when {
                b0 == fMsb && b1 == fLsb && b2 == fPc -> {
                    out[i] = tMsb
                    out[i + 1] = tLsb
                    out[i + 2] = tPc
                    replaced++
                    i += 3
                }
                alsoSwapBack && b0 == tMsb && b1 == tLsb && b2 == tPc -> {
                    out[i] = fMsb
                    out[i + 1] = fLsb
                    out[i + 2] = fPc
                    replaced++
                    i += 3
                }
                else -> i += 1
            }
        }
        return SlotMoveResult(out, replaced)
    }

    fun applyAutoLinkToStyle(
        raw: ByteArray,
        moves: List<AutoLinkMove>
    ): StyleBatchReport {
        if (moves.isEmpty() || raw.size < 3) {
            return StyleBatchReport("", 0, raw.copyOf())
        }

        val out = raw.copyOf()
        var totalReplaced = 0

        for (move in moves) {
            val fMsb = (move.from.msb and 0x7F).toByte()
            val fLsb = (move.from.lsb and 0x7F).toByte()
            val fPc = (move.from.pc and 0x7F).toByte()

            val tMsb = (move.to.msb and 0x7F).toByte()
            val tLsb = (move.to.lsb and 0x7F).toByte()
            val tPc = (move.to.pc and 0x7F).toByte()

            if (!move.swapBack) {
                var i = 0
                while (i <= out.size - 3) {
                    if (out[i] == fMsb && out[i + 1] == fLsb && out[i + 2] == fPc) {
                        out[i] = tMsb
                        out[i + 1] = tLsb
                        out[i + 2] = tPc
                        totalReplaced++
                        i += 3
                    } else {
                        i += 1
                    }
                }
            } else {
                val fromHits = mutableListOf<Int>()
                val toHits = mutableListOf<Int>()
                var i = 0
                while (i <= out.size - 3) {
                    if (out[i] == fMsb && out[i + 1] == fLsb && out[i + 2] == fPc) {
                        fromHits.add(i)
                        i += 3
                    } else if (out[i] == tMsb && out[i + 1] == tLsb && out[i + 2] == tPc) {
                        toHits.add(i)
                        i += 3
                    } else {
                        i += 1
                    }
                }
                for (pos in fromHits) {
                    out[pos] = tMsb
                    out[pos + 1] = tLsb
                    out[pos + 2] = tPc
                    totalReplaced++
                }
                for (pos in toHits) {
                    out[pos] = fMsb
                    out[pos + 1] = fLsb
                    out[pos + 2] = fPc
                    totalReplaced++
                }
            }
        }

        return StyleBatchReport(
            relativePath = "",
            replacedCount = totalReplaced,
            outputBytes = out
        )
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
