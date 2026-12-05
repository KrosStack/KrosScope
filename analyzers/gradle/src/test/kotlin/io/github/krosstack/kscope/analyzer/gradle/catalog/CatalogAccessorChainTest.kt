package io.github.krosstack.kscope.analyzer.gradle.catalog

import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CatalogAccessorChainTest {
    private val resolver = CatalogResolver(
        mapOf(
            "libs" to RegisteredCatalog(
                CatalogParser(
                    "libs",
                    ArtifactRef(RepositoryId("r"), RepoPath("gradle/libs.versions.toml")),
                    "[versions]\nsdk = \"35\"\n[libraries]\njunit = \"junit:junit:4.13.2\"\n" +
                        "junit-engine = \"org.junit:engine:1\"\n",
                ).parse().catalog,
                BuildRootId("r//"),
            ),
        ),
    )

    @Test
    fun `catalog values accept chains of value-preserving unwraps and property reads`() {
        val expressions = listOf(
            "libs.versions.sdk.get().toInteger()",
            "libs.versions.sdk.get(/* outer /* inner */ done */).toInt()",
            "libs.versions.sdk.get().get().toString().asProvider().orNull",
            "libs.versions.sdk.orNull.toInt()",
        )

        for (expression in expressions) {
            val found = assertIs<CatalogLookup.Found>(resolver.lookupExpression(expression))

            assertEquals("35", found.reference.entry.value)
        }
    }

    @Test
    fun `named lookups keep their catalog value through call and property chains`() {
        val found = assertIs<CatalogLookup.Found>(
            resolver.lookupNamedExpression("catalog.findLibrary(\"junit\").asProvider().get().orNull"),
        )
        val withArgument = assertIs<CatalogLookup.NotACatalog>(
            resolver.lookupNamedExpression("catalog.findLibrary(\"junit\").get().unfamiliarConversion(1)"),
        )

        assertEquals("junit:junit", found.reference.entry.value)
        assertEquals(CatalogLookup.NotACatalog, withArgument)
    }

    @Test
    fun `a longer catalog alias takes precedence over a shorter alias followed by properties`() {
        val found = assertIs<CatalogLookup.Found>(resolver.lookupExpression("libs.junit.engine.orNull"))
        val missing = assertIs<CatalogLookup.Missing>(resolver.lookupExpression("libs.missing.orNull"))

        assertEquals("org.junit:engine", found.reference.entry.value)
        assertEquals("missing.orNull", missing.accessor)
    }

    @Test
    fun `operators arguments and lambdas never yield an exact catalog value`() {
        val expressions = listOf(
            "libs.versions.sdk.get().toInt() + 1",
            "libs.versions.sdk.get().plus(1)",
            "libs.versions.sdk.map { 36 }",
            "catalog.findVersion(\"sdk\").get().plus(1)",
        )

        assertEquals(
            List(expressions.size) { CatalogLookup.NotACatalog },
            expressions.map { resolver.lookupExpression(it) },
        )
        assertEquals(
            List(expressions.size) { CatalogLookup.NotACatalog },
            expressions.map { resolver.lookupNamedExpression(it) },
        )
    }

    @Test
    fun `computations without arguments never yield an exact catalog value`() {
        val expressions = listOf(
            "libs.versions.sdk.get().toInt().dec()",
            "libs.versions.sdk.get().length",
            "libs.versions.sdk.get().reversed()",
            "libs.versions.sdk.get().unfamiliarConversion()",
            "libs.junit.get().module",
        )

        assertEquals(
            List(expressions.size) { CatalogLookup.NotACatalog },
            expressions.map { resolver.lookupExpression(it) },
        )
    }

    @Test
    fun `named lookups reject computations without arguments`() {
        val expressions = listOf(
            "catalog.findLibrary(\"junit\").get().unfamiliarConversion()",
            "catalog.findVersion(\"sdk\").get().length",
        )

        assertEquals(
            List(expressions.size) { CatalogLookup.NotACatalog },
            expressions.map { resolver.lookupNamedExpression(it) },
        )
    }
}
