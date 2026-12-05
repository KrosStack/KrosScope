package io.github.krosstack.kscope.detekt

private const val DECIMAL_RADIX = 10
private const val HEX_RADIX = 16

private val integerRanges = mapOf(
    "Byte" to Byte.MIN_VALUE.toLong().toBigInteger()..Byte.MAX_VALUE.toLong().toBigInteger(),
    "Short" to Short.MIN_VALUE.toLong().toBigInteger()..Short.MAX_VALUE.toLong().toBigInteger(),
    "Int" to Int.MIN_VALUE.toBigInteger()..Int.MAX_VALUE.toBigInteger(),
    "Long" to Long.MIN_VALUE.toBigInteger()..Long.MAX_VALUE.toBigInteger(),
    "UByte" to UByte.MIN_VALUE.toLong().toBigInteger()..UByte.MAX_VALUE.toLong().toBigInteger(),
    "UShort" to UShort.MIN_VALUE.toLong().toBigInteger()..UShort.MAX_VALUE.toLong().toBigInteger(),
    "UInt" to UInt.MIN_VALUE.toLong().toBigInteger()..UInt.MAX_VALUE.toLong().toBigInteger(),
    "ULong" to ULong.MIN_VALUE.toString().toBigInteger()..ULong.MAX_VALUE.toString().toBigInteger(),
)

internal fun integerApplicability(text: String, declared: String?): ArgumentApplicability {
    val literal = text.replace("_", "").lowercase()
    val suffix = literal.takeLastWhile { it == 'u' || it == 'l' }
    val digits = literal.dropLast(suffix.length)
    val radix = integerRadix(digits)
    val numberText = if (radix == DECIMAL_RADIX) digits else digits.drop(2)
    val number = numberText.toBigIntegerOrNull(radix)
    val range = integerRanges[declared]
    return when {
        number == null -> ArgumentApplicability.Unknown
        range == null -> ArgumentApplicability.Rejects
        ('u' in suffix) != declared.orEmpty().startsWith("U") -> ArgumentApplicability.Rejects
        'l' in suffix && declared != if ('u' in suffix) "ULong" else "Long" -> ArgumentApplicability.Rejects
        else -> acceptance(number in range)
    }
}

private fun integerRadix(digits: String): Int = when {
    digits.startsWith("0x") -> HEX_RADIX
    digits.startsWith("0b") -> 2
    else -> DECIMAL_RADIX
}
