package io.github.krosstack.kscope.diagram.flow.walk.layout

import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.walk.WalkArrow
import io.github.krosstack.kscope.diagram.flow.walk.WalkBox

internal class FlowLayout(private val boxes: List<WalkBox>, private val arrows: List<WalkArrow>) {
    private val byKey = boxes.associateBy { it.box.key }
    private val places = boxes.map { it.band }.distinctBy { it.key }
    private val between = arrows.mapNotNull { edge ->
        val from = byKey.getValue(edge.arrow.from).band.key
        val to = byKey.getValue(edge.arrow.to).band.key
        (from to to).takeIf { from != to }
    }
    private val layers = FlowLayers(places.map { it.key }, between).layers()

    val bands: List<FlowBand> = places.sortedBy { layers.getValue(it.key) }

    fun boxes(): List<FlowBox> {
        val bandsByKey = bands.withIndex().associate { it.value.key to it.index }
        val rows = boxes.groupBy { it.band.key }.values.flatMap { own -> rows(own).entries }.associate { it.toPair() }
        return boxes.map { it.box.copy(band = bandsByKey.getValue(it.band.key), row = rows.getValue(it.box.key)) }
    }

    private fun rows(own: List<WalkBox>): Map<String, Int> {
        val keys = own.map { it.box.key }
        val members = keys.toSet()
        val edges = arrows.map { it.arrow }.filter { it.from in members && it.to in members }.map { it.from to it.to }
        return FlowLayers(keys, edges).layers()
    }
}
