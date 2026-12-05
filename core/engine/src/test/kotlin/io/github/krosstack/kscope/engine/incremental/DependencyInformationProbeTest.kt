package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.RecordingProducer
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.model.OwnershipKind
import kotlin.test.Test
import kotlin.test.assertEquals

class DependencyInformationProbeTest {
    @Test
    fun `the first external dependency invalidates unchanged source sets in a single module`() {
        TestWorkspace().use { workspace ->
            workspace.seedRepositoryId("dependency-information")
            workspace.write("settings.gradle.kts", "")
            workspace.write("build.gradle.kts", "")
            workspace.write("src/firstMain/kotlin/A.kt", "class A\n")
            workspace.write("src/secondMain/kotlin/B.kt", "fun use(a: A) = a\n")
            val producer = RecordingProducer("test.dependency-information", granularity = OwnershipKind.SOURCE_SET)
            val registry = coreRegistry(producer, providers = listOf(FirstExternalDependencyProvider()))
            workspace.engine(registry).use { engine ->
                engine.update()
                val expected = listOf("dependency-information//:@firstMain", "dependency-information//:@secondMain")
                assertEquals(expected, producer.producedKeys.sorted())
                producer.calls.clear()
                workspace.write("build.gradle.kts", "dependencies { implementation(\"example:library:1.0\") }\n")

                engine.update()

                assertEquals(expected, producer.producedKeys.sorted())
                engine.assertMatchesRebuild()
            }
        }
    }
}
