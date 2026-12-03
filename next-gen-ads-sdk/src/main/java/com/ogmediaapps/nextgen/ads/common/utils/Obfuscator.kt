package com.ogmediaapps.nextgen.ads.common.utils

internal object Obfuscator {
    private val key = byteArrayOf(0x4A, 0x1F, 0x7E, 0x3D, 0x22, 0x5C, 0x6B, 0x11)

    fun deobfuscate(obfuscated: ByteArray): String {
        val out = ByteArray(obfuscated.size)
        for (i in obfuscated.indices) {
            out[i] = (obfuscated[i].toInt() xor key[i % key.size].toInt()).toByte()
        }
        return String(out, Charsets.UTF_8)
    }
}



