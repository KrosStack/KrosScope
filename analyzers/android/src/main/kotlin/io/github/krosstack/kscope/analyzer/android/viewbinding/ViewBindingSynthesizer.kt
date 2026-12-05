package io.github.krosstack.kscope.analyzer.android.viewbinding

import io.github.krosstack.kscope.analyzer.android.AndroidArtifactTypes
import io.github.krosstack.kscope.analyzer.android.ResourceLocations
import io.github.krosstack.kscope.analyzer.android.note
import io.github.krosstack.kscope.analyzer.android.rclass.JavaNames
import io.github.krosstack.kscope.model.Artifact
import io.github.krosstack.kscope.model.DiagnosticSeverity
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.FactBatch
import io.github.krosstack.kscope.model.Fingerprint
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.OwnershipKind
import io.github.krosstack.kscope.model.OwnershipUnit
import io.github.krosstack.kscope.model.ProducerRef
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.spi.AnalysisUnit
import io.github.krosstack.kscope.spi.AnalyzerCapability
import io.github.krosstack.kscope.spi.FactSink
import io.github.krosstack.kscope.spi.ProduceRequest
import io.github.krosstack.kscope.spi.ProducerDescriptor
import io.github.krosstack.kscope.spi.SurfaceSynthesizer
import io.github.krosstack.kscope.spi.SynthesisResult
import io.github.krosstack.kscope.spi.SyntheticSource
import java.io.IOException

internal const val VIEW_BINDING_FEATURE = "android.buildFeatures.viewBinding"

/**
 * Makes the Java stub of the binding class of each layout of the modules that turn view binding on, from the naming
 * rules of the Android Gradle plugin, so that `ActivityMainBinding.inflate(...)` and `binding.title` bind. All the
 * configurations of a layout in one source set make one class there. The unit is the module: the stubs depend on its
 * layouts and its build definition only.
 */
internal class ViewBindingSynthesizer : SurfaceSynthesizer {
    override val descriptor = ProducerDescriptor(
        producer = ProducerRef("kscope.android.view-binding", "0.1.6"),
        consumes = setOf(AndroidArtifactTypes.layout),
        capabilities = setOf(AnalyzerCapability.DECLARATIONS),
        granularity = OwnershipKind.MODULE,
    )

    private val reader = LayoutViewReader()

    override fun synthesize(request: ProduceRequest, sink: FactSink): SynthesisResult {
        val incomplete = mutableSetOf<OwnershipUnit>()
        val sources = request.units.associate { unit ->
            val module = unit.module
            if (module == null || module.attributes[VIEW_BINDING_FEATURE] != "true") {
                unit.owner to emptyList()
            } else {
                val outcome = outcomeOf(module, unit, request)
                sink.accept(FactBatch(descriptor.producer, unit.owner, Fingerprint(""), outcome.facts))
                if (outcome.incomplete) incomplete += unit.owner
                unit.owner to outcome.sources
            }
        }
        return SynthesisResult(sources, incomplete)
    }

    private class Outcome(val facts: List<Fact>, val sources: List<SyntheticSource>, val incomplete: Boolean = false)

    private fun outcomeOf(module: Module, unit: AnalysisUnit, request: ProduceRequest): Outcome {
        val namespace = module.androidNamespace?.takeIf(JavaNames::isPackage)
        if (namespace == null) return Outcome(listOf(unusable(module)), emptyList())
        val failures = mutableListOf<Fact>()
        val files = unit.artifacts.mapNotNull { readFile(it, request) { failures += unreadable(module, it) } }
        val bindable = files.mapNotNull { file ->
            (file.layout as? ReadLayout.Bindable)?.let {
                LayoutFile(file.sourceSet, file.name, it.views, file.qualifiers)
            }
        }
        val known = bindable.map { it.name }
            .filter { JavaNames.isIdentifier(BindingNames.classNameOf(it)) }.toSet()
        val variants = request.model.variants.filter { it.module == module.id }
        val plans = bindable.groupBy { it.sourceSet }.entries.sortedBy { it.key.id.value }.map { (host, layouts) ->
            BindingPlanner(module, namespace, host, variants).plan(layouts, known, bindable)
        }
        val classes = plans.flatMap { it.classes }
        val skipped = files.map { it.sourceSet.id to it.name }.distinct().size - classes.size
        val facts = plans.flatMap { plan -> plan.classes.flatMap { BindingFacts(plan, it).facts() } } +
            notes(module, classes, skipped) + failures.distinct()
        val sources = plans.flatMap { plan -> plan.classes.map { sourceOf(plan, it) } }
        return Outcome(
            facts,
            sources.sortedWith(compareBy({ it.virtualPath }, { it.sourceSet.value })),
            incomplete = failures.isNotEmpty(),
        )
    }

    private fun readFile(artifact: Artifact, request: ProduceRequest, onUnreadable: () -> Unit): ReadLayoutFile? {
        val sourceSet = artifact.sourceSet?.let { sourceSetOf(it, request) }?.takeIf { it.role == SourceSetRole.MAIN }
        val location = ResourceLocations.of(artifact.ref.path.value)?.takeIf { it.isXml }
        if (sourceSet == null || location == null) return null
        return try {
            val layout = reader.read(request.files.read(artifact.ref))
            ReadLayoutFile(sourceSet, location.baseName, layout, location.qualifiers)
        } catch (_: IOException) {
            onUnreadable()
            null
        }
    }

    private fun sourceSetOf(id: SourceSetId, request: ProduceRequest): SourceSet? =
        request.model.sourceSets.firstOrNull { it.id == id }

    private fun sourceOf(plan: BindingPlan, binding: BindingClass) = SyntheticSource(
        virtualPath = "android-viewbinding/${plan.packageName.replace('.', '/')}/${binding.name}.java",
        language = "java",
        text = BindingStubText.render(plan.packageName, binding),
        sourceSet = plan.host.id,
        generator = VIEW_BINDING_GENERATOR,
    )

    private fun unusable(module: Module) = module.note(
        DiagnosticSeverity.INFO,
        "android.viewbinding.namespace-unknown",
        "view binding is on but the module has no usable Android namespace; no binding classes are made",
    )

    private fun unreadable(module: Module, artifact: Artifact) = module.note(
        DiagnosticSeverity.ERROR,
        "android.viewbinding.unreadable",
        "${artifact.ref.path.value} could not be read; binding synthesis is incomplete",
    )

    private fun notes(module: Module, classes: List<BindingClass>, skippedLayouts: Int): List<Fact> {
        val skippedFields = classes.sumOf { it.skippedFields }
        return listOfNotNull(
            skippedLayouts.takeIf { it > 0 }?.let {
                module.note(
                    DiagnosticSeverity.INFO,
                    "android.viewbinding.layout-skipped",
                    "$it layouts have no binding class: they are ignored, are data binding layouts or have names " +
                        "that are no Java names",
                )
            },
            skippedFields.takeIf { it > 0 }?.let {
                module.note(
                    DiagnosticSeverity.INFO,
                    "android.viewbinding.field-skipped",
                    "$it ids have no field because their names are no Java names or repeat another",
                )
            },
        )
    }
}
