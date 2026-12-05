package io.github.krosstack.kscope.analyzer.compose

import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.spi.AnalysisUnit
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.WorkspaceFiles

internal class ResourceReadFixture {
    val path = "ui/shared/src/commonMain/composeResources/values/strings.xml"
    val tree = ComposeTree(
        ModuleSpec(attributes = mapOf("compose.resources.packageOfResClass" to "sample.resources")),
        mapOf(path to "<resources><string name=\"app_name\">App</string></resources>"),
    )

    fun request(files: WorkspaceFiles, kind: OwnershipKind): ProduceRequest {
        val artifact = tree.artifact(path)
        val sourceSet = tree.model.sourceSets.single { it.id == artifact.sourceSet }
        val key = if (kind == OwnershipKind.MODULE) tree.module.id.value else path
        val unit = AnalysisUnit(OwnershipUnit(kind, key), listOf(artifact), sourceSet, tree.module)
        return ProduceRequest(listOf(unit), tree.model, files, emptyList(), artifacts = tree.artifacts)
    }
}
