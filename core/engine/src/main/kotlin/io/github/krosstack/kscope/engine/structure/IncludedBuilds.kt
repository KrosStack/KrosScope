package io.github.krosstack.kscope.engine.structure

import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path

/**
 * The directories that a Gradle settings script names with `includeBuild`, read from the text of the script. Only a
 * call in the code of the script counts: one inside a comment or inside a string literal names nothing.
 */
internal object IncludedBuilds {
    private val call = Regex("""(?<![A-Za-z0-9_$])includeBuild\s*(\()?\s*$""")
    private const val ARGUMENT_ENDS = "),"
    private const val CONTINUATIONS = ".+-*/%?=:<>!&|(["
    private const val MAX_BYTES = 65_536

    /** Paths as the report writes them, relative to [base]; the script is not run. */
    fun declaredIn(settings: Path, base: Path): List<String> {
        val directory = settings.parent
        val nestedComments = settings.fileName.toString().endsWith(".kts")
        val pieces = ScriptText.pieces(text(settings), nestedComments)
        return pieces.indices.filter { isWholeArgument(pieces, it) }.map { pieces[it].text }
            .filter { it.isNotEmpty() }.distinct().sorted()
            .mapNotNull { resolved(directory, it) }.map { Paths.display(base, it) }
    }

    private fun isWholeArgument(pieces: List<ScriptPiece>, index: Int): Boolean {
        val before = pieces.getOrNull(index - 1)
        val match = before?.takeUnless { it.literal }?.let { call.find(it.text) }
        val argument = pieces[index]
        val after = pieces.getOrNull(index + 1)?.text.orEmpty()
        val tail = after.trimStart()
        val terminated = tail.isNotEmpty() && tail.first() in ARGUMENT_ENDS
        val commandEnd = match?.groups?.get(1) == null && commandEnds(after)
        return argument.constant && match != null && (terminated || commandEnd)
    }

    private fun commandEnds(after: String): Boolean {
        val tail = after.trimStart()
        val newline = '\n' in after.takeWhile { it.isWhitespace() }
        return tail.isEmpty() || tail.first() in ";{}" || (newline && tail.first() !in CONTINUATIONS)
    }

    private fun resolved(directory: Path, name: String): Path? = try {
        directory.resolve(name).normalize()
    } catch (_: InvalidPathException) {
        null
    }

    private fun text(file: Path): String = try {
        Files.newInputStream(file).use { String(it.readNBytes(MAX_BYTES), Charsets.UTF_8) }
    } catch (_: IOException) {
        ""
    }
}
