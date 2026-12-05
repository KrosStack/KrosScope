package io.github.krosstack.kscope.benchmark.graph

import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.spi.jvm.JvmOverloadParameters

internal enum class JvmOverloadMatch { MATCH, NO_MATCH, UNRESOLVED }

internal class JvmOverloadSignatures(private val symbol: Symbol) {
    fun matches(declared: List<String>, wanted: List<String>): JvmOverloadMatch {
        val defaults = JvmOverloadParameters.read(symbol.attributes)
            ?.takeIf { it.size == declared.size && (!hasReceiver() || !it.first()) }
        return when {
            wanted.size >= declared.size || !JvmOverloadParameters.isAnnotated(symbol.attributes) ->
                JvmOverloadMatch.NO_MATCH

            !canRetain(declared, wanted) -> JvmOverloadMatch.NO_MATCH

            defaults == null -> JvmOverloadMatch.UNRESOLVED

            else -> generatedMatch(declared, wanted, defaults)
        }
    }

    private fun canRetain(declared: List<String>, wanted: List<String>): Boolean {
        if (hasReceiver() && wanted.firstOrNull() != declared.firstOrNull()) return false
        var position = 0
        for (type in declared) {
            if (position < wanted.size && type == wanted[position]) position++
        }
        return position == wanted.size
    }

    private fun generatedMatch(
        declared: List<String>,
        wanted: List<String>,
        defaults: List<Boolean>,
    ): JvmOverloadMatch {
        val retained = declared.toMutableList()
        for (position in defaults.indices.reversed()) {
            if (!defaults[position]) continue
            retained.removeAt(position)
            if (retained == wanted) return JvmOverloadMatch.MATCH
        }
        return JvmOverloadMatch.NO_MATCH
    }

    private fun hasReceiver(): Boolean {
        val identity = (symbol.id.identity() as? ParsedSymbolId.Valid)?.identity
        val method = identity?.descriptor?.segments?.lastOrNull() as? DescriptorSegment.Method
        return method?.disambiguator?.startsWith("this:") == true
    }
}
