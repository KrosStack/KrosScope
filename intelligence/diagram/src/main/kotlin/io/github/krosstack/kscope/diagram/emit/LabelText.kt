package io.github.krosstack.kscope.diagram.emit

/** Escapes punctuation and control characters inside Mermaid labels. */
public fun String.mermaidEscape(): String = map { character ->
    when {
        character.isISOControl() -> " "
        character in "\"&<>|#`\\" -> "#${character.code};"
        else -> character.toString()
    }
}.joinToString("")

/** Escapes quotes, backslashes and control characters inside DOT labels. */
public fun String.dotEscape(): String = map { character ->
    when (character) {
        '\\' -> "\\\\"
        '"' -> "\\\""
        '\n' -> "\\n"
        '\r' -> "\\r"
        '\t' -> "\\t"
        else -> if (character.isISOControl()) " " else character.toString()
    }
}.joinToString("")
