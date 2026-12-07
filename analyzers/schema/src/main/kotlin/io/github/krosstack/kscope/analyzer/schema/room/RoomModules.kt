package io.github.krosstack.kscope.analyzer.schema.room

import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Symbol

private const val REPOSITORY_SEPARATOR = "//"

/** Tells the symbols of schema files and of code apart by module, which is the unit of their ids. */
internal object RoomModules {
    fun of(symbol: Symbol): String? = (symbol.id.identity() as? ParsedSymbolId.Valid)?.identity?.unit

    /**
     * The [candidates] of [module], or those of its repository when none is: a schema directory may lie outside its
     * module but not outside its repository. Without a module, all of them.
     */
    fun prefer(candidates: List<Symbol>, module: String?): List<Symbol> {
        val own = candidates.filter { of(it) == module }
        return own.ifEmpty {
            if (module == null) candidates else candidates.filter { repositoryOf(of(it)) == repositoryOf(module) }
        }
    }

    private fun repositoryOf(module: String?): String? = module?.substringBefore(REPOSITORY_SEPARATOR)
}
