package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory

/** Used by the map and command to decide whether to offer a flow; null means no flow is available. */
public fun flowKind(symbol: Symbol): FlowKind? = when (symbol.kind.category) {
    SymbolCategory.TYPE -> FlowKind.TYPE

    SymbolCategory.CALLABLE -> FlowKind.DECLARATION.takeUnless {
        symbol.kind.id in setOf("kotlin.constructor", "java.constructor", "kotlin.initializer", "java.initializer")
    }

    SymbolCategory.VARIABLE -> FlowKind.DECLARATION.takeIf {
        symbol.kind.id in setOf("kotlin.property", "java.field")
    }

    SymbolCategory.CONTRACT -> FlowKind.DECLARATION

    SymbolCategory.BUILD -> FlowKind.DECLARATION.takeIf {
        symbol.kind.id in setOf("cmake.library", "cargo.library", "ndk.library")
    }

    else -> null
}
