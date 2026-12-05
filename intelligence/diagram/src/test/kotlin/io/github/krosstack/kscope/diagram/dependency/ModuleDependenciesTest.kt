package io.github.krosstack.kscope.diagram.dependency

import io.github.krosstack.kscope.diagram.fixture.SymbolGraph
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceSetRole
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ModuleDependenciesTest {
    private val fixture = DependencyWorld()

    @Test
    fun `a pair is production when any declaration is production`() {
        fixture.declare(configuration = "testImplementation")
        fixture.declare(configuration = "api")
        val dependencies = ModuleDependencies(SymbolGraph(fixture.world))
        assertEquals(ModuleDependencyKind.PRODUCTION, dependencies.kind(fixture.app, fixture.support))
        assertEquals(emptySet(), dependencies.testSupportModules)
    }

    @Test
    fun `a pair is test when all its declarations are for tests`() {
        fixture.declare(configuration = "testImplementation")
        val sourceSet = fixture.sourceSet(SourceSetRole.TEST_FIXTURES)
        fixture.declare(configuration = "api", sourceSet = sourceSet.id)
        val dependencies = ModuleDependencies(SymbolGraph(fixture.world))
        assertEquals(ModuleDependencyKind.TEST, dependencies.kind(fixture.app, fixture.support))
        assertEquals(setOf(fixture.support), dependencies.testSupportModules)
    }

    @Test
    fun `a production consumer prevents a module from being test support`() {
        fixture.declare(configuration = "testImplementation")
        fixture.declare(from = fixture.other, configuration = "implementation")
        val dependencies = ModuleDependencies(SymbolGraph(fixture.world))
        assertEquals(ModuleDependencyKind.TEST, dependencies.kind(fixture.app, fixture.support))
        assertEquals(ModuleDependencyKind.PRODUCTION, dependencies.kind(fixture.other, fixture.support))
        assertEquals(emptySet(), dependencies.testSupportModules)
    }

    @Test
    fun `all consumers declaring only tests makes a module test support`() {
        fixture.declare(configuration = "testImplementation")
        fixture.declare(from = fixture.other, configuration = "androidTestImplementation")
        assertEquals(setOf(fixture.support), ModuleDependencies(SymbolGraph(fixture.world)).testSupportModules)
    }

    @Test
    fun `modules without consumers and undeclared pairs are absent`() {
        fixture.world.type("Unused", module = "unused")
        val dependencies = ModuleDependencies(SymbolGraph(fixture.world))
        assertEquals(emptySet(), dependencies.testSupportModules)
        assertNull(dependencies.kind(fixture.app, fixture.support))
        assertNull(dependencies.kind(fixture.support, fixture.app))
    }

    @Test
    fun `a self dependency alone is not a test support module`() {
        fixture.declare(to = NodeRef.OfModule(fixture.app), configuration = "testImplementation")
        assertEquals(emptySet(), ModuleDependencies(SymbolGraph(fixture.world)).testSupportModules)
    }

    @Test
    fun `a cross repository module edge participates and its external twin is excluded`() {
        val target = ModuleId("beta//:published")
        fixture.declare(to = NodeRef.OfExternal("maven:org.example:published"), configuration = "testImplementation")
        fixture.declare(to = NodeRef.OfModule(target), configuration = "testImplementation")
        val moduleEdge = fixture.world.relationships.removeLast()
        fixture.world.relationships += moduleEdge.copy(subKind = "maven-coordinates")
        val dependencies = ModuleDependencies(SymbolGraph(fixture.world))
        assertEquals(ModuleDependencyKind.TEST, dependencies.kind(fixture.app, target))
        assertEquals(setOf(target), dependencies.testSupportModules)
    }

    @Test
    fun `external dependencies alone never supply module dependencies`() {
        fixture.declare(to = NodeRef.OfExternal("maven:org.example:published"), configuration = "testImplementation")
        val dependencies = ModuleDependencies(SymbolGraph(fixture.world))
        assertEquals(emptySet(), dependencies.testSupportModules)
        assertNull(dependencies.kind(fixture.app, ModuleId("maven:org.example:published")))
    }

    @Test
    fun `unresolved targets and non module sources do not supply module dependencies`() {
        val edge = fixture.declare(configuration = "testImplementation")
        fixture.world.relationships.clear()
        fixture.world.relationships += edge.copy(resolution = Resolution.Unresolved("support", ReasonCode("missing")))
        val id = fixture.world.function("run")
        fixture.world.relationships += edge.copy(from = NodeRef.OfSymbol(id))
        fixture.world.relationships += edge.copy(
            resolution = Resolution.Resolved(NodeRef.OfSymbol(id), Certainty.EXACT),
        )
        assertEquals(emptySet(), ModuleDependencies(SymbolGraph(fixture.world)).testSupportModules)
    }

    @Test
    fun `other relationship kinds do not classify module dependencies`() {
        val edge = fixture.declare(configuration = "testImplementation")
        fixture.world.relationships.clear()
        fixture.world.relationships += edge.copy(kind = RelationKind.BINDS)
        val dependencies = ModuleDependencies(SymbolGraph(fixture.world))
        assertNull(dependencies.kind(fixture.app, fixture.support))
        assertEquals(emptySet(), dependencies.testSupportModules)
    }

    @Test
    fun `reader order cannot change dependency kinds or test support order`() {
        fixture.declare(configuration = "testImplementation")
        fixture.declare(from = fixture.other, configuration = "api")
        fixture.declare(to = NodeRef.OfModule(fixture.other), configuration = "testFixturesApi")
        val expected = ModuleDependencies(SymbolGraph(fixture.world))
        for (order in 1..2) {
            val actual = ModuleDependencies(SymbolGraph(fixture.world, order))
            assertEquals(expected.testSupportModules.toList(), actual.testSupportModules.toList())
            assertEquals(expected.kind(fixture.app, fixture.support), actual.kind(fixture.app, fixture.support))
        }
    }
}
