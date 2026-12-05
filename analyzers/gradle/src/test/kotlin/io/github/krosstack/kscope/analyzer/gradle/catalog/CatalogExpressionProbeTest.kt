package io.github.krosstack.kscope.analyzer.gradle.catalog

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CatalogExpressionProbeTest {
    private val resolver: CatalogResolver

    init {
        val file = ArtifactRef(RepositoryId("r"), RepoPath("gradle/libs.versions.toml"))
        val text = "[versions]\nsdk = \"35\"\n[libraries]\njunit = \"junit:junit:4.13.2\"\n" +
            "[plugins]\nandroid-library = { id = \"com.android.library\", version = \"8.9.0\" }\n"
        val catalog = RegisteredCatalog(CatalogParser("libs", file, text).parse().catalog, BuildRootId("r//"))
        resolver = CatalogResolver(mapOf("libs" to catalog))
    }

    @Test
    fun `a comment inside an unwrap call keeps the catalog value`() {
        val found = assertIs<CatalogLookup.Found>(resolver.lookupExpression("libs.junit.get(/* unwrap */)"))

        assertEquals("junit:junit", found.reference.entry.value)
    }

    @Test
    fun `a comment before an unwrap call keeps the catalog value`() {
        val found = assertIs<CatalogLookup.Found>(resolver.lookupExpression("libs.junit /* stable */ .get()"))

        assertEquals("junit:junit", found.reference.entry.value)
    }

    @Test
    fun `an unknown property after an accessor is not an exact catalog value`() {
        assertIs<CatalogLookup.NotACatalog>(resolver.lookupExpression("libs.junit.extra"))
    }

    @Test
    fun `plugin id projections remain readable through a provider`() {
        val found = assertIs<CatalogLookup.Found>(
            resolver.lookupExpression("libs.plugins.android.library.asProvider().get().pluginId"),
        )

        assertEquals("com.android.library", found.reference.entry.value)
    }

    @Test
    fun `a named plugin lookup unwraps both its optional and provider`() {
        val found = assertIs<CatalogLookup.Found>(
            resolver.lookupNamedExpression("catalog.findPlugin(\"android-library\").get().get()"),
        )

        assertEquals("com.android.library", found.reference.entry.value)
    }

    @Test
    fun `repeated unwraps of a named library lookup keep its catalog value`() {
        val found = assertIs<CatalogLookup.Found>(
            resolver.lookupNamedExpression("catalog.findLibrary(\"junit\").get().get().get()"),
        )

        assertEquals("junit:junit", found.reference.entry.value)
    }

    @Test
    fun `a version lookup keeps its catalog value through repeated unwraps`() {
        val found = assertIs<CatalogLookup.Found>(resolver.lookupNamedExpression("catalog.findVersion(\"sdk\").get()"))
        val repeated = assertIs<CatalogLookup.Found>(
            resolver.lookupNamedExpression("catalog.findVersion(\"sdk\").get().get()"),
        )

        assertEquals("35", found.reference.entry.value)
        assertEquals("35", repeated.reference.entry.value)
    }
}
