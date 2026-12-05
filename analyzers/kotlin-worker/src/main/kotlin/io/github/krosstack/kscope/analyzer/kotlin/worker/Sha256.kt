package io.github.krosstack.kscope.analyzer.kotlin.worker

import java.security.MessageDigest
import java.util.HexFormat

internal object Sha256 {
    fun hex(bytes: ByteArray): String = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))
}
