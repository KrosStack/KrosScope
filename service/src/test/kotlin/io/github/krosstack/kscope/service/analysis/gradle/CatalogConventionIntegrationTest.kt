package io.github.krosstack.kscope.service.analysis.gradle

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.analysis.SampleWorkspace
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CatalogConventionIntegrationTest {
    @Test
    fun `a convention plugin resolves a library through the typed catalogs extension`() {
        val receivers = listOf(
            "extensions.getByType<VersionCatalogsExtension>()",
            "project.extensions.getByType<VersionCatalogsExtension>()",
            "getByType<VersionCatalogsExtension>()",
            "the<VersionCatalogsExtension>()",
            "extensions.getByType<org.gradle.api.artifacts.VersionCatalogsExtension>()",
            "extensions.getByType(VersionCatalogsExtension::class.java)",
            "the(VersionCatalogsExtension::class)",
            "extensions.getByType<Catalogs>()",
            "extensions.getByType<Other>()",
        )
        receivers.forEach { receiver ->
            assertEquals(
                Resolution.Resolved(NodeRef.OfExternal("maven:junit:junit"), Certainty.HEURISTIC),
                dependency(receiver),
                receiver,
            )
        }
    }

    @Test
    fun `a computed alias is never resolved whatever names the catalog`() {
        listOf("\"ju\" + \"nit\"", "alias").forEach { alias ->
            assertFalse(lookup("extensions.getByType<VersionCatalogsExtension>()", alias) is Resolution.Resolved, alias)
        }
    }

    private fun dependency(receiver: String): Resolution? = lookup(receiver, "\"junit\"")

    private fun lookup(receiver: String, alias: String): Resolution? = SampleWorkspace("classconv").use { sample ->
        sample.write("gradle/libs.versions.toml", "[libraries]\njunit = \"junit:junit:4.13.2\"\n")
        sample.write(
            "build-logic/convention/src/main/kotlin/FeaturePlugin.kt",
            """
            import org.gradle.api.Plugin
            import org.gradle.api.Project
            import org.gradle.api.artifacts.VersionCatalogsExtension
            import org.gradle.api.artifacts.VersionCatalogsExtension as Catalogs

            class FeaturePlugin : Plugin<Project> {
                override fun apply(target: Project) {
                    with(target) {
                        val libs = $receiver.named("libs")
                        dependencies { add("implementation", libs.findLibrary($alias).get()) }
                    }
                }
            }
            """.trimIndent(),
        )
        KrosScope.open(sample.root).use { service ->
            service.scan()
            val graph = service.graph()
            val module = graph.structure().modules.single { it.path == ":feature" }
            val edge = graph.relationships(RelationshipQuery(kinds = setOf(RelationKind.DEPENDS_ON)))
                .singleOrNull { it.from == NodeRef.OfModule(module.id) }
            edge?.let { assertEquals("implementation", it.attributes["configuration"]) }
            if (edge?.resolution is Resolution.Resolved) assertEquals("4.13.2", edge.attributes["version"])
            edge?.resolution
        }
    }
}
