package io.github.krosstack.kscope.diagram.flow.read

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SymbolId

internal fun Relationship.targetSymbol(): SymbolId? =
    ((resolution as? Resolution.Resolved)?.target as? NodeRef.OfSymbol)?.id

internal fun Relationship.sourceSymbol(): SymbolId? = (from as? NodeRef.OfSymbol)?.id
