package io.github.krosstack.kscope.analyzer.schema.openapi

import io.github.krosstack.kscope.analyzer.schema.document.DocMapping
import io.github.krosstack.kscope.analyzer.schema.document.DocNode
import io.github.krosstack.kscope.analyzer.schema.document.DocScalar
import io.github.krosstack.kscope.analyzer.schema.document.DocSequence

internal const val REFERENCE_KEY = "\$ref"
private const val ARRAY = "array"
private const val NULL = "null"
private val schemaReferences = listOf("#/components/schemas/", "#/definitions/")
private val scalarTypes = setOf("string", "integer", "number", "boolean")

/** Reads the type of a schema node. A reference counts only when it names a schema of the same document. */
internal object OpenApiTypeReader {
    fun typeOf(node: DocNode?): OpenApiType {
        val schema = node as? DocMapping
        val reference = schema?.text(REFERENCE_KEY)?.let(::schemaNameOf)
        val declared = schema?.let(::declaredTypes).orEmpty()
        val type = declared.singleOrNull { it != NULL }
        val isNullable = isNullable(schema)
        return when {
            schema == null -> OpenApiType.Unknown
            reference != null -> OpenApiType.Reference(reference)
            type == ARRAY -> OpenApiType.ListOf(typeOf(schema.entry("items")?.value), isNullable)
            type != null && type in scalarTypes -> OpenApiType.Scalar(type, schema.text("format"), isNullable)
            else -> OpenApiType.Unknown
        }
    }

    fun isNullable(node: DocNode?): Boolean = (node as? DocMapping)?.let { schema ->
        schema.text("nullable") == "true" || NULL in declaredTypes(schema)
    } == true

    private fun declaredTypes(schema: DocMapping): List<String> = when (val node = schema.entry("type")?.value) {
        is DocScalar -> listOf(node.text)
        is DocSequence -> node.items.mapNotNull { (it as? DocScalar)?.text }
        else -> emptyList()
    }

    private fun schemaNameOf(reference: String): String? = schemaReferences.firstOrNull { reference.startsWith(it) }
        ?.let { OpenApiPointers.decode(reference.removePrefix(it)) }
        ?.takeIf { it.isNotEmpty() }
}
