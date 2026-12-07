package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

/** The `include` and `exclude` patterns of a `fileTree(...)`, as written. */
internal class TreePatterns(val include: List<String>, val exclude: List<String>)
