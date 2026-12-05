package io.github.krosstack.kscope.cli.lookup

import io.github.krosstack.kscope.cli.OutputFormat
import io.github.krosstack.kscope.cli.ResolvedOptions
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.nodeResolver
import io.github.krosstack.kscope.service.workspaceLocations

/**
 * What to type from where the options say the user is to choose each of several declarations. What is read for one
 * file is read once, however many candidates lie in it.
 */
internal class DeclarationValues(private val scope: KrosScope, private val options: ResolvedOptions) {
    private val locations by lazy { scope.workspaceLocations() }
    private val resolver by lazy { scope.nodeResolver() }

    /** The location of the declaration [id] as the user types it, else the id. */
    fun of(id: String): String =
        declarationValue(id, formsOf(id), options::fromFolder) { resolver.resolve(it, options.askedFrom()) }

    fun of(ids: List<String>): Map<String, String> = ids.associateWith(::of)

    private fun formsOf(id: String): List<String> {
        val declaration = scope.graph().symbol(SymbolId(id))?.declaration ?: return emptyList()
        return options.locationForms(locations.pathOf(declaration.artifact), declaration.range.startLine)
    }
}

/** The values of [candidates] for a text table; the JSON answer lists none, so none is worked out for it. */
internal fun choiceValues(
    candidates: List<String>,
    options: ResolvedOptions,
    values: () -> DeclarationValues,
): Map<String, String> = if (options.format == OutputFormat.JSON) emptyMap() else values().of(candidates)

internal fun KrosScope.choiceValues(candidates: List<String>, options: ResolvedOptions): Map<String, String> =
    choiceValues(candidates, options) { DeclarationValues(this, options) }
