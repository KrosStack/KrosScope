package io.github.krosstack.kscope.analyzer.android.rclass

import io.github.krosstack.kscope.analyzer.android.modules.ModuleGraph
import io.github.krosstack.kscope.analyzer.android.resources.ResourceFileReader
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.BuildModel
import io.github.krosstack.kscope.spi.SyntheticSource
import io.github.krosstack.kscope.spi.WorkspaceFiles

internal class RClassModuleBuilder(
    private val model: BuildModel,
    files: WorkspaceFiles,
    reader: ResourceFileReader,
    artifacts: List<Artifact>,
    onUnreadable: (Artifact) -> Unit,
) {
    private val resources: Map<ModuleId, List<OwnedDefinition>> =
        ModuleResources(reader, files, onUnreadable).definitionsByModule(artifacts, model)
    private val options = RClassOptions(files, artifacts, model.buildRoots, onUnreadable)
    private val graph = ModuleGraph(model.sourceSets, model.dependencies, model.variants)

    fun outcomeOf(module: Module): RClassOutcome? {
        val own = resources[module.id].orEmpty()
        if (own.isEmpty() && module.androidNamespace == null) return null
        val visible = own + dependencyResources(module)
        val namespace = module.androidNamespace?.takeIf(JavaNames::isPackage)
        val host = StubHost.of(model.sourceSets.filter { it.module == module.id }, model.targets)
        return when {
            visible.isEmpty() -> null
            namespace == null -> skipped(module, NAMESPACE_UNKNOWN, "it has resources but no usable Android namespace")
            host == null -> skipped(module, NO_SOURCE_SET, "it has no main source set to declare the class in")
            else -> made(RClassPlanner.plan(module, namespace, host, visible))
        }
    }

    private fun dependencyResources(module: Module): List<OwnedDefinition> =
        when (options.transitivity(module.buildRoot)) {
            RClassTransitivity.TRANSITIVE -> graph.closure(module.id).flatMap { resources[it].orEmpty() }
            RClassTransitivity.NON_TRANSITIVE, RClassTransitivity.UNRESOLVED -> emptyList()
        }

    private fun made(plan: RClassPlan): RClassOutcome {
        val source = SyntheticSource(
            virtualPath = "android-r/${plan.namespace.replace('.', '/')}/R.java",
            language = "java",
            text = JavaStubText.render(plan),
            sourceSet = plan.host.id,
            generator = R_GENERATOR,
        )
        val skipped = plan.skippedNames.takeIf { it > 0 }?.let {
            note(plan.module, NAME_SKIPPED, "$it resource names are not valid Java names and have no R field")
        }
        return RClassOutcome(RClassFacts(plan).facts() + listOfNotNull(skipped), source)
    }

    private fun skipped(module: Module, code: String, reason: String) =
        RClassOutcome(listOf(note(module, code, "$reason; no R class is made")), null)

    private fun note(module: Module, code: String, message: String) = Fact.OfDiagnostic(
        Diagnostic(DiagnosticSeverity.INFO, ReasonCode(code), "${module.path}: $message.", null),
    )

    private companion object {
        const val NAMESPACE_UNKNOWN = "android.r.namespace-unknown"
        const val NO_SOURCE_SET = "android.r.no-source-set"
        const val NAME_SKIPPED = "android.r.name-skipped"
    }
}
