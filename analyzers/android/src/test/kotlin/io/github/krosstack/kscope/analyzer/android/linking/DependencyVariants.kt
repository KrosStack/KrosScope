package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.spi.BuildModel

internal object DependencyVariants {
    fun extraDimensionModel(): BuildModel {
        val base = model(listOf("free"))
        val appVariants = base.variants.filter { it.module == DroidModel.moduleId(":app") }.associate { variant ->
            val name = variant.name.replace("free", "freeMinApi")
            variant.id to variant.copy(
                id = VariantId("${variant.module.value}#variant/$name"),
                name = name,
                flavors = listOf("free", "minApi"),
            )
        }
        return base.copy(
            variants = base.variants.map { appVariants[it.id] ?: it },
            sourceSets = base.sourceSets.map { sourceSet ->
                sourceSet.copy(variants = sourceSet.variants.map { appVariants[it]?.id ?: it })
            },
        )
    }

    fun model(flavors: List<String> = emptyList(), dependencyFlavors: List<String> = flavors): BuildModel {
        val base = DroidModel.standard(flavors = flavors)
        val main = base.sourceSets.single { it.id == DroidModel.sourceSetId(":lib", "main") }
        val variants = DroidModel.standard(flavors = dependencyFlavors).variants.map {
            it.copy(id = VariantId("${main.module.value}#variant/${it.name}"), module = main.module)
        }
        val sourceSets = listOf("debug", "release").map { name ->
            main.copy(
                id = DroidModel.sourceSetId(":lib", name),
                name = name,
                roots = main.roots.map {
                    it.copy(directory = RepoPath(it.directory.value.replace("/main/", "/$name/")))
                },
                variants = variants.filter { it.buildType == name }.map { it.id },
            )
        }
        return base.copy(
            sourceSets = base.sourceSets.filter { it.id != main.id } +
                main.copy(variants = variants.map { it.id }) + sourceSets,
            variants = base.variants + variants,
            dependencies = listOf(dependency(":app", ":lib")),
        )
    }

    fun dependency(from: String, to: String, sourceSet: SourceSetId? = null): Relationship = Relationship(
        from = NodeRef.OfModule(DroidModel.moduleId(from)),
        kind = RelationKind.DEPENDS_ON,
        subKind = null,
        resolution = Resolution.Resolved(NodeRef.OfModule(DroidModel.moduleId(to)), Certainty.EXACT),
        evidenceClass = EvidenceClass.BUILD_MODEL,
        site = null,
        scope = Scope(sourceSet = sourceSet),
    )
}
