package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

/**
 * A file that a `files(...)` notation names, or the directory of a `fileTree(...)` when [tree]: its [path] as
 * written, relative to the build root when [fromRoot] and to the project otherwise. A tree selects its files with
 * the [include] and [exclude] patterns it was written with.
 */
internal class DeclaredFile(
    val path: String,
    val fromRoot: Boolean,
    val tree: Boolean,
    val include: List<String> = emptyList(),
    val exclude: List<String> = emptyList(),
)
