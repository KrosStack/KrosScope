package io.github.krosstack.kscope.analyzer.schema.openapi

import io.github.krosstack.kscope.analyzer.schema.document.DocMapping

/**
 * Follows a reference of an operation to the reusable parameter, request body or response of the same document that
 * it names, in `components` or in the Swagger 2 section of the same kind. A node that is no reference is its own
 * target, and a reference to anything else has none.
 */
internal class OpenApiReferences(private val root: DocMapping) {
    fun parameter(node: DocMapping): DocMapping? = target(node, "parameters", "parameters")

    fun requestBody(node: DocMapping): DocMapping? = target(node, "requestBodies", null)

    fun response(node: DocMapping): DocMapping? = target(node, "responses", "responses")

    private fun target(node: DocMapping, component: String, swaggerSection: String?): DocMapping? {
        val visited = mutableSetOf<String>()
        var current: DocMapping? = node
        while (current != null) {
            val reference = current.text(REFERENCE_KEY) ?: return current
            current = if (visited.add(reference)) {
                lookup(reference, "#/components/$component/", root.mapping("components")?.mapping(component))
                    ?: swaggerSection?.let { lookup(reference, "#/$it/", root.mapping(it)) }
            } else {
                null
            }
        }
        return null
    }

    private fun lookup(reference: String, prefix: String, section: DocMapping?): DocMapping? {
        val name = reference.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)
        return name?.let { section?.mapping(OpenApiPointers.decode(it)) }
    }
}
