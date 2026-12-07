package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.sampleMap
import io.github.krosstack.kscope.service.map.sym
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerTabsTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `type uses includes incoming and outgoing links of nested declarations`() {
        val owner = fixture.symbol("C", "kotlin.class")
        val nested = fixture.symbol("Nested", "kotlin.class", owner = owner)
        val member = fixture.symbol("run", owner = nested)
        val other = fixture.symbol("Other", "kotlin.class")
        val target = fixture.symbol("work", owner = other)
        val unrelated = fixture.symbol("Unrelated", "kotlin.class")
        val symbols = listOf(owner, nested, member, other, target, unrelated)
        val facts = fixture.facts(
            symbols,
        ).copy(relationships = listOf(edge(sym(member.id.value), sym(target.id.value))))
        val map = WorkspaceMapBuilder(facts).build()

        listOf(owner, nested, other).forEach { symbol ->
            assertEquals(
                listOf("flow", "uses", "affects"),
                checkNotNull(map.explorerSelection(fixture.fileId, symbol.id.value)).tabs.map { it.id },
            )
        }
        assertEquals(
            listOf("flow", "affects"),
            checkNotNull(map.explorerSelection(fixture.fileId, unrelated.id.value)).tabs.map { it.id },
        )
    }

    @Test
    fun `node tabs follow their kind and never offer an empty use or inside picture`() {
        val map = sampleMap()
        val expected = mapOf(
            "w:" to listOf("inside"),
            "m:repo//:core" to listOf("inside", "uses", "affects"),
            "s:repo//:core@main" to listOf("inside"),
            "d:s:repo//:core@main//core/src/main/kotlin/io/x/model" to listOf("inside"),
            "L:" to listOf("inside"),
            "g:org.jetbrains" to listOf("inside"),
            "x:maven:org.jetbrains:annotations:24.0" to emptyList(),
        )

        expected.forEach { (id, tabs) ->
            assertEquals(tabs, checkNotNull(map.explorerSelection(id)).tabs.map { it.id }, id)
        }
        assertEquals(
            listOf("affects"),
            checkNotNull(fixture.map().explorerSelection(fixture.fileId)).tabs.map { it.id },
        )
        val empty = WorkspaceMapBuilder(fixture.facts(emptyList()).copy(artifacts = emptyList())).build()
        assertEquals(listOf("affects"), checkNotNull(empty.explorerSelection("m:repo//:app")).tabs.map { it.id })
    }

    @Test
    fun `types always offer flow and functions and properties also offer sequence`() {
        val symbols = listOf("class", "interface", "object", "annotation", "typealias", "function", "property")
            .map { fixture.symbol(it, "kotlin.$it") }
        val map = fixture.map(symbols)

        symbols.forEach { symbol ->
            val expected = if (symbol.kind.id in setOf("kotlin.function", "kotlin.property")) {
                listOf("flow", "sequence", "affects")
            } else {
                listOf("flow", "affects")
            }
            assertEquals(
                expected,
                checkNotNull(map.explorerSelection(fixture.fileId, symbol.id.value)).tabs.map { it.id },
            )
        }
    }

    @Test
    fun `hierarchy includes supertypes subtypes and overridden members while uses requires a link`() {
        val base = fixture.symbol("Base", "kotlin.interface")
        val child = fixture.symbol("Child", "kotlin.class")
        val method = fixture.symbol("run", owner = child)
        val overridden = fixture.symbol("run", owner = base)
        val relationships = listOf(
            edge(sym(child.id.value), sym(base.id.value), RelationKind.IMPLEMENTS),
            edge(sym(method.id.value), sym(overridden.id.value), RelationKind.OVERRIDES),
            edge(sym(method.id.value), NodeRef.OfExternal("native:outside")),
        )
        val facts = fixture.facts(listOf(base, child, method, overridden)).copy(relationships = relationships)
        val map = WorkspaceMapBuilder(facts).build()

        assertEquals(
            listOf("flow", "uses", "hierarchy", "affects"),
            checkNotNull(map.explorerSelection(fixture.fileId, base.id.value)).tabs.map { it.id },
        )
        assertEquals(
            listOf("flow", "sequence", "uses", "affects"),
            checkNotNull(map.explorerSelection(fixture.fileId, method.id.value)).tabs.map { it.id },
        )
        val onlyOverride = WorkspaceMapBuilder(facts.copy(relationships = facts.relationships.drop(1))).build()
        val tabs = checkNotNull(onlyOverride.explorerSelection(fixture.fileId, child.id.value)).tabs.map { it.id }
        assertEquals(listOf("flow", "uses", "hierarchy", "affects"), tabs)
        assertTrue("uses" in tabs)
    }

    @Test
    fun `a file offers no uses for links inside it while its declarations still do`() {
        val first = fixture.symbol("first")
        val second = fixture.symbol("second")
        val linked = fixture.facts(listOf(first, second))
            .copy(relationships = listOf(edge(sym(first.id.value), sym(second.id.value))))
        val withLink = WorkspaceMapBuilder(linked).build()
        val withoutLink = WorkspaceMapBuilder(linked.copy(relationships = emptyList())).build()

        assertEquals(listOf("affects"), checkNotNull(withLink.explorerSelection(fixture.fileId)).tabs.map { it.id })
        assertEquals(listOf("affects"), checkNotNull(withoutLink.explorerSelection(fixture.fileId)).tabs.map { it.id })
        assertEquals(
            listOf("flow", "sequence", "uses", "affects"),
            checkNotNull(withLink.explorerSelection(fixture.fileId, first.id.value)).tabs.map { it.id },
        )
        assertEquals(
            listOf("flow", "sequence", "affects"),
            checkNotNull(withoutLink.explorerSelection(fixture.fileId, first.id.value)).tabs.map { it.id },
        )
    }
}
