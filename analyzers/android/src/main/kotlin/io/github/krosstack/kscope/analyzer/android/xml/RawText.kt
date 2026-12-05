package io.github.krosstack.kscope.analyzer.android.xml

private val entity = Regex("&(#[xX][0-9a-fA-F]+|#[0-9]+|[A-Za-z][A-Za-z0-9]*);")
private const val HEX_RADIX = 16

/** Maps the positions of a decoded attribute value back to the raw text that the file spells it with. */
internal object RawText {
    /** The index in [raw] of the character at [decodedIndex] of [decoded], which is [raw] without its entities. */
    fun indexOf(raw: String, decoded: String, decodedIndex: Int): Int {
        if (raw.length == decoded.length) return decodedIndex
        var decodedCount = 0
        var rawIndex = 0
        while (decodedCount < decodedIndex && rawIndex < raw.length) {
            val match = entity.matchAt(raw, rawIndex)
            val characterLength = if (raw.startsWith("\r\n", rawIndex)) 2 else 1
            decodedCount += match?.let { decodedLength(it.groupValues[1]) } ?: 1
            rawIndex = match?.range?.last?.plus(1) ?: (rawIndex + characterLength)
        }
        return rawIndex
    }

    private fun decodedLength(reference: String): Int {
        if (!reference.startsWith('#')) return 1
        val isHex = reference[1] == 'x' || reference[1] == 'X'
        val codePoint = if (isHex) reference.drop(2).toIntOrNull(HEX_RADIX) else reference.drop(1).toIntOrNull()
        return codePoint?.takeIf { Character.isValidCodePoint(it) }?.let(Character::charCount) ?: 1
    }
}
