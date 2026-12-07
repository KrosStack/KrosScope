package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowBand
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.FlowOrderStep
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class SequenceLabelCollisionTest {
    @Test
    fun `single declaration files with equal functions keep distinct file names`() {
        val flow = sequence(listOf(file("b0", "src/Foo.kt"), file("b1", "src/Bar.kt")))
        assertEquals(listOf("read (Foo.kt)", "read (Bar.kt)"), labels(flow))
    }

    @Test
    fun `remaining nested type collisions add packages without dropping enclosing types`() {
        val flow = sequence(nestedTypes())
        assertEquals(listOf("A.Store (p)", "B.Store", "A.Store (q)"), labels(flow))
    }

    @Test
    fun `a top level type stays short while nested types retain successive qualifiers`() {
        val flow = sequence(nestedTypes() + type("b3", "p"))
        assertEquals(listOf("A.Store (p)", "B.Store", "A.Store (q)", "Store"), labels(flow))
    }

    @Test
    fun `equal function and file names use their distinct folders`() {
        val flow = sequence(listOf(file("b0", "a/Actions.kt"), file("b1", "b/Actions.kt")))
        assertEquals(listOf("read (a)", "read (b)"), labels(flow))
    }

    @Test
    fun `equal types use repositories supplied by the walk on their bands`() {
        val boxes = listOf(type("b0", "p"), type("b1", "p", repository = "beta").copy(band = 1))
        val bands = listOf(FlowBand("m:alpha//:app", ":app", "alpha"), FlowBand("m:beta//:app", ":app", "beta"))
        assertEquals(listOf("Store (alpha)", "Store (beta)"), labels(sequence(boxes).copy(bands = bands)))
    }

    @Test
    fun `two type homes with equal qualifiers are numbered without throwing`() {
        val flow = sequence(listOf(fake("b0", "test"), fake("b1", "androidTest")))
        assertEquals(listOf("Fake", "Fake (2)"), labels(flow))
    }

    @Test
    fun `three equal type homes are numbered in sequence appearance order`() {
        val boxes = listOf(fake("b0", "test"), fake("b1", "androidTest"), fake("b2", "integrationTest"))
        val flow = sequence(boxes).copy(
            order = listOf(
                FlowOrderStep("b2", "b0", FlowStepKind.CALLS, depth = 1),
                FlowOrderStep("b0", "b1", FlowStepKind.CALLS, depth = 1),
            ),
        )
        val participants = SequenceParticipants(flow)
        assertEquals(listOf("Fake", "Fake (2)", "Fake (3)"), labels(flow))
        assertEquals("p0", participants.of("b2"))
        assertEquals("p1", participants.of("b0"))
        assertEquals("p2", participants.of("b1"))
    }

    @Test
    fun `several exhausted groups finish beside a group separated by qualifiers`() {
        val generators = listOf("b2", "b3").map { key ->
            FlowFixture.box(key, "generate", Role.FUNCTION).copy(
                home = "Generator",
                homeKey = "generator:$key",
                homeKind = FlowHomeKind.GENERATOR,
            )
        }
        val boxes = listOf(fake("b0", "test"), fake("b1", "androidTest")) + generators + nestedTypes()
            .mapIndexed { index, box -> box.copy(key = "b${index + 4}") }
        assertEquals(
            listOf("Fake", "Fake (2)", "Generator", "Generator (2)", "A.Store (p)", "B.Store", "A.Store (q)"),
            labels(sequence(boxes)),
        )
    }

    @Test
    fun `numbers share parentheses with qualifiers already added`() {
        val boxes = listOf(fake("b0", "test"), fake("b1", "androidTest"), fake("b2", "test").copy(band = 1))
        val bands = listOf(FlowBand("data", ":core:data"), FlowBand("app", ":app"))
        assertEquals(
            listOf("Fake (:core:data)", "Fake (:core:data, 2)", "Fake (:app)"),
            labels(sequence(boxes).copy(bands = bands)),
        )
    }

    @Test
    fun `numbering skips labels belonging to other participants and exhausted groups`() {
        val boxes = listOf(
            fake("b0", "test"),
            fake("b1", "androidTest"),
            fake("b2", "test", "Fake (2)"),
        )
        val actual = labels(sequence(boxes))
        assertEquals(listOf("Fake", "Fake (3)", "Fake (2)"), actual)
        assertEquals(actual.size, actual.toSet().size)
        val groups = boxes + listOf(
            fake("b3", "androidTest", "Fake (2)"),
            fake("b4", "test", "Fake (2) (2)"),
        )
        val grouped = labels(sequence(groups))
        assertEquals(listOf("Fake", "Fake (3)", "Fake (2)", "Fake (2) (3)", "Fake (2) (2)"), grouped)
        assertEquals(grouped.size, grouped.toSet().size)
    }

    @Test
    fun `one sequence resolves all collisions together`() {
        val boxes = combinedHomes()
        val bands = listOf(FlowBand("m:alpha//:app", ":app", "alpha"), FlowBand("m:beta//:app", ":app", "beta"))
        val actual = labels(sequence(boxes).copy(bands = bands))
        assertEquals(
            listOf(
                "A.Store (p)",
                "B.Store",
                "A.Store (q)",
                "Store (alpha)",
                "read (Foo.kt)",
                "read (Bar.kt)",
                "read (Actions.kt, a)",
                "read (Actions.kt, b)",
                "Store (beta)",
                "Fake",
                "Fake (2)",
                "Another",
                "Another (3)",
                "Another (2)",
                "Another (2) (3)",
                "Another (2) (2)",
            ),
            actual,
        )
        assertEquals(actual.size, actual.toSet().size)
    }
}

