package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.explorer.ExplorerFixture
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ExplorerSearchIdentityTest {
    private val fixture = ExplorerFixture()

    @Test
    fun `same display names keep distinct symbol ids and add packages only to ambiguous hits`() {
        val symbols = listOf("a", "b", "c").map { namespace ->
            val name = if (namespace == "c") "FooOther" else "Foo"
            fixture.symbol(name, "kotlin.class", line = 3).copy(
                id = SymbolIdentity.workspace(
                    fixture.module.id,
                    fixture.main.name,
                    SymbolDescriptor().namespace(namespace).type(name),
                ).toSymbolId(),
            )
        }
        val hits = fixture.map(symbols).explorerSearch("Foo").groups.first { it.title == "Code" }.hits

        assertEquals(symbols.map { it.id.value }.toSet(), hits.map { it.symbol }.toSet())
        assertEquals(3, hits.size)
        assertEquals(setOf(":app, a, Subject.kt:3", ":app, b, Subject.kt:3"), hits.take(2).map { it.where }.toSet())
        assertEquals(":app, Subject.kt:3", hits.last().where)
        assertEquals(3, hits.map { listOf(it.label, it.what, it.where) }.toSet().size)
    }

    @Test
    fun `same package and basename use paths only for hits still ambiguous`() {
        val paths = listOf("app/src/one/Foo.kt", "app/src/two/Foo.kt", "app/src/Other.kt")
        val symbols = paths.mapIndexed { index, path ->
            val symbol = fixture.symbol("Foo", "kotlin.class", line = 3)
            val location = checkNotNull(symbol.declaration)
            symbol.copy(
                id = SymbolIdentity.workspace(
                    fixture.module.id,
                    "variant$index",
                    SymbolDescriptor().namespace("sample").type("Foo"),
                ).toSymbolId(),
                declaration = location.copy(artifact = location.artifact.copy(path = RepoPath(path))),
            )
        }
        val facts = fixture.facts(symbols).copy(artifacts = paths.map { artifactAt(it, fixture.main) })
        val hits = WorkspaceMapBuilder(facts).build().explorerSearch("Foo").groups.first { it.title == "Code" }.hits

        assertEquals(3, hits.size)
        assertEquals(
            setOf(":app, ${paths[0]}:3", ":app, ${paths[1]}:3"),
            hits.filter {
                it.where?.contains("Foo.kt") == true
            }.map { it.where }.toSet(),
        )
        assertEquals(":app, Other.kt:3", hits.single { it.where?.contains("Other.kt") == true }.where)
        assertFalse(hits.any { it.where?.isEmpty() == true })
    }
}
