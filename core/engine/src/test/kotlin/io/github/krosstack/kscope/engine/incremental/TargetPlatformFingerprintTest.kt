package io.github.krosstack.kscope.engine.incremental

import io.github.krosstack.kscope.engine.RecordingProducer
import io.github.krosstack.kscope.engine.TestWorkspace
import io.github.krosstack.kscope.engine.assertMatchesRebuild
import io.github.krosstack.kscope.engine.build.StructuralBuildModelProvider
import io.github.krosstack.kscope.engine.coreRegistry
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.Platform
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.Target
import io.github.krosstack.kscope.model.TargetId
import io.github.krosstack.kscope.spi.BuildModelProvider
import io.github.krosstack.kscope.spi.BuildModelRequest
import io.github.krosstack.kscope.spi.BuildModelResult
import kotlin.test.Test
import kotlin.test.assertTrue

private const val SCRIPT = "a/build.gradle.kts"

/** The structural model whose one target, named `backend`, takes its platform from the build script of `:a`. */
private class PlatformFromScriptProvider : BuildModelProvider {
    override val producer = ProducerRef("test.platform-from-script", "1")
    override val requiresTrust = false

    override fun provide(request: BuildModelRequest): BuildModelResult {
        val structural = StructuralBuildModelProvider().provide(request) as? BuildModelResult.Provided
            ?: return BuildModelResult.NotApplicable
        val script = request.artifacts.single { it.ref.path.value == SCRIPT }
        val platform = Platform.valueOf(String(request.files.read(script.ref)).trim())
        val model = structural.model
        val module = model.modules.single { it.path == ":a" }
        val target = Target(TargetId("${module.id.value}#target/backend"), module.id, "backend", platform)
        val sourceSets = model.sourceSets.map {
            if (it.module == module.id) it.copy(targets = listOf(target.id)) else it
        }
        return structural.copy(model = model.copy(targets = listOf(target), sourceSets = sourceSets))
    }
}

class TargetPlatformFingerprintTest {
    private val producer = RecordingProducer("by-source-set", granularity = OwnershipKind.SOURCE_SET)

    @Test
    fun `a source set is produced again when its target changes platform and keeps its name`() =
        TestWorkspace().use { workspace ->
            workspace.write("settings.gradle.kts", "include(\":a\")\n")
            workspace.write(SCRIPT, "JVM\n")
            workspace.write("a/src/main/kotlin/A.kt", "class A\n")
            val registry = coreRegistry(producer, providers = listOf(PlatformFromScriptProvider()))
            workspace.engine(registry).use { engine ->
                engine.update()
                producer.calls.clear()

                workspace.write(SCRIPT, "JS\n")
                engine.update()

                assertTrue(producer.producedKeys.any { it.endsWith("a@main") }, "${producer.producedKeys}")
                engine.assertMatchesRebuild()
            }
        }
}
