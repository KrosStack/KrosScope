package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowArrow
import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowCounts
import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.FlowState
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role

internal object FlowFixture {
    fun function(): Flow = Flow(
        FlowKind.DECLARATION,
        "b0",
        listOf(FlowBand("app", ":app"), FlowBand("api", ":server", "tasktide-api"), FlowBand("db", ":data")),
        boxes(),
        arrows(),
        order(),
        FlowCounts(7, testStarters = 2, moreStarters = 3),
    )

    fun single(): Flow = function().let { flow ->
        flow.copy(
            bands = flow.bands.take(1),
            boxes = flow.boxes.take(1),
            arrows = emptyList(),
            order = emptyList(),
            counts = FlowCounts(1),
        )
    }

    fun type(): Flow = single().let { flow ->
        flow.copy(
            kind = FlowKind.TYPE,
            boxes = listOf(flow.boxes.single().copy(name = "ForYouViewModel", home = null)),
            counts = FlowCounts(1, members = 16, membersWalked = 14),
        )
    }

    fun state(): Flow = function().let { flow ->
        flow.copy(
            bands = flow.bands.take(1),
            boxes = listOf(flow.boxes[0].copy(row = 1), flow.boxes[5].copy(row = 0)),
            arrows = flow.arrows.take(1),
            order = flow.order.take(1),
            counts = FlowCounts(2, stateProperties = 3, stateNotDrawn = 1, stateNotSearched = 1),
            state = FlowState(
                listOf(box("s0", "topics", Role.PROPERTY).copy(home = "ForYouViewModel", row = 1)),
                listOf(FlowArrow("b5", "s0", FlowStepKind.READS)),
            ),
        )
    }

    fun box(key: String, name: String, role: Role, band: Int = 0): FlowBox = FlowBox(
        key = key,
        name = name,
        role = role,
        proof = "fixture",
        band = band,
        row = key.drop(1).toInt(),
        depth = 1,
    )

    private fun boxes(): List<FlowBox> = listOf(
        box("b0", "updateTopicSelection", Role.VIEW_MODEL).copy(
            home = "ForYouViewModel",
            isSelected = true,
            depth = 0,
        ),
        box("b1", "setTopics", Role.INTERFACE, band = 1).copy(home = "Topics", testDoubles = 1),
        box("b2", "setTopics", Role.FUNCTION, band = 1).copy(home = "RemoteTopics"),
        box("b3", "setTopics", Role.FUNCTION, band = 2).copy(home = "LocalTopics", moreCalls = 7),
        box("b4", "onSaved", Role.FUNCTION).copy(home = "ForYouViewModel", isPassedOn = true),
        box("b5", "ForYouScreen", Role.UI_FUNCTION).copy(isStarter = true, depth = -1),
        box("b6", "write", Role.DATABASE, band = 2).copy(home = "TopicsDatabase", outside = outside()),
    ).map { box ->
        box.copy(
            homeKey = box.home?.let { "kscope gradle sample//:${box.band} main $it#" },
            homeKind = box.home?.let { FlowHomeKind.TYPE },
        )
    }

    private fun arrows(): List<FlowArrow> = listOf(
        FlowArrow("b5", "b0", FlowStepKind.CALLS),
        FlowArrow("b0", "b1", FlowStepKind.CALLS),
        FlowArrow("b1", "b2", FlowStepKind.IMPLEMENTED),
        FlowArrow("b1", "b3", FlowStepKind.IMPLEMENTED),
        FlowArrow("b0", "b4", FlowStepKind.PASSES),
        FlowArrow("b3", "b6", FlowStepKind.CALLS),
    )

    private fun order(): List<FlowOrderStep> = listOf(
        FlowOrderStep("b5", "b0", FlowStepKind.CALLS, depth = 0),
        FlowOrderStep("b0", "b1", FlowStepKind.CALLS, depth = 1),
        FlowOrderStep("b1", "b2", FlowStepKind.IMPLEMENTED, depth = 2),
        FlowOrderStep("b1", "b3", FlowStepKind.IMPLEMENTED, depth = 2),
        FlowOrderStep("b3", "b6", FlowStepKind.CALLS, depth = 3),
        FlowOrderStep("b6", depth = 4, outside = outside()),
        FlowOrderStep("b0", "b4", FlowStepKind.PASSES, depth = 1),
    )

    private fun outside(): List<String> = listOf("launch", "put", "close", "flush", "commit")
}
