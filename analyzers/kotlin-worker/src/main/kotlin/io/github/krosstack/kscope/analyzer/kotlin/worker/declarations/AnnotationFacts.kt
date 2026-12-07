package io.github.krosstack.kscope.analyzer.kotlin.worker.declarations

import io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.annotations.AnnotationUse
import io.github.krosstack.kscope.analyzer.kotlin.worker.declarations.annotations.ImportScope
import io.github.krosstack.kscope.model.SymbolFlag

private const val MAX_ARGUMENT_LENGTH = 500
private const val TRUNCATED_SUFFIX = ".truncated"
private const val TEST_ANNOTATION = "Test"
private val deprecatedAnnotations = setOf("kotlin.Deprecated", "java.lang.Deprecated")
private val staticAnnotations = setOf("kotlin.jvm.JvmStatic")
private val testAnnotations = setOf("org.junit.Test", "org.junit.jupiter.api.Test", "kotlin.test.Test")

/** Annotations are recorded as attributes of the annotated symbol: their names, and literal arguments by parameter. */
internal fun annotationAttributes(uses: List<AnnotationUse>): Map<String, String> {
    if (uses.isEmpty()) return emptyMap()
    val names = uses.map { it.displayName }.distinct().sorted().joinToString(" ")
    val arguments = uses.groupBy { it.simpleName }.values.flatMap { group ->
        val collides = group.map { it.displayName }.distinct().size > 1
        group.flatMap { use ->
            val name = if (collides) use.displayName else use.simpleName
            argumentAttributes(use, name)
        }
    }
    return (listOf("annotations" to names) + arguments).toMap()
}

private fun argumentAttributes(use: AnnotationUse, annotation: String): List<Pair<String, String>> =
    use.arguments.flatMap { (name, value) ->
        val key = "annotation.$annotation.$name"
        val kept = listOf(key to value.take(MAX_ARGUMENT_LENGTH))
        if (value.length > MAX_ARGUMENT_LENGTH) kept + (key + TRUNCATED_SUFFIX to "true") else kept
    }

internal fun annotationFlags(uses: List<AnnotationUse>, imports: ImportScope): Set<SymbolFlag> = buildSet {
    if (uses.any { it.isNamed("Deprecated", deprecatedAnnotations) }) add(SymbolFlag.DEPRECATED)
    if (uses.any { it.isNamed("JvmStatic", staticAnnotations) }) add(SymbolFlag.STATIC)
    if (uses.any { isTestAnnotation(it, imports) }) add(SymbolFlag.TEST)
}

private fun AnnotationUse.isNamed(simple: String, qualified: Set<String>): Boolean =
    qualifiedName?.let { it in qualified } ?: (simpleName == simple)

private fun isTestAnnotation(use: AnnotationUse, imports: ImportScope): Boolean {
    val qualified = use.qualifiedName ?: return use.simpleName == TEST_ANNOTATION &&
        imports.onDemandPackages.any { "$it.$TEST_ANNOTATION" in testAnnotations }
    return qualified in testAnnotations
}
