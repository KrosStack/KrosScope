package io.github.krosstack.kscope.analyzer.gradle.mapping

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import kotlin.test.Test
import kotlin.test.assertEquals

class ConfigurationScopesTest {
    private val module = ModuleId("r//:lib")

    private fun sourceSet(name: String) = SourceSet(
        id = SourceSetId("${module.value}@$name"),
        module = module,
        name = name,
        role = SourceSetRole.MAIN,
        dependsOn = emptyList(),
        roots = emptyList(),
        targets = emptyList(),
        variants = emptyList(),
        evidenceClass = EvidenceClass.BUILD_MODEL,
        certainty = Certainty.EXACT,
    )

    private val sourceSets = listOf("main", "test", "debug", "release", "jvmMain", "commonMain").map(::sourceSet)

    private fun scopeOf(configuration: String) =
        ConfigurationScopes.sourceSetOf(configuration, sourceSets)?.value?.substringAfter('@')

    @Test
    fun `processor configurations belong to the source set they are declared for`() {
        val scopes = listOf("kaptDebug", "kspDebug", "testAnnotationProcessor", "debugAnnotationProcessor", "kaptTest")
            .associateWith(::scopeOf)

        assertEquals(
            mapOf(
                "kaptDebug" to "debug",
                "kspDebug" to "debug",
                "testAnnotationProcessor" to "test",
                "debugAnnotationProcessor" to "debug",
                "kaptTest" to "test",
            ),
            scopes,
        )
    }

    @Test
    fun `a kotlin multiplatform target processor belongs to the main source set of the target`() {
        assertEquals("jvmMain", scopeOf("kspJvm"))
    }

    @Test
    fun `the common metadata processor belongs to the common main source set`() {
        assertEquals("commonMain", scopeOf("kspCommonMainMetadata"))
    }

    @Test
    fun `the unqualified processor configurations are not scoped to a source set`() {
        assertEquals(listOf(null, null, null), listOf("kapt", "ksp", "annotationProcessor").map(::scopeOf))
    }
}
