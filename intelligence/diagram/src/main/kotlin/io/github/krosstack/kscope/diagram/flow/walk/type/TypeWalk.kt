package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.diagram.flow.name.declarationName
import io.github.krosstack.kscope.diagram.flow.role.RoleResolver
import io.github.krosstack.kscope.diagram.flow.walk.DeclarationWalk
import io.github.krosstack.kscope.diagram.flow.walk.FlowPlaces
import io.github.krosstack.kscope.diagram.flow.walk.FlowReader
import io.github.krosstack.kscope.diagram.flow.walk.StepReader
import io.github.krosstack.kscope.diagram.flow.walk.WalkBox
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.diagram.flow.walk.coverage.StepCoverage
import io.github.krosstack.kscope.diagram.flow.walk.flowHome
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.spi.graph.SymbolQuery

private const val TYPE_MEMBERS = 14
private const val MEMBER_BOXES = 14
private const val MEMBER_STARTERS = 3

internal class TypeWalk(private val reader: FlowReader, private val places: FlowPlaces, private val steps: StepReader) {
    private val roles = RoleResolver(reader)
    private val groups = linkedMapOf<NodeRef, TypeGroup>()
    private val arrows = TypeArrows()
    private val coverage = StepCoverage()
    private val groupKeys = mutableMapOf<NodeRef, String>()
    private val starterCounts = TypeStarterCounts()
    private val homes = linkedSetOf<NodeRef>()

    fun walk(selected: Symbol, request: FlowRequest): WalkGraph {
        homes += NodeRef.OfSymbol(selected.id)
        val members = membersOf(selected)
        val chosen = members.take(TYPE_MEMBERS).asSequence().takeWhile { !reader.exhausted }
            .mapNotNull { reader.symbol(it.id) }
        var walked = 0
        for (member in chosen) {
            val own = request.copy(symbol = member.id.value, boxes = MEMBER_BOXES, starters = MEMBER_STARTERS)
            aggregate(DeclarationWalk(reader, steps, places, own).walk(member), request.boxes)
            walked++
        }
        val boxes = groups.values.mapIndexed { index, group ->
            group.box("b$index", selected, roles, coverage)
        }.toMutableList()
        val root = boxes.firstOrNull { it.box.isSelected } ?: emptyRoot(selected, boxes.size).also { boxes += it }
        return WalkGraph(
            root.box.key,
            boxes,
            arrows.kept(boxes),
            starterCounts.applyTo(
                FlowCounts(
                    boxes.size,
                    membersWalked = walked,
                    members = members.size,
                    isCutByReadLimit = reader.exhausted,
                ),
            ),
        )
    }

    private fun membersOf(selected: Symbol): List<Symbol> =
        reader.symbolRows(SymbolQuery(container = selected.id, limit = Int.MAX_VALUE))
            .filter {
                it.container == selected.id && it.kind.category == SymbolCategory.CALLABLE &&
                    flowKind(it) == FlowKind.DECLARATION
            }
            .sortedWith(compareBy({ it.declaration?.range?.startLine ?: Int.MAX_VALUE }, { it.id.value }))
            .distinctBy { it.id }

    private fun aggregate(graph: WalkGraph, cap: Int) {
        val kept = graph.boxes.filter { keepHome(flowHome(it.declaration), cap) }
        val keys = kept.map { it.box.key }.toSet()
        starterCounts.observe(graph, keys)
        coverage.observe(graph, keys)
        val remap = kept.associate { node ->
            val key = flowHome(node.declaration)
            val owner = ownerOf(node.declaration, key)
            val group = groups[key]
            if (group == null) groups[key] = TypeGroup(node, owner) else group.add(node)
            val boxKey = groupKeys.getOrPut(key) { "b${groupKeys.size}" }
            node.box.key to boxKey
        }
        graph.arrows.filter { it.arrow.from in keys && it.arrow.to in keys }.forEach { arrows.add(it, remap) }
    }

    private fun keepHome(home: NodeRef, cap: Int): Boolean = home in homes || (homes.size < cap && homes.add(home))

    private fun emptyRoot(selected: Symbol, index: Int): WalkBox {
        val role = roles.resolve(selected)
        return WalkBox(
            selected,
            places.band(selected),
            FlowBox(
                key = "b$index",
                symbol = selected.id.value,
                name = selected.name,
                homeKey = selected.id.value,
                homeKind = FlowHomeKind.TYPE,
                role = role.role,
                proof = role.proof,
                band = 0,
                row = 0,
                depth = 0,
                isSelected = true,
            ),
        )
    }

    private fun ownerOf(symbol: Symbol, home: NodeRef): TypeOwner? {
        if (symbol.kind.category == SymbolCategory.TYPE) return TypeOwner(symbol.id, symbol.name, symbol)
        val id = (home as? NodeRef.OfSymbol)?.id
        val type = id?.let { reader.flowSymbol(it) }
        val name = type?.name ?: declarationName(symbol).owner
        return if (id == null || name == null) null else TypeOwner(id, name, type)
    }
}
