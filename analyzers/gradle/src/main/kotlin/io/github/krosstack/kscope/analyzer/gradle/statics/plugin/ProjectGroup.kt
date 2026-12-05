package io.github.krosstack.kscope.analyzer.gradle.statics.plugin

private const val ROOT_PATH = ":"

/** Where a project lies in its build: the group Gradle gives it follows from the root name and its path. */
internal class ProjectGroup(private val path: String, private val rootName: String?) {
    fun defaultGroup(): String? {
        val parents = path.removePrefix(ROOT_PATH).split(':').filter { it.isNotEmpty() }.dropLast(1)
        return if (path == ROOT_PATH || rootName == null) null else (listOf(rootName) + parents).joinToString(".")
    }
}
