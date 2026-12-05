package io.github.krosstack.kscope.analyzer.jni.libraries

private const val ESCAPED_CRLF = "\\\r\n"
private val escapes = Regex("\\\\(\r?\n|[^A-Za-z0-9;])")
private val invocationStart = Regex("[A-Za-z_][A-Za-z0-9_]*\\s*\\(")

/**
 * Reads the command calls of CMake text, which stand one after another, so that a call inside a quoted argument of
 * another is not one.
 */
internal class CMakeCommands(text: String) {
    private val code = CMakeComments.blank(text)

    fun calls(command: String): List<CMakeCall> = invocations().filter { it.name.equals(command, ignoreCase = true) }

    private fun invocations(): List<CMakeCall> {
        val calls = mutableListOf<CMakeCall>()
        var index = 0
        while (index < code.length) {
            val match = invocationStart.matchAt(code, index)
            if (match == null) {
                index++
            } else {
                val call = callOf(index, match.value.substringBefore('(').trimEnd(), match.range.last + 1)
                calls += call
                index = call.end
            }
        }
        return calls
    }

    private fun callOf(start: Int, name: String, afterOpening: Int): CMakeCall {
        val arguments = mutableListOf<CMakeArgument>()
        var depth = 0
        var index = afterOpening
        while (index < code.length && !(code[index] == ')' && depth == 0)) {
            when {
                code[index].isWhitespace() -> index++

                code[index] == '(' || code[index] == ')' -> {
                    depth += if (code[index] == '(') 1 else -1
                    index++
                }

                else -> {
                    val argument = argumentAt(index)
                    arguments += argument
                    index = argument.end
                }
            }
        }
        return CMakeCall(name, start, minOf(index + 1, code.length), arguments)
    }

    private fun argumentAt(start: Int): CMakeArgument {
        val bracketOpener = CMakeComments.bracketOpenerLength(code, start)
        return when {
            bracketOpener > 0 -> bracketArgument(start, bracketOpener)
            code[start] == '"' -> quotedArgument(start)
            else -> plainArgument(start)
        }
    }

    private fun bracketArgument(start: Int, openerLength: Int): CMakeArgument {
        val end = CMakeComments.afterBracket(code, start, openerLength)
        val body = code.substring(start + openerLength, end).removeSuffix(CMakeComments.bracketCloser(openerLength))
        val value = if (body.startsWith("\r\n")) body.drop(2) else body.removePrefix("\n")
        return CMakeArgument(value, start, end)
    }

    private fun plainArgument(start: Int): CMakeArgument {
        var end = start
        while (end < code.length && !isArgumentEnd(code[end])) end += escapedLength(end)
        end = minOf(end, code.length)
        return CMakeArgument(unescaped(code.substring(start, end)), start, end)
    }

    private fun quotedArgument(start: Int): CMakeArgument {
        var close = start + 1
        while (close < code.length && code[close] != '"') close += escapedLength(close)
        close = minOf(close, code.length)
        return CMakeArgument(unescapedQuoted(code.substring(start + 1, close)), start, minOf(close + 1, code.length))
    }

    private fun unescaped(text: String): String = escapes.replace(text) { it.groupValues[1] }

    private fun unescapedQuoted(text: String): String = escapes.replace(text) {
        if (it.groupValues[1].endsWith('\n')) "" else it.groupValues[1]
    }

    private fun escapedLength(index: Int): Int = when {
        code.startsWith(ESCAPED_CRLF, index) -> ESCAPED_CRLF.length
        code[index] == '\\' -> 2
        else -> 1
    }

    private fun isArgumentEnd(character: Char) =
        character.isWhitespace() || character == '(' || character == ')' || character == '"'
}
