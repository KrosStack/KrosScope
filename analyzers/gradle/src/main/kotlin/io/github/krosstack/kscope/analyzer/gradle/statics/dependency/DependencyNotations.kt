package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogLookup
import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogReference
import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogResolver
import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogSection
import io.github.krosstack.kscope.analyzer.gradle.script.namedArgument
import io.github.krosstack.kscope.analyzer.gradle.script.positional
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression

private val wrappers = setOf("platform", "enforcedPlatform", "testFixtures")
private val projectNotation = Regex("""project\(\s*(?:path\s*[:=]\s*)?["'](:[^"']*)["'][^)]*\)""")
private val accessorNotation = Regex("""projects\.([A-Za-z0-9_.]+)""")
private val kotlinNotation = Regex("""kotlin\(\s*["']([^"']+)["'][^)]*\)""")
private val ignoredNotations = Regex("""(?:gradleApi|gradleKotlinDsl|localGroovy)\(.*\)""")

/** Parses the notation of a dependency declaration, in either DSL. */
internal class DependencyNotations(
    private val catalogs: CatalogResolver,
    private val projectAccessors: Map<String, String>,
) {
    fun parse(call: ScriptCall, expression: String?): Notation {
        val argument = call.positional().getOrNull(if (call.name == "add") 1 else 0)
        return namedCoordinate(call) ?: argument?.let(::parse) ?: expression?.let(Notation::Unknown) ?: Notation.Ignored
    }

    private fun parse(argument: ScriptArgument): Notation {
        val text = argument.expression.trim()
        val fallback = if (ignoredNotations.matches(text)) Notation.Ignored else Notation.Unknown(text)
        return wrapped(argument)?.let(::parse)
            ?: fileNotation(argument.structure)
            ?: argument.literal?.let(::coordinate)
            ?: projectOf(text)
            ?: catalogNotation(argument)
            ?: fallback
    }

    private fun projectOf(text: String): Notation? =
        projectNotation.matchEntire(text)?.let { Notation.Project(it.groupValues[1]) }
            ?: accessorNotation.matchEntire(text)?.let { projectFromAccessor(it.groupValues[1], text) }
            ?: kotlinNotation.matchEntire(text)?.let(::kotlinModule)

    private fun kotlinModule(match: MatchResult): Notation =
        Notation.Library("org.jetbrains.kotlin:kotlin-${match.groupValues[1]}", null, null, false)

    private fun projectFromAccessor(accessor: String, text: String): Notation =
        projectAccessors[accessor]?.let { Notation.Project(it) } ?: Notation.Unknown(text)

    private fun coordinate(text: String): Notation {
        val parts = text.substringBefore('@').split(':')
        return if (parts.size >= 2 && parts.all { it.isNotEmpty() }) {
            Notation.Library("${parts[0]}:${parts[1]}", parts.getOrNull(2), null, false)
        } else {
            Notation.Unknown(text)
        }
    }

    private fun namedCoordinate(call: ScriptCall): Notation? {
        val group = call.namedArgument("group")?.literal
        val name = call.namedArgument("name")?.literal
        return if (group != null && name != null) {
            Notation.Library("$group:$name", call.namedArgument("version")?.literal, null, false)
        } else {
            null
        }
    }

    private fun catalogNotation(argument: ScriptArgument): Notation? {
        val text = argument.expression
        val byAccess = catalogs.lookup(argument.structure)
        val lookup = if (byAccess is CatalogLookup.NotACatalog) catalogs.lookupByName(argument.structure) else byAccess
        val heuristic = byAccess is CatalogLookup.NotACatalog
        return when (lookup) {
            is CatalogLookup.Found -> entryNotation(lookup.reference, heuristic, text)
            is CatalogLookup.Missing -> Notation.MissingAlias(lookup, text)
            CatalogLookup.NotACatalog -> null
        }
    }

    private fun entryNotation(reference: CatalogReference, heuristic: Boolean, text: String): Notation =
        when (reference.entry.section) {
            CatalogSection.LIBRARIES -> libraryOf(reference, heuristic) ?: Notation.Unknown(text)
            CatalogSection.BUNDLES -> Notation.Bundle(reference, bundleMembers(reference, heuristic), heuristic)
            else -> Notation.Unknown(text)
        }

    private fun libraryOf(reference: CatalogReference, heuristic: Boolean): Notation.Library? =
        reference.entry.value?.let { Notation.Library(it, reference.entry.version, reference, heuristic) }

    private fun bundleMembers(bundle: CatalogReference, heuristic: Boolean): List<Notation.Library> =
        bundle.entry.members.mapNotNull { member ->
            bundle.registered.catalog.entry(CatalogSection.LIBRARIES, member)
                ?.let { libraryOf(CatalogReference(bundle.registered, it), heuristic) }
        }
}

private fun fileNotation(expression: ScriptExpression): Notation.Files? {
    val call = (expression as? ScriptExpression.Call)?.call ?: return null
    val knownEmpty = call.name == "files" && call.arguments.isEmpty() && !call.hasLambda &&
        call.body.isEmpty() && call.assignments.isEmpty()
    return FileNotations.parse(expression)?.takeIf { it.isNotEmpty() || knownEmpty }?.let { Notation.Files(it) }
}

private fun wrapped(argument: ScriptArgument): ScriptArgument? {
    val call = (argument.structure as? ScriptExpression.Call)?.takeIf { !it.call.hasLambda && it.receiver == null }
    return call?.call?.takeIf { it.name in wrappers && it.body.isEmpty() }?.arguments?.singleOrNull()
}
