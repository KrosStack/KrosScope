package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.model.BuildRoot
import io.github.krosstack.kscope.model.Module

internal class ModuleBranches(private val module: Module, private val root: BuildRoot) {
    fun parts(parentId: String): List<Pair<String, String>> {
        val directories = root.directory.value.split('/').filter { it.isNotEmpty() }
        val modules = module.path.split(':').filter { it.isNotEmpty() }
        val repository = root.repository.value
        return directories.mapIndexed { depth, label ->
            "g:$parentId/$repository//${directories.take(depth + 1).joinToString("/")}" to label
        } + modules.mapIndexed { depth, label ->
            "g:$parentId/${root.id.value}:${modules.take(depth + 1).joinToString(":")}" to label
        }
    }
}
