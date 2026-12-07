package io.github.krosstack.kscope.service.map.tree

import io.github.krosstack.kscope.model.Artifact

internal class DirectoryTrie(val path: String) {
    val directories = sortedMapOf<String, DirectoryTrie>()
    val files = mutableListOf<Artifact>()

    fun add(artifact: Artifact, skipped: Int) {
        var node = this
        artifact.ref.path.value.split('/').dropLast(1).drop(skipped).forEach { name ->
            val parent = node
            node = parent.directories.getOrPut(name) {
                DirectoryTrie(listOf(parent.path, name).filter { it.isNotEmpty() }.joinToString("/"))
            }
        }
        node.files.add(artifact)
    }
}
