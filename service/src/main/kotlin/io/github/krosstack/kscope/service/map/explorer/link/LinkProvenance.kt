package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.dependency.ModuleDependencyKind
import io.github.krosstack.kscope.diagram.dependency.moduleDependencyKind
import io.github.krosstack.kscope.diagram.relation.SummedLink
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex

internal class LinkProvenance(index: ExplorerIndex) {
    private val sourceSets = index.data.facts?.structure?.sourceSets.orEmpty().associateBy { it.id }
    private val testCode = index.testCode

    fun fromUsingEnd(link: Relationship): SummedLink = SummedLink(
        kind = link.kind,
        subKind = link.subKind,
        dependencyKind = dependencyKind(link),
        isFromTests = testCode.isTest(link.from, link.scope.sourceSet),
    )

    fun isPeerTestCode(link: Relationship, direction: LinkDirection): Boolean =
        if (link.kind == RelationKind.DEPENDS_ON) {
            dependencyKind(link) == ModuleDependencyKind.TEST
        } else {
            when (direction) {
                LinkDirection.INCOMING -> testCode.isTest(link.from, link.scope.sourceSet)

                LinkDirection.OUTGOING -> (link.resolution as? Resolution.Resolved)?.target?.let {
                    testCode.isTest(it, null)
                } == true
            }
        }

    private fun dependencyKind(link: Relationship): ModuleDependencyKind? = if (link.kind == RelationKind.DEPENDS_ON) {
        moduleDependencyKind(link, sourceSets[link.scope.sourceSet])
    } else {
        null
    }
}
