package io.github.krosstack.kscope.service.analysis

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Scans a workspace whose convention plugin is a class of an included build, with the real analyzer worker for both
 * the build model and the sources: the module that applies it gets the plugin and the project dependency that the
 * class declares, and a reference from the module into the other one is resolved through that dependency.
 */
class ClassConventionIntegrationTest {
    private val sample = SampleWorkspace("classconv")
    private val feature = "feature/src/main/kotlin/classconv/feature/Feature.kt"

    @AfterTest
    fun cleanUp() {
        sample.close()
    }

    private fun GraphReader.dependencies() =
        relationships(RelationshipQuery(kinds = setOf(RelationKind.DEPENDS_ON), limit = Int.MAX_VALUE))

    private fun configureHelper(statements: String) {
        sample.write(
            "build-logic/convention/src/main/kotlin/AndroidDefaults.kt",
            """
            import org.gradle.api.Project
            import com.android.build.api.dsl.LibraryExtension

            fun Project.configureAndroid() {
                extensions.configure<LibraryExtension> {
                    $statements
                }
            }
            """.trimIndent(),
        )
        sample.write(
            "build-logic/convention/src/main/kotlin/FeaturePlugin.kt",
            """
            import org.gradle.api.Plugin
            import org.gradle.api.Project

            class FeaturePlugin : Plugin<Project> {
                override fun apply(target: Project) {
                    with(target) {
                        apply(plugin = "com.android.library")
                        configureAndroid()
                    }
                }
            }
            """.trimIndent(),
        )
    }

    private fun assertCompileSdk(expected: String?) {
        KrosScope.open(sample.root).use { service ->
            val scan = service.scan()
            val module = service.graph().structure().modules.single { it.path == ":feature" }
            assertEquals(expected, module.attributes["android.compileSdk"])
            val problems = scan.diagnostics.entries.filter {
                it.code == "gradle.static.value-not-analysed" && "compileSdk" in it.message
            }
            if (expected == null) {
                assertNull(module.attributes["android.compileSdk"])
                assertEquals(1, problems.size)
            } else {
                assertTrue(problems.isEmpty(), "$problems")
            }
        }
    }

    @Test
    fun `conflicting SDK values in a helper are unresolved in either order`() {
        listOf("compileSdkVersion(34)\ncompileSdk = 35", "compileSdk = 35\ncompileSdkVersion(34)").forEach {
            configureHelper(it)
            assertCompileSdk(null)
        }
    }

    @Test
    fun `equal SDK values in a helper resolve in either order, catalog calls included`() {
        sample.write("gradle/libs.versions.toml", "[versions]\nsdk = \"35\"\n")
        val catalog = "libs.versions.sdk.get().toInt()"
        listOf(
            "compileSdkVersion(35)\ncompileSdk = 35",
            "compileSdk = 35\ncompileSdkVersion(35)",
            "compileSdkVersion($catalog)\ncompileSdk = $catalog",
        ).forEach {
            configureHelper(it)
            assertCompileSdk("35")
        }
    }

    @Test
    fun `a direct SDK assignment after a setter wins`() {
        sample.write(
            "feature/build.gradle.kts",
            "plugins { id(\"com.android.library\") }\nandroid {\ncompileSdkVersion(34)\ncompileSdk = 35\n}",
        )
        assertCompileSdk("35")
    }

    @Test
    fun `a direct SDK setter after an assignment wins`() {
        sample.write(
            "feature/build.gradle.kts",
            "plugins { id(\"com.android.library\") }\nandroid {\ncompileSdk = 35\ncompileSdkVersion(34)\n}",
        )
        assertCompileSdk("34")
    }

    @Test
    fun `the module that applies a plugin class gets what the class applies and declares`() {
        KrosScope.open(sample.root).use { service ->
            val scan = service.scan()
            assertEquals(0, scan.diagnostics.errors, "${scan.diagnostics.entries}")
            val graph = service.graph()
            val module = graph.structure().modules.single { it.path == ":feature" }
            assertEquals(listOf("classconv.feature", "org.jetbrains.kotlin.jvm"), module.plugins)
            assertEquals(Certainty.HEURISTIC, module.certainty)
            val edge = graph.dependencies().single { (it.from as? NodeRef.OfModule)?.id == module.id }
            assertEquals("implementation", edge.attributes["configuration"])
            val target = (edge.resolution as Resolution.Resolved).target as NodeRef.OfModule
            assertTrue(target.id.value.endsWith("//:core"), target.id.value)
        }
    }

    @Test
    fun `a reference into the module the class depends on is resolved`() {
        KrosScope.open(sample.root).use { service ->
            service.scan()
            val graph = service.graph()
            val targets = graph.relationships(RelationshipQuery(limit = Int.MAX_VALUE))
                .filter { it.site?.artifact?.path?.value == feature }
                .mapNotNull { (it.resolution as? Resolution.Resolved)?.target as? NodeRef.OfSymbol }
                .mapNotNull { graph.symbol(it.id)?.qualifiedName }
            assertTrue("classconv.core.Greeter" in targets, "$targets")
        }
    }
}
