package io.github.krosstack.kscope.analyzer.gradle.catalog

import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptLiteralKind

/** An entry of a registered catalog and the symbol that stands for it. */
internal class CatalogReference(val registered: RegisteredCatalog, val entry: CatalogEntry) {
    val symbol: SymbolId = CatalogSymbols.idOf(registered, entry)
}

/** What an expression that may read a version catalog turned out to be. */
internal sealed interface CatalogLookup {
    class Found(val reference: CatalogReference) : CatalogLookup

    /** The expression starts with a catalog name and a section, but names no entry. */
    class Missing(val catalog: String, val accessor: String) : CatalogLookup

    data object NotACatalog : CatalogLookup
}

/** Resolves the catalogs a build can read, by their name in the build. */
internal class CatalogResolver(private val catalogs: Map<String, RegisteredCatalog>) {
    val isEmpty: Boolean get() = catalogs.isEmpty()

    fun registered(): Collection<RegisteredCatalog> = catalogs.values

    /** `libs.kotlin.test`, `libs.bundles.views`, `libs.plugins.android.library` and `libs.versions.kotlin.get()`. */
    fun lookup(expression: ScriptExpression): CatalogLookup {
        val segments = accessSegments(expression)
        val registered = segments?.firstOrNull()?.let(catalogs::get)
        return if (segments == null || registered == null) {
            CatalogLookup.NotACatalog
        } else {
            resolve(registered, segments.drop(1))
        }
    }

    fun lookupByName(expression: ScriptExpression): CatalogLookup {
        val call = lookupCall(expression)
        val registered = catalogs.values.singleOrNull()
        val alias = call?.call?.arguments?.singleOrNull()?.structure?.literalString()
        return if (call == null || registered == null || alias == null) {
            CatalogLookup.NotACatalog
        } else {
            found(registered, sectionOf(call.call.name.removePrefix("find")), Aliases.accessor(alias))
        }
    }

    private fun lookupCall(expression: ScriptExpression): ScriptExpression.Call? = when (expression) {
        is ScriptExpression.Access -> expression.receiver?.takeIf { expression.name in AccessChains.properties }
            ?.let(::lookupCall)

        is ScriptExpression.Call -> expression.takeIf { !it.call.hasLambda && it.call.body.isEmpty() }?.let(
            ::lookupFromCall,
        )

        else -> null
    }

    private fun lookupFromCall(expression: ScriptExpression.Call): ScriptExpression.Call? {
        val receiver = expression.receiver ?: return null
        return when {
            expression.call.name in lookupNames -> expression
            AccessChains.isUnwrap(expression) -> lookupCall(receiver)
            else -> null
        }
    }

    private fun accessSegments(expression: ScriptExpression): List<String>? = AccessChains.segmentsOf(expression)

    private fun sectionOf(kind: String): CatalogSection = when (kind) {
        "Library" -> CatalogSection.LIBRARIES
        "Bundle" -> CatalogSection.BUNDLES
        "Plugin" -> CatalogSection.PLUGINS
        else -> CatalogSection.VERSIONS
    }

    private fun resolve(registered: RegisteredCatalog, segments: List<String>): CatalogLookup {
        val prefix = segments.firstOrNull()
        val section = CatalogSection.entries.firstOrNull { prefix != null && it.accessorPrefix == prefix }
            ?: CatalogSection.LIBRARIES
        val accessor = if (section == CatalogSection.LIBRARIES) segments else segments.drop(1)
        val matched = accessor.indices.reversed().firstOrNull {
            registered.catalog.entry(section, accessor.take(it + 1).joinToString(".")) != null
        }
        return when {
            accessor.isEmpty() -> CatalogLookup.NotACatalog

            matched == null -> found(registered, section, accessor.joinToString("."))

            accessor.drop(matched + 1).all { it in AccessChains.properties } ->
                found(registered, section, accessor.take(matched + 1).joinToString("."))

            else -> CatalogLookup.NotACatalog
        }
    }

    private fun found(registered: RegisteredCatalog, section: CatalogSection, accessor: String): CatalogLookup {
        val entry = registered.catalog.entry(section, accessor)
        return if (entry != null) {
            CatalogLookup.Found(CatalogReference(registered, entry))
        } else {
            CatalogLookup.Missing(registered.catalog.name, accessor)
        }
    }
    private companion object {
        val lookupNames = setOf("findLibrary", "findBundle", "findPlugin", "findVersion")
    }
}

private fun ScriptExpression.literalString(): String? =
    (this as? ScriptExpression.Literal)?.takeIf { it.kind == ScriptLiteralKind.STRING }?.value
