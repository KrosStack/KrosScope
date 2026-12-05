package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.fileOf
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf

internal class UsesBorderFixture {
    private val modules = listOf(
        ":imports",
        ":declared",
        ":target",
        ":internal:one",
        ":internal:two",
        ":nested:deep:module",
    ).associateWith { moduleOf(it, it.drop(1).replace(':', '/')) }
    private val sources = modules.mapValues { sourceSetOf(it.value, "main") }
    private val imports = artifactAt("imports/main/Import.kt", sources.getValue(":imports"))
    private val target = artifactAt("target/main/Target.kt", sources.getValue(":target"))
    private val one = artifactAt("internal/one/main/One.kt", sources.getValue(":internal:one"))
    private val two = artifactAt("internal/two/main/Two.kt", sources.getValue(":internal:two"))
    private val nested = artifactAt("nested/deep/module/main/a/b/Nested.kt", sources.getValue(":nested:deep:module"))
    private val local = artifactAt("nested/deep/module/main/Local.kt", sources.getValue(":nested:deep:module"))

    fun map(): WorkspaceMap = WorkspaceMapBuilder(
        sampleFacts().copy(
            structure = structureOf(modules.values.toList(), sources.values.toList()),
            artifacts = listOf(imports, target, one, two, nested, local, artifactAt("Root.kt")),
            symbols = emptyList(),
            relationships = listOf(
                edge(fileOf(imports.ref.path.value), fileOf(target.ref.path.value), RelationKind.IMPORTS),
                edge(
                    NodeRef.OfModule(modules.getValue(":declared").id),
                    NodeRef.OfModule(modules.getValue(":target").id),
                    RelationKind.DEPENDS_ON,
                ),
                edge(fileOf(one.ref.path.value), fileOf(two.ref.path.value)),
                edge(fileOf(nested.ref.path.value), fileOf(local.ref.path.value)),
                edge(fileOf("Root.kt"), fileOf(target.ref.path.value)),
            ),
        ),
    ).build()
}
