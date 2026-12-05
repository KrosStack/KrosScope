package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration

internal class SearchPlaces(private val declarations: List<ExplorerDeclaration>) {
    fun distinguish(hits: List<SearchHit>): List<SearchHit> {
        val withPackages = refine(hits) { hit, declaration ->
            val namespace = namespace(declaration)
            hit.copy(where = qualify(hit.where.orEmpty(), namespace))
        }
        val withPaths = refine(withPackages, ::withPath)
        val collisions = withPaths.indices.groupBy { position ->
            val hit = withPaths[position]
            listOf(hit.label, hit.what, hit.where)
        }.values.filter { it.size > 1 }.flatten().toSet()
        return withPaths.mapIndexed { position, hit ->
            val declaration = declarations[position]
            val packageName = namespace(declaration).takeIf { hits[position].where == withPackages[position].where }
            if (position in collisions) withKind(hit, declaration, packageName) else hit
        }
    }

    private fun refine(
        hits: List<SearchHit>,
        transform: (SearchHit, ExplorerDeclaration) -> SearchHit,
    ): List<SearchHit> {
        val qualified = hits.mapIndexed { position, hit -> transform(hit, declarations[position]) }
        val groups = hits.indices.groupBy { position ->
            val hit = hits[position]
            listOf(hit.label, hit.what, hit.where)
        }
        val distinguished = groups.values.filter { group ->
            group.size > 1 && group.map { qualified[it].where }.distinct().size > 1
        }.flatten().toSet()
        return hits.mapIndexed { position, hit ->
            if (position in distinguished) qualified[position] else hit
        }
    }

    private fun namespace(declaration: ExplorerDeclaration): String {
        val parsed = declaration.symbol.id.identity() as? ParsedSymbolId.Valid
        return parsed?.identity?.descriptor?.segments.orEmpty().filterIsInstance<DescriptorSegment.Namespace>()
            .joinToString(".") { it.name }.ifEmpty { "default package" }
    }

    private fun withPath(hit: SearchHit, declaration: ExplorerDeclaration): SearchHit {
        val path = declaration.symbol.declaration?.artifact?.path?.value.orEmpty()
        val file = path.substringAfterLast('/')
        val place = hit.where.orEmpty()
        val offset = place.lastIndexOf(file)
        val qualified = if (file.isNotEmpty() && offset >= 0) {
            place.replaceRange(offset, offset + file.length, path)
        } else {
            place
        }
        return hit.copy(where = qualified)
    }

    private fun withKind(hit: SearchHit, declaration: ExplorerDeclaration, packageName: String?): SearchHit {
        val place = hit.where.orEmpty()
        val qualified = packageName?.let { qualify(place, it) } ?: place
        return hit.copy(where = "$qualified, ${declaration.symbol.kind.id}")
    }

    private fun qualify(place: String, namespace: String): String {
        val separator = place.lastIndexOf(", ")
        return if (separator < 0) "$namespace, $place" else place.replaceRange(separator, separator, ", $namespace")
    }
}
