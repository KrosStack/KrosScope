package io.github.krosstack.kscope.analyzer.schema.proto

import io.github.krosstack.kscope.model.SymbolId

/**
 * The messages and enums of all proto files of the workspace by their proto name, for resolving field types.
 */
internal class ProtoTypeIndex private constructor(
    private val types: Map<String, List<OwnedType>>,
    private val file: ProtoFile?,
) {
    constructor(files: List<IndexedProto>) : this(typesOf(files), null)

    fun within(file: ProtoFile, inputs: Set<ProtoFile>): ProtoTypeIndex = ProtoTypeIndex(
        types.mapValues { (_, declared) -> declared.filter { it.owner.file in inputs } },
        file,
    )

    /**
     * Finds the type that [name] stands for in [scope], the package segments followed by the names of the enclosing
     * messages: the innermost scope that has a type of that name wins, as in the proto language.
     */
    fun resolve(name: String, scope: List<String>): ProtoTypeRef? {
        if (name.startsWith('.')) return typeNamed(name.removePrefix("."))
        return (scope.size downTo 0).firstNotNullOfOrNull { size ->
            typeNamed((scope.take(size) + name).joinToString("."))
        }
    }

    private fun typeNamed(protoName: String): ProtoTypeRef? {
        val declared = types[protoName].orEmpty()
        val local = declared.filter { it.owner.file === file }
        val scoped = local.ifEmpty { declared }
        return scoped.singleOrNull()?.ref
    }

    private class OwnedType(val owner: IndexedProto, val ref: ProtoTypeRef)

    private companion object {
        fun typesOf(files: List<IndexedProto>): Map<String, List<OwnedType>> {
            val declared = files.flatMap { indexed ->
                indexed.file.types.flatMap { entriesOf(it, emptyList(), indexed.file, indexed.ids).entries }
                    .map { it.key to OwnedType(indexed, it.value) }
            }
            return declared.groupBy({ it.first }, { it.second })
        }

        fun entriesOf(
            type: ProtoType,
            outer: List<String>,
            file: ProtoFile,
            ids: ProtoIdentities?,
        ): Map<String, ProtoTypeRef> {
            val path = outer + type.name
            val protoName = qualify(file.packageName, path)
            val ref = refOf(type, qualify(file.kotlinPackage, path), ids?.typeId(path))
            val nested = (type as? ProtoMessage)?.nested.orEmpty().flatMap { entriesOf(it, path, file, ids).entries }
            return mapOf(protoName to ref) + nested.associate { it.key to it.value }
        }

        fun refOf(type: ProtoType, kotlinName: String, symbol: SymbolId?): ProtoTypeRef = when (type) {
            is ProtoEnum -> ProtoTypeRef(kotlinName, true, type.constants.firstOrNull()?.name, symbol)
            is ProtoMessage -> ProtoTypeRef(kotlinName, false, null, symbol)
        }

        fun qualify(prefix: String, path: List<String>) =
            (listOf(prefix).filter { it.isNotEmpty() } + path).joinToString(".")
    }
}
