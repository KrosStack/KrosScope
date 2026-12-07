package io.github.krosstack.kscope.analyzer.gradle.mapping

import io.github.krosstack.kscope.analyzer.gradle.GeneratorsDocument
import io.github.krosstack.kscope.analyzer.gradle.ProjectDocument
import io.github.krosstack.kscope.analyzer.gradle.SqldelightDatabaseDocument

/** The build facts later phases read from a module, keyed as documented for `Module.attributes`. */
internal object ModuleAttributes {
    private const val ROOT_PATH = ":"

    private val enabledBuildFeatures = setOf("viewBinding", "aidl", "buildConfig", "compose")

    private val kotlinPlugins = mapOf(
        "org.jetbrains.kotlin.plugin.serialization" to "kotlin.plugin.serialization",
        "org.jetbrains.kotlin.plugin.parcelize" to "kotlin.plugin.parcelize",
        "org.jetbrains.kotlin.plugin.compose" to "kotlin.plugin.compose",
    )

    fun of(document: ProjectDocument): Map<String, String> {
        val facts = androidAttributes(document) + pluginAttributes(document) + generatorAttributes(document) +
            rootProjectAttributes(document)
        val outputs = PublicationAttributes.of(document.publication) + ArchiveAttributes.of(document.archives)
        return (facts + outputs).toSortedMap()
    }

    private fun androidAttributes(document: ProjectDocument): Map<String, String> {
        val android = document.android ?: return emptyMap()
        val sdk = listOfNotNull(android.compileSdk?.let { "android.compileSdk" to it })
        val features = android.buildFeatures.filter { it in enabledBuildFeatures }
            .map { "android.buildFeatures.$it" to "true" }
        val fields = android.variants.flatMap { it.buildConfigFields.entries }
            .mapNotNull { (name, type) -> type?.let { "android.buildConfigField.$name" to it } }
        val dimensions = android.flavorDimensions.takeIf { it.isNotEmpty() }
            ?.let { "android.flavorDimensions" to it.joinToString(",") }
        return (sdk + features + fields + listOfNotNull(dimensions)).toMap()
    }

    private fun rootProjectAttributes(document: ProjectDocument): Map<String, String> =
        if (document.path == ROOT_PATH) mapOf("gradle.rootProject.name" to document.build.name) else emptyMap()

    private fun pluginAttributes(document: ProjectDocument): Map<String, String> =
        document.plugins.mapNotNull { id -> kotlinPlugins[id]?.let { it to "true" } }.toMap()

    private fun generatorAttributes(document: ProjectDocument): Map<String, String> {
        val generators = document.generators
        val databases = generators.sqldelightDatabases.flatMap { database ->
            listOfNotNull(
                database.packageName?.let { "sqldelight.database.${database.name}.package" to it },
                sourceDirectories(database, document.dir),
            )
        }
        val wire = listOfNotNull(("wire.kotlin" to "true").takeIf { generators.wireKotlin == true })
        val ksp = listOfNotNull(
            ("ksp.processors" to generators.kspProcessors.sorted().joinToString(",")).takeIf {
                generators.kspProcessors.isNotEmpty()
            },
        )
        return (databases + wire + ksp).toMap() + composeAttributes(generators)
    }

    private fun sourceDirectories(
        database: SqldelightDatabaseDocument,
        moduleDirectory: String,
    ): Pair<String, String>? {
        if (database.srcDirs.isEmpty()) return null
        val prefix = moduleDirectory.trimEnd('/') + "/"
        val relative = database.srcDirs.map { directory -> directory.removePrefix(prefix).takeIf { it != directory } }
        val key = "sqldelight.database.${database.name}"
        return if (null in relative) {
            "$key.srcDirsUnread" to "true"
        } else {
            "$key.srcDirs" to relative.filterNotNull().distinct().sorted().joinToString(",")
        }
    }

    private fun composeAttributes(generators: GeneratorsDocument): Map<String, String> {
        val compose = generators.composeResources ?: return emptyMap()
        return ComposeResourceAttributes.of(compose.packageOfResClass, compose.publicResClass, compose.group)
    }
}
