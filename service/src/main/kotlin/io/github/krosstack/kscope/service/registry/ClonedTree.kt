package io.github.krosstack.kscope.service.registry

import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.attribute.DosFileAttributeView

internal object ClonedTree {
    fun delete(root: Path) {
        if (Files.notExists(root, NOFOLLOW_LINKS)) return
        try {
            Files.walkFileTree(
                root,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                        if (!attrs.isSymbolicLink && !attrs.isOther) return FileVisitResult.CONTINUE
                        remove(dir)
                        return FileVisitResult.SKIP_SUBTREE
                    }

                    override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                        remove(file)
                        return FileVisitResult.CONTINUE
                    }

                    override fun postVisitDirectory(dir: Path, exc: IOException?): FileVisitResult {
                        if (exc != null) throw exc
                        remove(dir)
                        return FileVisitResult.CONTINUE
                    }
                },
            )
        } catch (failure: IOException) {
            throw IOException("The cloned checkout at $root could not be completely removed.", failure)
        }
    }

    private fun remove(path: Path) {
        try {
            Files.delete(path)
        } catch (_: AccessDeniedException) {
            Files.getFileAttributeView(path, DosFileAttributeView::class.java, NOFOLLOW_LINKS)?.setReadOnly(false)
            Files.delete(path)
        }
    }
}
