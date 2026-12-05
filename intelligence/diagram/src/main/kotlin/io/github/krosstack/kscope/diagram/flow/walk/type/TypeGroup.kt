package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.diagram.flow.role.RoleResolver
import io.github.krosstack.kscope.diagram.flow.walk.WalkBox
import io.github.krosstack.kscope.diagram.flow.walk.coverage.StepCoverage
import io.github.krosstack.kscope.model.Symbol

internal class TypeGroup(first: WalkBox, private val owner: TypeOwner?) {
    private val nodes = mutableListOf(first)

    fun add(node: WalkBox) {
        nodes += node
    }

    fun box(key: String, selected: Symbol, roles: RoleResolver, coverage: StepCoverage): WalkBox {
        val first = nodes.first()
        val isSelected = owner?.id == selected.id
        val resolved = owner?.symbol?.let { roles.resolve(it) }
        val declarations = nodes.groupBy { it.declaration.id }.values
        val box = FlowBox(
            key = key,
            symbol = owner?.id?.value,
            name = name(),
            homeKey = first.box.homeKey,
            homeKind = first.box.homeKind,
            role = resolved?.role ?: ownerlessRole(),
            proof = resolved?.proof ?: ownerlessProof(),
            band = 0,
            row = 0,
            depth = if (isSelected) 0 else depth(),
            isStarter = !isSelected && isStarter(),
            isSelected = isSelected,
            isPassedOn = !isSelected && isPassedOn(),
            outside = nodes.flatMap { it.box.outside }.distinct(),
            moreCalls = declarations.sumOf { arrivals -> coverage.moreCalls(arrivals.first().declaration.id) },
            testDoubles = declarations.sumOf { arrivals -> arrivals.maxOf { it.box.testDoubles } },
        )
        return WalkBox(
            owner?.symbol ?: first.declaration,
            first.band,
            box,
            nodes.flatMap { it.sourceDeclarations }.toSet(),
        ).also {
            it.outsidePosition = nodes.mapNotNull { node -> node.outsidePosition }.minOrNull()
        }
    }

    private fun name(): String = owner?.name ?: nodes.first().box.home ?: nodes.first().box.name

    private fun depth(): Int = nodes.mapNotNull { it.distance }.minOrNull() ?: -1

    private fun isStarter(): Boolean = nodes.all { it.distance == null && it.box.isStarter }

    private fun isPassedOn(): Boolean {
        val reached = nodes.filter { it.distance != null }
        return reached.isNotEmpty() && reached.all { it.box.isPassedOn }
    }

    private fun ownerlessRole(): Role = when {
        owner != null -> Role.CLASS
        nodes.all { it.box.role == Role.UI_FUNCTION } -> Role.UI_FUNCTION
        nodes.all { it.box.role == Role.GENERATED } -> Role.GENERATED
        nodes.all { it.box.role == Role.DATABASE } -> Role.DATABASE
        else -> Role.FUNCTION
    }

    private fun ownerlessProof(): String = when {
        owner != null -> "owning type not read"

        ownerlessRole() in setOf(Role.GENERATED, Role.DATABASE) ->
            nodes.map { it.box.proof }.distinct().sorted().joinToString("; ")

        else -> "functions declared in a file"
    }
}
