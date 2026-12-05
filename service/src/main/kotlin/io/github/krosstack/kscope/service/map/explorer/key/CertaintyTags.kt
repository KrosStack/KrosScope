package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.diagram.relation.RelationTag

internal object CertaintyTags {
    val entries = listOf(
        ExplorerTag("probable", "the index found a likely relationship, without an exact resolution"),
        ExplorerTag("heuristic", "the index inferred the relationship from a heuristic"),
    )

    fun of(certainty: String?): List<RelationTag> = entries.filter { it.tag == certainty }
        .map { RelationTag(it.tag, it.meaning) }
}
