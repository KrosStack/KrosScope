package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Visibility
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import io.github.krosstack.kscope.service.map.sym
import kotlin.test.Test
import kotlin.test.assertEquals

class ExplorerRecordedOwnerTabsTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `uses and override hierarchy belong to the recorded type`() {
        val contract = fixture.symbol("Contract", "kotlin.interface")
        val owner = fixture.symbol("Owner", "kotlin.class")
        val base = fixture.symbol("Base", "kotlin.interface")
        val function = fixture.symbol("run", owner = contract).copy(container = owner.id)
        val overridden = fixture.symbol("run", owner = base)
        val facts = fixture.facts(listOf(contract, owner, base, function, overridden)).copy(
            relationships = listOf(edge(sym(function.id.value), sym(overridden.id.value), RelationKind.OVERRIDES)),
        )
        val map = WorkspaceMapBuilder(facts).build()

        assertEquals(
            listOf("flow", "affects"),
            checkNotNull(map.explorerSelection(fixture.fileId, contract.id.value)).tabs.map { it.id },
        )
        assertEquals(
            listOf("flow", "uses", "hierarchy", "affects"),
            checkNotNull(map.explorerSelection(fixture.fileId, owner.id.value)).tabs.map { it.id },
        )
    }

    @Test
    fun `private top level links to an external reference offer no uses and do not mark a facade namesake type`() {
        val facade = fixture.symbol("SubjectKt", "kotlin.interface")
        val function = fixture.symbol("helper", owner = facade).copy(container = null, visibility = Visibility.PRIVATE)
        val facts = fixture.facts(listOf(facade, function)).copy(
            relationships = listOf(edge(sym(function.id.value), NodeRef.OfExternal("native:outside"))),
        )
        val map = WorkspaceMapBuilder(facts).build()

        assertEquals(
            listOf("flow", "affects"),
            checkNotNull(map.explorerSelection(fixture.fileId, facade.id.value)).tabs.map { it.id },
        )
        assertEquals(
            listOf("flow", "sequence", "affects"),
            checkNotNull(map.explorerSelection(fixture.fileId, function.id.value)).tabs.map { it.id },
        )
    }
}
