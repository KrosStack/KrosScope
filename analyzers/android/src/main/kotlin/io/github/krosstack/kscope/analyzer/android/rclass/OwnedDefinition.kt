package io.github.krosstack.kscope.analyzer.android.rclass

import io.github.krosstack.kscope.analyzer.android.resources.ResourceDefinition
import io.github.krosstack.kscope.analyzer.android.resources.ResourceSymbols
import io.github.krosstack.kscope.analyzer.android.resources.symbolName
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SymbolId

/** A resource definition together with the module and source set whose file declares it. */
internal class OwnedDefinition(val module: Module, val sourceSet: SourceSet, val definition: ResourceDefinition) {
    val symbolId: SymbolId = ResourceSymbols.idOf(module.id, sourceSet.symbolName(), definition.key)
}
