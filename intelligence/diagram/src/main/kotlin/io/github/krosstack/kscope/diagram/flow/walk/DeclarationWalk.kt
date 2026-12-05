package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.followsTarget
import io.github.krosstack.kscope.diagram.flow.name.declarationName
import io.github.krosstack.kscope.diagram.flow.role.RoleResolver
import io.github.krosstack.kscope.diagram.flow.walk.home.declarationHome
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId

/** Reopens boxes when their distance drops, reusing cached steps to avoid repeating reader calls. */
internal class DeclarationWalk(
    private val reader: FlowReader,
    private val steps: StepReader,
    private val places: FlowPlaces,
    private val request: FlowRequest,
) {
    private val boxes = linkedMapOf<SymbolId, WalkBox>()
    private val arrows = mutableListOf<WalkArrow>()
    private val pairs = mutableSetOf<Pair<String, String>>()
    private val arrowKeys = mutableSetOf<FlowArrow>()
    private val queue = ArrayDeque<WalkBox>()
    private val starters = mutableListOf<String>()
    private val roles = RoleResolver(reader)
    private val testStarters = mutableSetOf<SymbolId>()
    private val moreStarters = mutableSetOf<SymbolId>()

    fun walk(root: Symbol): WalkGraph = walk(root, WalkMode.DECLARATION)

    fun walkState(root: Symbol): WalkGraph = walk(root, WalkMode.STATE_PROPERTY)

    private fun walk(root: Symbol, mode: WalkMode): WalkGraph {
        val selected = add(root, depth = 0)
        queue.addLast(selected)
        while (queue.isNotEmpty() && !reader.exhausted) {
            val current = queue.removeFirst()
            if (!current.isExpanded && current.canFollow) expand(current, selected, mode)
        }
        return WalkGraph(
            selected.box.key,
            boxes.values.toList(),
            arrows.toList(),
            FlowCounts(
                boxes.size,
                testStarters.size,
                moreStarters.size,
                isCutByReadLimit = reader.exhausted,
            ),
            starters.toList(),
            testStarters.toSet(),
            moreStarters.toSet(),
        )
    }

    private fun expand(current: WalkBox, selected: WalkBox, mode: WalkMode) {
        val found = current.steps ?: steps.read(current.declaration, mode) ?: return
        current.steps = found
        current.isExpanded = true
        current.box = current.box.copy(outside = found.outside, testDoubles = found.testDoubles, moreCalls = 0)
        current.outsidePosition = found.outsidePosition
        found.steps.forEach { follow(current, it) }
        if (current === selected && mode.hasStarters && !reader.exhausted) addStarters(selected)
    }

    private fun follow(current: WalkBox, step: FlowStep) {
        val existing = boxes[step.target.id]
        val next = existing ?: if (canAdd(current)) {
            add(step.target, checkNotNull(current.distance) + 1)
        } else {
            null
        }
        if (next == null) {
            if (!reader.exhausted) current.box = current.box.copy(moreCalls = current.box.moreCalls + 1)
        } else {
            activate(next, step.how, checkNotNull(current.distance) + 1)
            link(current.box.key, next.box.key, step.how, step.position)
        }
    }

    private fun canAdd(current: WalkBox): Boolean =
        (request.depth == null || checkNotNull(current.distance) < request.depth) &&
            boxes.size < request.boxes

    private fun activate(next: WalkBox, how: FlowStepKind, distance: Int) {
        if (next.distance != null && distance < checkNotNull(next.distance)) next.isExpanded = false
        next.distance = minOf(next.distance ?: distance, distance)
        if (how.followsTarget) next.canFollow = true
        next.isOnlyPassedOn = next.isOnlyPassedOn && how == FlowStepKind.PASSES
        next.box = next.box.copy(depth = checkNotNull(next.distance), isPassedOn = next.isOnlyPassedOn)
        if (!next.isExpanded && next.canFollow) queue.addLast(next)
    }

    private fun addStarters(selected: WalkBox) {
        val found = StarterReader(reader, places).read(selected.declaration, request.starters)
        if (reader.exhausted) return
        testStarters += found.tests
        moreStarters += found.more
        found.drawn.asSequence().takeWhile { !reader.exhausted }.forEach { starter ->
            val existing = boxes[starter.symbol.id]
            val before = existing ?: if (boxes.size < request.boxes) add(starter.symbol, depth = -1) else null
            if (before == null) {
                moreStarters += starter.sources
            } else {
                before.sourceDeclarations = starter.sources
                before.box = before.box.copy(isStarter = true)
                starters += before.box.key
                val position = StepPosition.at(null, starter.how, selected.box.key)
                link(before.box.key, selected.box.key, starter.how, position)
            }
        }
    }

    private fun add(symbol: Symbol, depth: Int): WalkBox {
        val name = declarationName(symbol)
        val home = declarationHome(symbol)
        val role = roles.resolve(symbol)
        val box = FlowBox(
            key = "b${boxes.size}",
            symbol = symbol.id.value,
            name = name.displayName,
            home = name.home,
            homeKey = home?.key,
            homeKind = home?.kind,
            role = role.role,
            proof = role.proof,
            band = 0,
            row = 0,
            depth = depth,
            isSelected = depth == 0,
        )
        return WalkBox(symbol, places.band(symbol), box).also { boxes[symbol.id] = it }
    }

    private fun link(from: String, to: String, how: FlowStepKind, position: StepPosition) {
        val arrow = FlowArrow(from, to, how)
        if (from != to && (to to from) !in pairs && arrowKeys.add(arrow)) {
            pairs += from to to
            arrows += WalkArrow(arrow, position)
        }
    }
}
