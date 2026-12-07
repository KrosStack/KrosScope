package io.github.krosstack.kscope.diagram.dependency

import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetRole

private val testRoles = setOf(SourceSetRole.UNIT_TEST, SourceSetRole.INSTRUMENTED_TEST, SourceSetRole.TEST_FIXTURES)
private val configurationWords = Regex("[A-Z]?[a-z]+|[A-Z]+(?![a-z])")

public fun moduleDependencyKind(dependency: Relationship, sourceSet: SourceSet? = null): ModuleDependencyKind {
    val sourceSetId = dependency.scope.sourceSet
    val isTest = if (sourceSetId == null) {
        configurationWords.findAll(dependency.attributes["configuration"].orEmpty())
            .any { it.value.equals("test", ignoreCase = true) }
    } else {
        sourceSet != null && sourceSet.id == sourceSetId && sourceSet.role.isTestCode()
    }
    return if (isTest) ModuleDependencyKind.TEST else ModuleDependencyKind.PRODUCTION
}

public fun SourceSetRole.isTestCode(): Boolean = this in testRoles
