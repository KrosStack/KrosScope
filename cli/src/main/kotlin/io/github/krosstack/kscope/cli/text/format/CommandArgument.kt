package io.github.krosstack.kscope.cli.text.format

/** A value written into a command line the user may copy, as the one argument it is. */
internal object CommandArgument {
    private val PLAIN = Regex("[A-Za-z0-9/._:+@%,=-]+")
    private val DOUBLE_QUOTE_SPECIAL = setOf('$', '`', '\\', '"', '!')

    /**
     * [value] as one shell argument: plain when safe, double-quoted for apostrophes without shell expansions,
     * otherwise single-quoted with POSIX apostrophe escaping.
     */
    fun of(value: String): String = when {
        PLAIN.matches(value) -> value
        '\'' in value && value.none { it in DOUBLE_QUOTE_SPECIAL } -> "\"$value\""
        else -> "'" + value.replace("'", "'\\''") + "'"
    }
}
