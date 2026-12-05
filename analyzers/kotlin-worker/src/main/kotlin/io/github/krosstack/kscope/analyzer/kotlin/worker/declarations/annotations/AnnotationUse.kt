package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.annotations

/**
 * An annotation as used on a declaration. [qualifiedName] is null when the annotation could not be resolved to a
 * qualified name, and [writtenName] is then all that is known.
 */
internal class AnnotationUse(val writtenName: String, val qualifiedName: String?, val arguments: Map<String, String>) {
    val displayName: String = qualifiedName ?: writtenName
    val simpleName: String = displayName.substringAfterLast('.')
}
