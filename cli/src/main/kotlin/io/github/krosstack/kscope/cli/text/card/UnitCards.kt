package io.github.krosstack.kscope.cli.text.card

import io.github.krosstack.kscope.cli.text.ImpactText
import io.github.krosstack.kscope.cli.text.format.Format
import io.github.krosstack.kscope.cli.text.format.NodeLabels
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.WorkspaceLocations

/** Builds a [UnitCard] from the neighbourhood, the impact and the alternatives of one node. */
internal object UnitCards {
    const val FILE_KIND = "file"
    private const val SIGNATURE_WIDTH = 100
    private const val DECLARED_SHOWN = 5
    private val ORDER = listOf(
        RelationKind.EXTENDS, RelationKind.IMPLEMENTS, RelationKind.OVERRIDES, RelationKind.ACTUALIZES,
        RelationKind.TYPE_USES, RelationKind.CALLS, RelationKind.REFERENCES, RelationKind.IMPORTS,
        RelationKind.BINDS, RelationKind.GENERATES, RelationKind.DEPENDS_ON, RelationKind.TESTS,
    )

    fun of(facts: UnitFacts): UnitCard {
        val neighbourhood = facts.neighbourhood
        val symbol = neighbourhood.symbol
        val placed = symbol ?: neighbourhood.declared.firstOrNull()
        val (module, sourceSet) = placement(placed)
        return UnitCard(
            subject = symbol?.let(::name) ?: facts.node,
            kind = symbol?.kind?.id ?: FILE_KIND,
            location = symbol?.let { location(it, facts.locations) } ?: facts.node,
            signature = symbol?.signature?.let { Format.clip(it, SIGNATURE_WIDTH) },
            module = module,
            sourceSet = sourceSet,
            declares = if (symbol == null) declares(neighbourhood.declared) else null,
            dependsOn = links(neighbourhood.dependsOn, { (it.resolution as? Resolution.Resolved)?.target }) {
                NodeLabels.target(it, facts.locations)
            },
            referredBy = links(neighbourhood.referredBy, { it.from }) { NodeLabels.of(it.from, facts.locations) },
            tests = facts.impact.tests.map(facts.locations::pathOf),
            impact = ImpactText.summary(facts.impact),
            alternatives = facts.alternatives.map { (candidate, value) -> alternative(candidate, value) },
            pick = pick(facts, symbol),
        )
    }

    private fun alternative(symbol: Symbol, value: String): UnitAlternative =
        UnitAlternative(NodeLabels.symbol(symbol.id), symbol.kind.id, value)

    fun name(symbol: Symbol): String = symbol.qualifiedName ?: symbol.name

    private fun location(symbol: Symbol, locations: WorkspaceLocations): String =
        symbol.declaration?.let { "${locations.pathOf(it.artifact)}:${it.range.startLine}" } ?: "no source"

    private fun pick(facts: UnitFacts, symbol: Symbol?): String = when {
        symbol == null -> facts.node
        facts.alternatives.isEmpty() -> name(symbol)
        else -> location(symbol, facts.locations)
    }

    private fun declares(declared: List<Symbol>): String? =
        declared.sortedBy { it.declaration?.range?.startLine ?: Int.MAX_VALUE }.map { "${it.kind.id} ${name(it)}" }
            .takeIf { it.isNotEmpty() }?.let { Format.listing(it, DECLARED_SHOWN) }

    private fun placement(symbol: Symbol?): Pair<String?, String?> {
        val identity = (symbol?.id?.identity() as? ParsedSymbolId.Valid)?.identity
        if (identity == null || identity.ecosystem != SymbolEcosystem.GRADLE) return null to null
        val module = identity.unit.substringAfter("//", identity.unit)
        val sourceSet = identity.sourceSet.takeIf { it != NOT_APPLICABLE }?.let { "$module@$it" }
        return module to sourceSet
    }

    private fun links(
        relationships: List<Relationship>,
        node: (Relationship) -> NodeRef?,
        label: (Relationship) -> String,
    ): List<UnitLink> {
        val groups = relationships.groupBy { node(it) ?: label(it) }
        val labels = groups.mapValues { (_, edges) -> label(edges.first()) }
        val shared = labels.values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        return groups.map { (identity, edges) ->
            val ordered = edges.map { it.kind }.distinct().sortedBy(::rank)
            val name = labels.getValue(identity)
            val symbol = ((identity as? NodeRef.OfSymbol)?.id?.identity() as? ParsedSymbolId.Valid)?.identity
            val place = symbol?.let { "${it.unit}@${it.sourceSet}" }
            val text = if (name in shared && place != null) "$name ($place)" else name
            rank(ordered.first()) to UnitLink(relations(ordered), text)
        }.sortedWith(compareBy({ it.first }, { it.second.node })).map { it.second }
    }

    private fun relations(kinds: List<RelationKind>): String = kinds.joinToString(", ") { kind ->
        kind.name.lowercase().replace('_', '-')
    }

    private fun rank(kind: RelationKind): Int = ORDER.indexOf(kind).let { if (it < 0) ORDER.size else it }

    private const val NOT_APPLICABLE = "."
}
