package io.github.krosstack.kscope.model

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** Makes [link] lead to the directory [target], as a symbolic link or, where those are refused, a junction. */
object DirectoryLinks {
    /** Whether the link was created; a test that needs it assumes the answer is true. */
    fun create(link: Path, target: Path): Boolean = symbolic(link, target) || junction(link, target)

    private fun symbolic(link: Path, target: Path): Boolean = try {
        Files.createSymbolicLink(link, target)
        true
    } catch (_: IOException) {
        false
    } catch (_: UnsupportedOperationException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun junction(link: Path, target: Path): Boolean = try {
        val process = ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), target.toString())
            .redirectErrorStream(true).start()
        process.inputStream.readAllBytes()
        process.waitFor() == 0
    } catch (_: IOException) {
        false
    }
}
