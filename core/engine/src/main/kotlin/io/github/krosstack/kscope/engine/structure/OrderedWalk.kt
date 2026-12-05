package io.github.krosstack.kscope.engine.structure

import java.io.IOException
import java.nio.file.DirectoryIteratorException
import java.nio.file.FileVisitResult
import java.nio.file.FileVisitor
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

/**
 * Walks a tree like `Files.walkFileTree` without following symbolic links, but visits the entries of every directory
 * in name order, so that a walk that stops early keeps the same entries on every file system. An entry that lies
 * [maxDepth] directories below the root is visited as a file, a directory included.
 */
internal object OrderedWalk {
    fun walk(root: Path, maxDepth: Int, visitor: FileVisitor<Path>) {
        visit(root, 0, maxDepth, visitor)
    }

    private fun visit(path: Path, depth: Int, maxDepth: Int, visitor: FileVisitor<Path>): FileVisitResult {
        val attributes = try {
            Files.readAttributes(path, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (failure: IOException) {
            return visitor.visitFileFailed(path, failure)
        }
        return when {
            !attributes.isDirectory || depth >= maxDepth -> visitor.visitFile(path, attributes)
            else -> visitDirectory(path, attributes, depth, maxDepth, visitor)
        }
    }

    private fun visitDirectory(
        directory: Path,
        attributes: BasicFileAttributes,
        depth: Int,
        maxDepth: Int,
        visitor: FileVisitor<Path>,
    ): FileVisitResult {
        val entered = visitor.preVisitDirectory(directory, attributes)
        return if (entered != FileVisitResult.CONTINUE) {
            if (entered == FileVisitResult.TERMINATE) entered else FileVisitResult.CONTINUE
        } else {
            val children = try {
                childrenOf(directory)
            } catch (failure: IOException) {
                return visitor.postVisitDirectory(directory, failure)
            }
            val terminated = children.any { visit(it, depth + 1, maxDepth, visitor) == FileVisitResult.TERMINATE }
            if (terminated) FileVisitResult.TERMINATE else visitor.postVisitDirectory(directory, null)
        }
    }

    private fun childrenOf(directory: Path): List<Path> = try {
        Files.newDirectoryStream(directory).use { stream -> stream.sortedBy { it.fileName.toString() } }
    } catch (failure: DirectoryIteratorException) {
        throw (failure.cause ?: failure)
    }
}
