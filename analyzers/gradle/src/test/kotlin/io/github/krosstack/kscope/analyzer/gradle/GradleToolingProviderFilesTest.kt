package io.github.krosstack.kscope.analyzer.gradle

import io.github.krosstack.kscope.analyzer.gradle.tooling.FetchOutcome
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.BuildModel
import io.github.krosstack.kscope.spi.BuildModelResult
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class GradleToolingProviderFilesTest {
    private val workspace = ProviderWorkspace()

    @AfterTest
    fun cleanUp() {
        workspace.close()
    }

    private fun slashed(path: java.nio.file.Path) = path.toString().replace('\\', '/')

    private fun multiplatformDocument(directory: String, root: String) =
        "[{\"schema\":1,\"path\":\":res\",\"dir\":\"$directory\",\"buildDir\":\"$directory/build\"," +
            "\"build\":{\"name\":\"space\",\"rootDir\":\"$root\"}," +
            "\"plugins\":[\"org.jetbrains.kotlin.multiplatform\"]," +
            "\"kotlin\":{\"sourceSets\":[{\"name\":\"commonMain\",\"kotlinDirs\":[],\"resourceDirs\":[]," +
            "\"dependsOn\":[]}],\"targets\":[]}}]"

    @Test
    fun `a source set that has only a conventional generator directory is kept`() {
        workspace.write("settings.gradle.kts", "include(\":res\")")
        workspace.write("res/build.gradle.kts", "")
        workspace.write("res/src/commonMain/composeResources/values/strings.xml", "<resources/>")
        val document = multiplatformDocument(slashed(workspace.root.resolve("res")), slashed(workspace.root))
        workspace.outcome = { FetchOutcome.Fetched(document) }

        val provided = assertIs<BuildModelResult.Provided>(workspace.provide())

        val roots = provided.model.sourceSets.single { it.name == "commonMain" }.roots
        assertEquals(
            listOf("res/src/commonMain/composeResources" to "compose.resources"),
            roots.map { it.directory.value to it.kind.value },
        )
    }

    @Test
    fun `a script the companion could not analyse is reported with the facts it supplies`() {
        val unread = Diagnostic(DiagnosticSeverity.WARNING, ReasonCode("gradle.static.script-not-analysed"), "x", null)
        val inferred = Diagnostic(DiagnosticSeverity.INFO, ReasonCode("gradle.static.layout-inferred"), "y", null)
        val emptyModel = BuildModel(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        val companion = FakeFactsProvider(BuildModelResult.Provided(emptyModel, listOf(unread, inferred)))
        ProviderWorkspace(companion).use { withFacts ->
            withFacts.givenSimpleBuild()

            val provided = assertIs<BuildModelResult.Provided>(withFacts.provide())

            assertEquals(listOf(unread), provided.diagnostics)
        }
    }
}
