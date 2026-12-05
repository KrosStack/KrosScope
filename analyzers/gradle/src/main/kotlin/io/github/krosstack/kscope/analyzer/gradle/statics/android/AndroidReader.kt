package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogLookup
import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogResolver
import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogSection
import io.github.krosstack.kscope.analyzer.gradle.script.blocks
import io.github.krosstack.kscope.analyzer.gradle.script.child
import io.github.krosstack.kscope.analyzer.gradle.script.latestSettingValue
import io.github.krosstack.kscope.analyzer.gradle.script.setting
import io.github.krosstack.kscope.analyzer.gradle.script.settingValue
import io.github.krosstack.kscope.analyzer.gradle.script.stringSetting
import io.github.krosstack.kscope.analyzer.gradle.statics.ScriptDiagnostics
import io.github.krosstack.kscope.analyzer.gradle.statics.ScriptSource
import io.github.krosstack.kscope.model.Diagnostic
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression

private val booleanFeatures = listOf("viewBinding", "aidl", "buildConfig", "compose")
private val kotlinAndroidBlocks = setOf("android", "androidLibrary")
private val extensionReceivers = setOf(null, "extensions")

/**
 * Reads the Android configuration of a project from the `android { }` block, the `android { }` block inside
 * `kotlin { }` of the Android Gradle plugin for Kotlin Multiplatform libraries, and, in a convention plugin, the
 * `extensions.configure<...> { }` block that configures the Android extension. Later scripts win over earlier ones.
 */
internal class AndroidReader(private val catalogs: CatalogResolver) {
    private class Block(val source: ScriptSource, val call: ScriptCall)

    fun read(sources: List<ScriptSource>): AndroidConfig {
        val blocks = sources.flatMap { source -> androidBlocks(source).map { Block(source, it) } }
        val calls = blocks.map { it.call }
        val sdks = blocks.map(::sdkOf)
        val namespaces = blocks.map(::namespaceOf)
        return AndroidConfig(
            namespace = namespaces.effective(),
            compileSdk = sdks.effective(),
            features = enabledFeatures(calls),
            buildTypes = AndroidDeclarations.buildTypes(calls),
            dimensions = AndroidDeclarations.dimensions(calls),
            flavors = AndroidDeclarations.flavors(calls),
            hasComputedFlavors = AndroidDeclarations.hasComputedFlavors(calls),
            buildConfigFields = AndroidDeclarations.buildConfigFields(calls),
            problems = listOfNotNull(sdks.effectiveProblem()) + namespaces.mapNotNull { it.second },
            unresolvedSettings = listOfNotNull(
                sdks.effectiveProblem()?.let { "android.compileSdk" to it.code.value },
            ).toMap(),
        )
    }

    private fun androidBlocks(source: ScriptSource): List<ScriptCall> = source.calls.flatMap { call ->
        when {
            call.name == "android" && call.receiver == null -> listOf(call)

            call.name == "kotlin" && call.receiver == null ->
                call.body.filter { it.receiver == null && it.name in kotlinAndroidBlocks }

            call.name == "configure" && call.receiver in extensionReceivers ->
                listOf(call).filter { it.body.isNotEmpty() || it.assignments.isNotEmpty() }

            else -> emptyList()
        }
    }

    private fun namespaceOf(block: Block): Pair<String?, Diagnostic?> {
        val raw = block.call.setting("namespace") ?: return null to null
        val value = block.call.stringSetting("namespace")
        return value to if (value == null) problem("namespace", raw, block) else null
    }

    private fun sdkOf(block: Block): Pair<String?, Diagnostic?> {
        val argument = listOfNotNull(
            block.call.settingValue("compileSdk"),
            block.call.settingValue("compileSdkVersion"),
            block.call.child("compileSdk")?.settingValue("version"),
        ).latestSettingValue()?.value ?: return null to null
        val value = sdkValue(argument)
        return value to if (value == null) problem("compileSdk", argument.expression, block) else null
    }

    private fun sdkValue(argument: ScriptArgument): String? {
        val literal = argument.literal?.removePrefix("android-")
        val call = argument.structure as? ScriptExpression.Call
        val release = call?.call?.takeIf { call.receiver == null && it.name == "release" && it.body.isEmpty() }
            ?.arguments?.firstOrNull()?.literal
        val entry = (catalogs.lookup(argument.structure) as? CatalogLookup.Found)?.reference?.entry
        val fromCatalog = entry?.takeIf { it.section == CatalogSection.VERSIONS }?.value
        return listOfNotNull(literal, release, fromCatalog).firstOrNull { it.isNotEmpty() && it.all(Char::isDigit) }
    }

    private fun problem(property: String, raw: String, block: Block) =
        ScriptDiagnostics.valueNotAnalysed(property, raw, block.source.location(block.call))

    private fun List<Pair<String?, Diagnostic?>>.effective(): String? =
        lastOrNull { it.first != null || it.second != null }?.first

    private fun List<Pair<String?, Diagnostic?>>.effectiveProblem(): Diagnostic? =
        lastOrNull { it.first != null || it.second != null }?.second

    private fun enabledFeatures(blocks: List<ScriptCall>): Set<String> =
        booleanFeatures.filter { feature -> blocks.mapNotNull { flagOf(it, feature) }.lastOrNull() == "true" }.toSet()

    private fun flagOf(block: ScriptCall, feature: String): String? {
        val dotted = block.setting("buildFeatures.$feature")
        return if (dotted != null) {
            block.child("buildFeatures")?.setting(feature) ?: dotted
        } else {
            block.body.blocks("buildFeatures").mapNotNull { it.setting(feature) }.lastOrNull()
        }
    }
}
