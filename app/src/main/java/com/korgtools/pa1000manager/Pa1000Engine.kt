package com.korgtools.pa1000manager

import java.io.File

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

    fun remapBytes(
        data: ByteArray,
        rules: List<RemapRule>
    ): ByteArray {
        val output = data.copyOf()
        if (output.size < 3 || rules.isEmpty()) return output

        val ruleMap = rules.associateBy { it.from }
        var i = 0
        while (i <= output.size - 3) {
            val current = ProgramAddress(
                msb = output[i].toInt() and 0xFF,
                lsb = output[i + 1].toInt() and 0xFF,
                pc = output[i + 2].toInt() and 0xFF
            )
            val target = ruleMap[current]
            if (target != null) {
                output[i] = target.to.msb.toByte()
                output[i + 1] = target.to.lsb.toByte()
                output[i + 2] = target.to.pc.toByte()
                i += 3
            } else {
                i += 1
            }
        }
        return output
    }

    fun remapFile(
        inputFile: File,
        outputFile: File,
        rules: List<RemapRule>
    ): Int {
        val raw = inputFile.readBytes()
        val remapped = remapBytes(raw, rules)
        outputFile.parentFile?.mkdirs()
        outputFile.writeBytes(remapped)

        var changes = 0
        for (idx in raw.indices) {
            if (raw[idx] != remapped[idx]) changes++
        }
        return changes
    }
}
