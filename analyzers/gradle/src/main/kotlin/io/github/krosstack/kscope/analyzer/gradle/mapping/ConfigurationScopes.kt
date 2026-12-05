package io.github.krosstack.kscope.analyzer.gradle.mapping

import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId

/** Maps a dependency configuration, such as `commonMainApi`, to the source set it belongs to. */
internal object ConfigurationScopes {
    private val suffixes =
        setOf("Api", "Implementation", "CompileOnly", "CompileOnlyApi", "RuntimeOnly", "AnnotationProcessor")
    private val processorPrefixes = listOf("kapt", "ksp")

    fun sourceSetOf(configuration: String, sourceSets: Collection<SourceSet>): SourceSetId? =
        sourceSets.sortedByDescending { it.name.length }.firstOrNull { belongsTo(configuration, it.name) }?.id

    fun dependencyAttributes(configuration: String): Map<String, String> {
        val prefixed = processorPrefixes.any {
            configuration == it || (configuration.startsWith(it) && configuration[it.length].isUpperCase())
        }
        val suffixed = configuration == "annotationProcessor" || configuration.endsWith("AnnotationProcessor")
        return if (prefixed || suffixed) mapOf("gradle.dependency.role" to "processor") else emptyMap()
    }

    private fun belongsTo(configuration: String, sourceSetName: String): Boolean =
        isDeclaredIn(configuration, sourceSetName) || isProcessorOf(configuration, sourceSetName)

    private fun isDeclaredIn(configuration: String, sourceSetName: String): Boolean =
        configuration.startsWith(sourceSetName) && configuration.substring(sourceSetName.length) in suffixes

    private fun isProcessorOf(configuration: String, sourceSetName: String): Boolean {
        val qualifier = processorPrefixes.firstOrNull { configuration.startsWith(it) }
            ?.let { configuration.substring(it.length).removeSuffix("Metadata") }
            ?.takeIf { it.firstOrNull()?.isUpperCase() == true }
            ?.replaceFirstChar { it.lowercase() }
        return qualifier != null && (qualifier == sourceSetName || "${qualifier}Main" == sourceSetName)
    }
}
