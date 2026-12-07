package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.emit.flow.FlowReading
import io.github.krosstack.kscope.diagram.emit.flow.FlowWords
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import io.github.krosstack.kscope.service.map.explorer.link.countNumber
import io.github.krosstack.kscope.service.map.explorer.link.projectHomePlace
import io.github.krosstack.kscope.service.map.explorer.link.projectPlace
import io.github.krosstack.kscope.diagram.flow.FlowBand as DiagramBand
import io.github.krosstack.kscope.diagram.flow.FlowBox as DiagramBox

internal class FlowAnswerBuilder(private val index: ExplorerIndex) {
    fun build(flow: Flow, offered: Flow = flow): ExplorerFlow {
        val state = flow.state?.boxes.orEmpty().map { it.key }.toSet()
        return ExplorerFlow(
            kind = flow.kind,
            title = FlowReading.title(flow),
            bands = flow.bands.map(::band),
            boxes = FlowReading.boxes(flow).map { box(it, state) },
            arrows = FlowReading.arrows(flow).map {
                FlowArrow(
                    from = it.from,
                    to = it.to,
                    kind = it.how,
                    words = it.how.takeUnless { kind -> kind == FlowStepKind.CALLS }?.let(FlowWords::of),
                    isDotted = FlowWords.isDotted(it.how),
                )
            },
            notes = FlowReading.counts(flow),
            chips = listOfNotNull(stateChip(offered)),
        )
    }

    private fun stateChip(offered: Flow): ExplorerChip? {
        val boxes = offered.state?.boxes.orEmpty().size
        val arrows = offered.state?.arrows.orEmpty().size
        val label = when {
            boxes > 0 -> "+${countNumber(boxes)} state"
            arrows > 0 -> "+${countNumber(arrows)} state ${if (arrows == 1) "arrow" else "arrows"}"
            else -> return null
        }
        return ExplorerChip("state", label)
    }

    private fun band(band: DiagramBand): FlowBand {
        val structure = index.data.facts?.structure
        val module = structure?.modules?.firstOrNull { "m:${it.id.value}" == band.key }
        val root = structure?.buildRoots?.firstOrNull { it.id == module?.buildRoot }
        val repositories = structure?.repositories.orEmpty()
        val repository = repositories.firstOrNull {
            it.id == root?.repository || "r:${it.id.value}" == band.key
        }?.name?.takeIf { repositories.size > 1 }
        val label = if (repository != null && module != null) index.places.modules.name(module) else band.label
        return FlowBand(label, repository ?: band.repository)
    }

    private fun box(box: DiagramBox, state: Set<String>): FlowBox {
        val place = if (box.symbol == null) {
            index.projectHomePlace(box.homeKey, box.homeKind)
        } else {
            index.declarations.byId[box.symbol]?.projectPlace()
        }
        return FlowBox(
            key = box.key,
            name = box.name,
            role = box.role,
            band = box.band,
            row = box.row,
            depth = box.depth,
            node = place?.node,
            symbol = place?.symbol,
            home = box.home,
            suffix = box.suffix,
            isSelected = box.isSelected,
            isStarter = box.isStarter,
            isPassedOn = box.isPassedOn,
            isState = box.key in state,
            more = FlowReading.more(box),
            outside = box.outside.takeIf { it.isNotEmpty() }?.let(FlowReading::outside),
            outsideNames = box.outside,
            doubles = FlowReading.doubles(box),
        )
    }
}
