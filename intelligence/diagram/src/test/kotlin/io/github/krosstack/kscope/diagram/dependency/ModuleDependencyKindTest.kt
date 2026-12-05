package io.github.krosstack.kscope.diagram.dependency

import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class ModuleDependencyKindTest {
    private val fixture = DependencyWorld()

    @Test
    fun `camel case test words classify test configurations`() {
        for (configuration in listOf("testImplementation", "androidTestImplementation", "testFixturesApi", "kspTest")) {
            val dependency = fixture.declare(configuration = configuration)
            assertEquals(ModuleDependencyKind.TEST, moduleDependencyKind(dependency))
        }
    }

    @Test
    fun `configurations without a test word are production`() {
        val configurations = listOf(
            "implementation",
            "api",
            "baselineProfile",
            "lintChecks",
            "latestApi",
            "contestImplementation",
        )
        for (configuration in configurations) {
            assertEquals(
                ModuleDependencyKind.PRODUCTION,
                moduleDependencyKind(fixture.declare(configuration = configuration)),
            )
        }
    }

    @Test
    fun `no source set and no configuration means production`() {
        assertEquals(ModuleDependencyKind.PRODUCTION, moduleDependencyKind(fixture.declare()))
    }

    @Test
    fun `every test source set role classifies a test dependency`() {
        for (role in listOf(SourceSetRole.UNIT_TEST, SourceSetRole.INSTRUMENTED_TEST, SourceSetRole.TEST_FIXTURES)) {
            val sourceSet = fixture.sourceSet(role)
            val dependency = fixture.declare(configuration = "implementation", sourceSet = sourceSet.id)
            assertEquals(ModuleDependencyKind.TEST, moduleDependencyKind(dependency, sourceSet))
        }
    }

    @Test
    fun `a main source set overrides a test configuration name`() {
        val sourceSet = fixture.sourceSet(SourceSetRole.MAIN)
        val dependency = fixture.declare(configuration = "testImplementation", sourceSet = sourceSet.id)
        assertEquals(ModuleDependencyKind.PRODUCTION, moduleDependencyKind(dependency, sourceSet))
    }

    @Test
    fun `an unknown or mismatched source set does not fall back to configuration`() {
        val dependency = fixture.declare(configuration = "testImplementation", sourceSet = SourceSetId("unknown"))
        assertEquals(ModuleDependencyKind.PRODUCTION, moduleDependencyKind(dependency))
        val otherSourceSet = fixture.sourceSet(SourceSetRole.UNIT_TEST)
        assertEquals(ModuleDependencyKind.PRODUCTION, moduleDependencyKind(dependency, otherSourceSet))
    }
}
