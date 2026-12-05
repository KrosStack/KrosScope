package io.github.krosstack.kscope.analyzer.compose.res

import io.github.krosstack.kscope.analyzer.compose.ComposeArtifactTypes
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.spi.AnalysisUnit
import io.github.krosstack.kscope.spi.AnalyzerCapability
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.ProducerDescriptor
import io.github.krosstack.kscope.spi.SurfaceSynthesizer
import io.github.krosstack.kscope.spi.SynthesisResult
import io.github.krosstack.kscope.spi.SyntheticSource

/**
 * Makes the Kotlin stub of the resource class `Res` for each module that applies the Compose Multiplatform plugin and
 * has resources, from the naming rules of the plugin, so that `Res.string.app_name` binds. The package is the one the
 * build sets or, failing that, the one the plugin derives, which is only a heuristic. The unit is the module: the stub
 * depends on its resource files and its build definition only.
 */
internal class ComposeResSynthesizer : SurfaceSynthesizer {
    override val descriptor = ProducerDescriptor(
        producer = ProducerRef("kscope.compose.res", "0.1.5"),
        consumes = ComposeArtifactTypes.all,
        capabilities = setOf(AnalyzerCapability.DECLARATIONS),
        granularity = OwnershipKind.MODULE,
    )

    override fun synthesize(request: ProduceRequest, sink: FactSink): SynthesisResult {
        val incomplete = mutableSetOf<OwnershipUnit>()
        val sources = request.units.associate { unit ->
            val module = unit.module
            if (module == null || COMPOSE_PLUGIN_ID !in module.plugins) {
                unit.owner to emptyList()
            } else {
                val outcome = outcomeOf(module, unit, request)
                sink.accept(FactBatch(descriptor.producer, unit.owner, Fingerprint(""), outcome.facts))
                if (outcome.incomplete) incomplete += unit.owner
                unit.owner to listOfNotNull(outcome.source)
            }
        }
        return SynthesisResult(sources, incomplete)
    }

    private fun outcomeOf(module: Module, unit: AnalysisUnit, request: ProduceRequest): Outcome {
        val unresolved = unresolvedSettings(module)
        val pkg = ResPackages.of(module)
        val host = ResHost.of(request.model.sourceSets.filter { it.module == module.id })
        return when {
            unresolved.isNotEmpty() -> skipped(
                module,
                "setting-unresolved",
                "the build computes these settings: ${unresolved.sorted().joinToString()}",
            )

            pkg == null -> skipped(module, "package-unusable", "its resource package is no Kotlin package")

            host == null -> skipped(module, "no-source-set", "it has no main source set to declare the class in")

            else -> {
                val reader = DefinitionReader(request)
                val definitions = reader.definitionsOf(module, unit)
                val made = made(ResPlanner.plan(module, pkg, host, definitions))
                Outcome(
                    made.facts + reader.unreadable.map(::unreadable),
                    made.source,
                    incomplete = reader.unreadable.isNotEmpty(),
                )
            }
        }
    }

    private fun unresolvedSettings(module: Module): Set<String> {
        val settings = setOf(PACKAGE_ATTRIBUTE, PUBLIC_ATTRIBUTE) +
            if (PACKAGE_ATTRIBUTE in module.attributes) emptySet() else setOf(GROUP_ATTRIBUTE)
        return module.unresolvedSettings.keys.intersect(settings)
    }

    private fun made(plan: ResPlan): Outcome {
        val source = SyntheticSource(
            virtualPath = "compose-res/${plan.pkg.name.replace('.', '/')}/Res.kt",
            language = "kotlin",
            text = ResStubText.render(plan),
            sourceSet = plan.host.id,
            generator = RES_GENERATOR,
        )
        val skipped = plan.skippedNames.takeIf { it > 0 }
            ?.let { note(plan.module, "name-skipped", "$it resource names are no Kotlin names and have no accessor") }
        return Outcome(ResFacts(plan).facts() + listOfNotNull(skipped), source)
    }

    private fun skipped(module: Module, code: String, reason: String) =
        Outcome(listOf(note(module, code, "$reason; no Res class is made")), null)

    private fun note(module: Module, code: String, message: String) = Fact.OfDiagnostic(
        Diagnostic(DiagnosticSeverity.INFO, ReasonCode("compose.res.$code"), "${module.path}: $message.", null),
    )

    private fun unreadable(artifact: Artifact) = Fact.OfDiagnostic(
        Diagnostic(
            DiagnosticSeverity.ERROR,
            ReasonCode("compose.res.unreadable"),
            "${artifact.ref.path.value}: it could not be read; resource synthesis is incomplete.",
            null,
        ),
    )

    private class Outcome(val facts: List<Fact>, val source: SyntheticSource?, val incomplete: Boolean = false)
}