private fun nestedTypes(): List<FlowBox> = listOf(
    type("b0", "p", "A"),
    type("b1", "p", "B"),
    type("b2", "q", "A"),
)

private fun type(key: String, namespace: String, enclosing: String = "", repository: String = "alpha"): FlowBox {
    val parent = SymbolDescriptor().namespace(namespace)
    val descriptor = if (enclosing.isEmpty()) parent.type("Store") else parent.type(enclosing).type("Store")
    val identity = SymbolIdentity.workspace(ModuleId("$repository//:app"), "main", descriptor)
    return FlowFixture.box(key, "read", Role.FUNCTION).copy(
        home = "Store",
        homeKey = identity.toSymbolId().value,
        homeKind = FlowHomeKind.TYPE,
    )
}

private fun file(key: String, path: String): FlowBox = FlowFixture.box(key, "read", Role.FUNCTION).copy(
    home = path.substringAfterLast('/'),
    homeKey = "alpha//$path",
    homeKind = FlowHomeKind.FILE,
)

private fun sequence(boxes: List<FlowBox>): Flow = FlowFixture.single().copy(
    root = boxes.first().key,
    bands = listOf(FlowBand("m:alpha//:app", ":app")),
    boxes = boxes,
    order = boxes.zipWithNext { from, to -> FlowOrderStep(from.key, to.key, FlowStepKind.CALLS, depth = 1) },
)

private fun labels(flow: Flow): List<String> = SequenceMermaid.render(flow).lineSequence()
    .filter { it.startsWith("  participant ") }
    .map { it.substringAfter(" as ") }
    .toList()

private fun fake(key: String, sourceSet: String, name: String = "Fake"): FlowBox = type(key, "p").copy(
    home = name,
    homeKey = SymbolIdentity.workspace(
        ModuleId("alpha//:app"),
        sourceSet,
        SymbolDescriptor().namespace("p").type(name),
    ).toSymbolId().value,
)

private fun combinedHomes(): List<FlowBox> = nestedTypes() + listOf(
    type("b3", "p"),
    file("b4", "src/Foo.kt"),
    file("b5", "src/Bar.kt"),
    file("b6", "a/Actions.kt"),
    file("b7", "b/Actions.kt"),
    type("b8", "p", repository = "beta").copy(band = 1),
    fake("b9", "test"),
    fake("b10", "androidTest"),
    fake("b11", "test", "Another"),
    fake("b12", "androidTest", "Another"),
    fake("b13", "test", "Another (2)"),
    fake("b14", "androidTest", "Another (2)"),
    fake("b15", "test", "Another (2) (2)"),
)
