package io.github.krosstack.kscope.diagram

internal fun moduleFacts(vararg paths: String): DiagramFacts = DiagramFacts().apply {
    clear()
    repos.removeLast()
    roots.removeLast()
    paths.forEach { addModule(it) }
}

internal fun allModuleFacts(): DiagramFacts = DiagramFacts().apply { addModule(":unused") }

internal fun groupedFacts(count: Int = 41): DiagramFacts = DiagramFacts().apply {
    clear()
    repeat(count) { position ->
        val repository = if (position < 28) 0 else 1
        val group = if (position < 14 || position >= 28) "core" else "feature"
        addModule(":$group:m${position.toString().padStart(2, '0')}", repository)
    }
    links += listOf(link(0, 1), link(1, 2), link(0, 14), link(1, 15), link(14, 28), link(0, 28))
}

internal fun openedGroupFacts(): DiagramFacts = DiagramFacts().apply {
    clear()
    addModule(":app")
    addModule(":core:a")
    addModule(":core:b")
    addModule(":other", repository = 1)
    links += listOf(link(0, 1), link(1, 3), link(1, 2))
}
