package io.github.krosstack.kscope.analyzer.gradle.catalog

import io.github.krosstack.kscope.analyzer.gradle.script.ParsedExpressions
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CatalogResolverTest {
    private fun registered(name: String, text: String): RegisteredCatalog {
        val file = ArtifactRef(RepositoryId("r"), RepoPath("gradle/$name.versions.toml"))
        return RegisteredCatalog(CatalogParser(name, file, text).parse().catalog, BuildRootId("r//"))
    }

    private val libs = registered("libs", "[libraries]\ncompiler = \"org.libs:compiler:1\"\n")
    private val tools = registered(
        "tools",
        "[libraries]\ncompiler = \"org.tools:compiler:2\"\nonly-tools = \"org.tools:x:2\"\n",
    )

    @Test
    fun `a lookup by name does not choose between several catalogs`() {
        val resolver = CatalogResolver(mapOf("libs" to libs, "tools" to tools))

        assertIs<CatalogLookup.NotACatalog>(resolver.lookupNamedExpression("tools.findLibrary(\"compiler\").get()"))
        assertIs<CatalogLookup.NotACatalog>(resolver.lookupNamedExpression("tools.findLibrary(\"only-tools\").get()"))
    }

    @Test
    fun `a lookup by name uses the only catalog there is`() {
        val resolver = CatalogResolver(mapOf("tools" to tools))

        val found = assertIs<CatalogLookup.Found>(
            resolver.lookupNamedExpression("catalog.findLibrary(\"compiler\").get()"),
        )
        assertEquals("org.tools:compiler", found.reference.entry.value)
    }

    @Test
    fun `a named catalog receiver keeps its library lookup`() {
        val resolver = CatalogResolver(mapOf("tools" to tools))
        val found = assertIs<CatalogLookup.Found>(
            resolver.lookupNamedExpression("catalogs.named(\"tools\").findLibrary(\"compiler\").get()"),
        )

        assertEquals("org.tools:compiler", found.reference.entry.value)
    }
}

internal fun CatalogResolver.lookupExpression(text: String): CatalogLookup = lookup(
    ParsedExpressions.of(text).structure,
)

internal fun CatalogResolver.lookupNamedExpression(text: String): CatalogLookup = lookupByName(
    ParsedExpressions.of(text).structure,
)
